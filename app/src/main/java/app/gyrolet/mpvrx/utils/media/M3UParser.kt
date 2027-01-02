/*
 * SPDX-License-Identifier: AGPL-3.0-or-later
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published
 * by the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package app.gyrolet.mpvrx.utils.media

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import app.gyrolet.mpvrx.domain.network.NetworkPlaybackUri
import app.gyrolet.mpvrx.network.awaitResponse
import app.gyrolet.mpvrx.ui.player.resolveLocalPath
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

data class M3UPlaylistItem(
  val url: String,
  val title: String? = null,
  val duration: Int = -1,
  val tvgId: String? = null,
  val tvgName: String? = null,
  val tvgLogo: String? = null,
  val groupTitle: String? = null,
  val licenseType: String? = null,
  val licenseKey: String? = null,
  val userAgent: String? = null,
)

sealed class M3UParseResult {
  data class Success(
    val playlistName: String,
    val items: List<M3UPlaylistItem>,
  ) : M3UParseResult()

  data class Error(
    val message: String,
    val exception: Throwable? = null,
  ) : M3UParseResult()
}

/** Resource limits shared by every M3U entry point. */
data class M3ULimits(
  val maxBytes: Long = 256L * 1024 * 1024,
  val maxLines: Int = 2_000_000,
  val maxEntries: Int = 500_000,
) {
  init {
    require(maxBytes > 0) { "maxBytes must be positive" }
    require(maxLines > 0) { "maxLines must be positive" }
    require(maxEntries > 0) { "maxEntries must be positive" }
  }
}

/** Bounded parser/loader for simple and extended M3U playlists. */
object M3UParser {
  private const val TIMEOUT_MS = 30_000L
  private const val DEFAULT_USER_AGENT = "mpvRx/2.0"
  private const val HLS_ERROR = "HLS media manifest must be played directly"

  private val defaultLimits = M3ULimits()
  private val defaultHttpClient by lazy {
    OkHttpClient
      .Builder()
      .connectTimeout(TIMEOUT_MS, TimeUnit.MILLISECONDS)
      .readTimeout(TIMEOUT_MS, TimeUnit.MILLISECONDS)
      .build()
  }

  /** Loads an HTTP(S) playlist without retaining credentials from URL user-info. */
  suspend fun parseFromUrl(
    url: String,
    userAgent: String? = null,
    headers: Map<String, String> = emptyMap(),
    httpClient: OkHttpClient = defaultHttpClient,
  ): M3UParseResult = parseFromUrl(url, userAgent, headers, httpClient, defaultLimits)

  suspend fun parseFromUrl(
    url: String,
    userAgent: String?,
    limits: M3ULimits,
  ): M3UParseResult = parseFromUrl(url, userAgent, emptyMap(), defaultHttpClient, limits)

  suspend fun parseFromUrl(
    url: String,
    userAgent: String?,
    headers: Map<String, String>,
    httpClient: OkHttpClient,
    limits: M3ULimits,
  ): M3UParseResult {
    val originalUrl = url.toHttpUrlOrNull() ?: return error("Invalid playlist URL")
    val username = originalUrl.username
    val password = originalUrl.password
    val safeUrl =
      originalUrl
        .newBuilder()
        .username("")
        .password("")
        .build()
    val request =
      runCatching {
        val builder = Request.Builder().url(safeUrl)
        headers.forEach { (name, value) -> builder.header(name, value) }
        if (headers.keys.none { it.equals("User-Agent", ignoreCase = true) }) {
          builder.header("User-Agent", userAgent?.takeIf(String::isNotBlank) ?: DEFAULT_USER_AGENT)
        }
        if ((username.isNotEmpty() || password.isNotEmpty()) &&
          headers.keys.none { it.equals("Authorization", ignoreCase = true) }
        ) {
          builder.header("Authorization", Credentials.basic(username, password))
        }
        builder.build()
      }.getOrElse { return error("Invalid playlist request") }

    return try {
      httpClient.newCall(request).awaitResponse().use { response ->
        if (!response.isSuccessful) return error("HTTP error: ${response.code}")
        if (response.body.contentLength() > limits.maxBytes) return error(byteLimitMessage(limits))
        parseFromStream(
          inputStream = response.body.byteStream(),
          sourceUrl =
            response.request.url
              .newBuilder()
              .username("")
              .password("")
              .build()
              .toString(),
          limits = limits,
        )
      }
    } catch (error: CancellationException) {
      throw error
    } catch (_: Exception) {
      error("Failed to load playlist")
    }
  }

  /** Loads a local/content playlist through the same bounded streaming path. */
  suspend fun parseFromUri(
    context: Context,
    uri: Uri,
  ): M3UParseResult =
    withContext(Dispatchers.IO) {
      try {
        val sourceUrl =
          if (isPathBasedDocumentAuthority(uri.authority) && DocumentsContract.isTreeUri(uri)) {
            uri.toString()
          } else {
            uri.resolveLocalPath(context) ?: uri.toString()
          }
        val localFile = if (uri.scheme == "file") uri.path?.let(::File) else null
        val rawFilename =
          localFile?.name ?: runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
              val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
              if (nameIndex >= 0 && cursor.moveToFirst()) cursor.getString(nameIndex) else null
            }
          }.getOrNull() ?: uri.lastPathSegment
            ?: "Local M3U Playlist"
        val playlistName = cleanPlaylistName(decode(rawFilename), "Local M3U Playlist")
        val stream =
          localFile?.inputStream() ?: context.contentResolver.openInputStream(uri)
            ?: return@withContext error("Failed to open file")

        parseFromStream(stream, sourceUrl, playlistName)
      } catch (error: CancellationException) {
        throw error
      } catch (_: Exception) {
        error("Failed to parse playlist")
      }
    }

  /**
   * Parses and closes [inputStream]. Cancellation closes the stream so a blocked network read can unwind.
   */
  suspend fun parseFromStream(
    inputStream: InputStream,
    sourceUrl: String? = null,
    overridePlaylistName: String? = null,
    limits: M3ULimits = defaultLimits,
  ): M3UParseResult {
    val context = currentCoroutineContext()
    return try {
      runInterruptible(Dispatchers.IO) {
        val content =
          inputStream.use { stream ->
            LimitedInputStream(stream, limits.maxBytes)
              .bufferedReader(StandardCharsets.UTF_8)
              .use { reader -> reader.readText() }
          }
        context.ensureActive()
        parseText(content, sourceUrl, overridePlaylistName, limits) { context.ensureActive() }
      }
    } catch (error: CancellationException) {
      throw error
    } catch (error: M3ULimitException) {
      context.ensureActive()
      error(error.message ?: "Playlist exceeds a safety limit")
    } catch (_: Exception) {
      context.ensureActive()
      error("Failed to read playlist")
    }
  }

  /** Compatibility wrapper for callers that already hold text. New loaders should use [parseFromStream]. */
  fun parseContent(
    content: String,
    sourceUrl: String? = null,
    overridePlaylistName: String? = null,
  ): M3UParseResult = parseContent(content, sourceUrl, overridePlaylistName, defaultLimits)

  fun parseContent(
    content: String,
    sourceUrl: String?,
    overridePlaylistName: String?,
    limits: M3ULimits,
  ): M3UParseResult =
    try {
      if (content.toByteArray(StandardCharsets.UTF_8).size.toLong() > limits.maxBytes) {
        return error(byteLimitMessage(limits))
      }
      parseText(content, sourceUrl, overridePlaylistName, limits)
    } catch (error: M3ULimitException) {
      error(error.message ?: "Playlist exceeds a safety limit")
    } catch (_: Exception) {
      error("Failed to parse playlist content")
    }

  fun shouldPlayHlsDirectly(result: M3UParseResult): Boolean =
    result is M3UParseResult.Error && result.message == HLS_ERROR

  /** Removes `user:password@` from a source before it is logged, persisted, or used as an entry base. */
  fun sanitizeSourceUrl(sourceUrl: String): String = stripUriUserInfo(sourceUrl)

  /** Converts file URIs and encoded absolute paths into one decoded filesystem representation. */
  fun normalizeLocalMediaReference(reference: String): String {
    val resource = reference.substringBefore('|')
    val parsed = parseUriLeniently(resource) ?: return reference
    val localPath =
      when {
        parsed.scheme == null && resource.startsWith('/') -> parsed.path
        parsed.scheme.equals("file", ignoreCase = true) -> parsed.path
        else -> null
      }
    return localPath?.takeIf(String::isNotBlank) ?: reference
  }

  private fun parseText(
    content: String,
    sourceUrl: String?,
    overridePlaylistName: String?,
    limits: M3ULimits,
    checkCancellation: () -> Unit = {},
  ): M3UParseResult {
    checkCancellation()
    val parsed =
      when (val result = M3uParserSelector.select().parse(content, limits.maxLines)) {
        is M3uPureResult.Error -> return error(result.message)
        is M3uPureResult.Success -> result.entries
      }
    val items = ArrayList<M3UPlaylistItem>(minOf(parsed.size, 1_024))
    for (entry in parsed) {
      checkCancellation()
      if (items.size >= limits.maxEntries) {
        throw M3ULimitException("Playlist exceeds ${limits.maxEntries} entries")
      }
      val mediaUrl = resolveMediaUrl(sourceUrl, entry.resource)
      if (mediaUrl.isNotEmpty()) {
        items +=
          M3UPlaylistItem(
            url = mediaUrl,
            title = entry.title ?: entry.tvgName ?: extractTitleFromUrl(mediaUrl),
            duration = entry.duration,
            tvgId = entry.tvgId,
            tvgName = entry.tvgName,
            tvgLogo = entry.tvgLogo?.let { resolveMediaUrl(sourceUrl, it) },
            groupTitle = entry.groupTitle,
            licenseType = entry.licenseType,
            licenseKey = entry.licenseKey?.let(::stripUriUserInfo),
            userAgent = entry.userAgent,
          )
      }
    }

    if (items.isEmpty()) return error("No valid media URLs found in playlist")
    val playlistName =
      overridePlaylistName?.takeIf(String::isNotBlank)
        ?: sourceUrl?.let(::extractPlaylistName)
        ?: "M3U Playlist"
    return M3UParseResult.Success(playlistName, items)
  }

  private fun resolveMediaUrl(
    sourceUrl: String?,
    entry: String,
  ): String {
    val optionStart = entry.indexOf('|')
    val resource = (if (optionStart >= 0) entry.substring(0, optionStart) else entry).trim()
    val optionSuffix = if (optionStart >= 0) entry.substring(optionStart) else ""
    if (resource.isEmpty()) return ""
    val parsedEntry = parseUriLeniently(resource)

    if (parsedEntry?.isAbsolute == true) {
      return normalizeLocalMediaReference(stripUriUserInfo(resource) + optionSuffix)
    }
    val source = sourceUrl ?: return normalizeLocalMediaReference(stripUriUserInfo(resource) + optionSuffix)
    val parsedSource = parseUriLeniently(source)

    if (parsedSource?.scheme.equals("http", true) || parsedSource?.scheme.equals("https", true)) {
      val resolved =
        stripUserInfo(parsedSource!!)
          .toString()
          .toHttpUrlOrNull()
          ?.resolve(".")
          ?.resolve(resource)
      if (resolved != null) {
        return resolved
          .newBuilder()
          .username("")
          .password("")
          .build()
          .toString() + optionSuffix
      }
    }

    NetworkPlaybackUri.resolveEntry(source, resource)?.let { return it + optionSuffix }
    if (File(resource).isAbsolute) return normalizeLocalMediaReference(resource + optionSuffix)
    if (parsedSource?.scheme == "content" && isPathBasedDocumentAuthority(parsedSource.authority)) {
      val sourceUri = Uri.parse(source)
      if (DocumentsContract.isTreeUri(sourceUri)) {
        val documentId = DocumentsContract.getDocumentId(sourceUri)
        val parent = documentId.substringAfter(':').substringBeforeLast('/', "")
        val child = Uri.decode(resource)
        val relativePath =
          (
            if (parent.isBlank()) {
              File(
                child,
              )
            } else {
              File(parent, child)
            }
          ).normalize().invariantSeparatorsPath
        if (relativePath == ".." || relativePath.startsWith("../")) return ""
        return DocumentsContract
          .buildDocumentUriUsingTree(
            sourceUri,
            "${documentId.substringBefore(':')}:$relativePath",
          ).toString() + optionSuffix
      }
    }

    if (parsedSource != null && (parsedSource.isAbsolute || parsedSource.rawAuthority != null)) {
      val safeBase = stripUserInfo(parsedSource).withoutQueryOrFragment().resolve(".")
      val resolved = runCatching { safeBase.resolve(parsedEntry ?: URI(resource)).normalize() }.getOrNull()
      if (resolved != null) {
        return normalizeLocalMediaReference(stripUserInfo(resolved).toString() + optionSuffix)
      }
    }

    val parent = File(source).parentFile ?: return stripUriUserInfo(resource) + optionSuffix
    return normalizeLocalMediaReference(File(parent, resource).normalize().path + optionSuffix)
  }

  private fun stripUriUserInfo(value: String): String {
    val resource = value.substringBefore('|')
    val suffix = value.substring(resource.length)
    val uri = parseUriLeniently(resource) ?: return stripUserInfoFallback(resource) + suffix
    return stripUserInfo(uri).toString() + suffix
  }

  private fun stripUserInfoFallback(value: String): String {
    val authorityStart = value.indexOf("://").takeIf { it >= 0 }?.plus(3) ?: return value
    val authorityEnd =
      value.indexOfAny(charArrayOf('/', '?', '#'), authorityStart).takeIf { it >= 0 } ?: value.length
    val at = value.lastIndexOf('@', authorityEnd - 1)
    return if (at >= authorityStart) value.removeRange(authorityStart, at + 1) else value
  }

  private fun stripUserInfo(uri: URI): URI {
    val authority = uri.rawAuthority ?: return uri
    if (uri.rawUserInfo == null) return uri
    val safeAuthority = authority.substringAfterLast('@')
    val rebuilt =
      buildString {
        uri.scheme?.let { append(it).append(':') }
        append("//").append(safeAuthority)
        append(uri.rawPath.orEmpty())
        uri.rawQuery?.let { append('?').append(it) }
        uri.rawFragment?.let { append('#').append(it) }
      }
    return URI(rebuilt)
  }

  private fun URI.withoutQueryOrFragment(): URI {
    if (rawQuery == null && rawFragment == null) return this
    val value = toString()
    val end = listOf(value.indexOf('?'), value.indexOf('#')).filter { it >= 0 }.minOrNull() ?: value.length
    return URI(value.substring(0, end))
  }

  private fun parseUriLeniently(value: String): URI? =
    runCatching { URI(value) }.getOrElse {
      runCatching { URI(value.replace(" ", "%20")) }.getOrNull()
    }

  private fun extractTitleFromUrl(url: String): String {
    val resource = url.substringBefore('|')
    val path = parseUriLeniently(resource)?.path ?: resource
    val filename = path.substringAfterLast('/')
    return decode(filename.substringBeforeLast('.'))
      .replace('_', ' ')
      .replace('-', ' ')
      .trim()
      .ifBlank { filename.take(60) }
  }

  private fun extractPlaylistName(sourceUrl: String): String {
    val safeSource = stripUriUserInfo(sourceUrl)
    val sourceUri = parseUriLeniently(safeSource)
    val path = sourceUri?.path ?: safeSource.substringBefore('?').substringBefore('#')
    val filename = path.substringAfterLast('/')
    val name = cleanPlaylistName(decode(filename), "M3U Playlist")
    return if (sourceUri?.scheme.equals("http", true) || sourceUri?.scheme.equals("https", true)) {
      name.replaceFirstChar { it.uppercase() }
    } else {
      name
    }
  }

  private fun cleanPlaylistName(
    filename: String,
    fallback: String,
  ): String =
    filename
      .substringBeforeLast('.')
      .replace('_', ' ')
      .replace('-', ' ')
      .trim()
      .ifBlank { fallback }

  private fun decode(value: String): String =
    runCatching { URLDecoder.decode(value, StandardCharsets.UTF_8.name()) }.getOrDefault(value)

  private fun error(message: String): M3UParseResult.Error = M3UParseResult.Error(message)

  private fun byteLimitMessage(limits: M3ULimits): String = "Playlist exceeds ${limits.maxBytes} bytes"

  private class M3ULimitException(
    message: String,
  ) : IOException(message)

  private class LimitedInputStream(
    input: InputStream,
    private val maxBytes: Long,
  ) : FilterInputStream(input) {
    private var byteCount = 0L

    override fun read(): Int {
      if (byteCount >= maxBytes) return readPastLimit()
      return super.read().also { if (it >= 0) byteCount++ }
    }

    override fun read(
      buffer: ByteArray,
      offset: Int,
      length: Int,
    ): Int {
      if (length == 0) return 0
      val remaining = maxBytes - byteCount
      if (remaining <= 0) return readPastLimit()
      return super.read(buffer, offset, minOf(length.toLong(), remaining).toInt()).also { read ->
        if (read > 0) byteCount += read
      }
    }

    private fun readPastLimit(): Int {
      if (super.read() == -1) return -1
      throw M3ULimitException("Playlist exceeds $maxBytes bytes")
    }
  }
}
