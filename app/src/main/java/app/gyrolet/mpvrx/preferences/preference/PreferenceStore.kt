/*
 * SPDX-License-Identifier: AGPL-3.0-or-later
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published
 * by the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package app.gyrolet.mpvrx.preferences.preference

// Removed clipboard prompt state must never be restored or transferred as a setting.
internal const val LEGACY_CLIPBOARD_LINK_KEY = "last_offered_clipboard_link"

/**
 * Keys whose feature no longer exists. The media-server browsing (Jellyfin, Navidrome and Seerr)
 * was removed, but a backup or sync file written by an older build can still carry its state;
 * restoring one must not resurrect settings nothing reads any more, and Seerr keys hold account
 * data for a login this build cannot use.
 */
private val RETIRED_PREFERENCE_KEYS =
  setOf(
    LEGACY_CLIPBOARD_LINK_KEY,
    "media_server_music_source_provider",
    "jellyfin_last_server_id",
    "jellyfin_layout_mode",
    "jellyfin_music_view_mode",
    "jellyfin_music_sort_field",
    "jellyfin_music_sort_order",
    "navidrome_view_mode",
    "navidrome_sort_field",
    "navidrome_sort_order",
    "music_view_mode",
    "music_sort_field",
    "music_sort_order",
    "show_jellyfin_tab",
    "show_music_tab",
    "seerr_server_url",
    "seerr_api_key",
    "seerr_use_jellyfin_auth",
    "seerr_is_logged_in",
    "seerr_username",
    "seerr_user_id",
    "seerr_user_display_name",
    "seerr_user_email",
    "seerr_user_permissions",
    "seerr_user_avatar",
    // Wallpapers, animated backgrounds, and the liquid-glass effect were removed as features.
    "background_type",
    "background_parallax",
    "background_over_wallpaper",
    "seasonal_themes",
    "random_background_interval",
    "last_random_background",
    "last_random_background_day",
    "custom_wallpaper_uri",
    "custom_wallpaper_zoom",
    "custom_wallpaper_offset_x",
    "custom_wallpaper_offset_y",
    "custom_wallpaper_scale_mode",
    "custom_wallpaper_blur",
    "custom_wallpaper_alpha",
    "custom_wallpaper_use_colors",
    "liquid_glass_enabled",
    "liquid_glass_in_hdr",
    "liquid_glass_in_video_player",
    "liquid_glass_in_audio_player",
    "liquid_glass_opacity",
    "liquid_glass_blur",
    "liquid_glass_refraction_height",
    "liquid_glass_refraction_amount",
    "liquid_glass_depth_effect",
    "liquid_glass_chromatic_aberration",
    "liquid_glass_vibrancy",
    "liquid_glass_saturation",
    "liquid_glass_brightness",
    "liquid_glass_contrast",
    "liquid_glass_highlight_style",
    "liquid_glass_highlight_strength",
    "liquid_glass_highlight_width",
    "liquid_glass_highlight_blur",
  )

internal fun isRetiredPreference(key: String?): Boolean = key != null && key in RETIRED_PREFERENCE_KEYS

interface PreferenceStore {
  fun getString(
    key: String,
    defaultValue: String = "",
  ): Preference<String>

  fun getLong(
    key: String,
    defaultValue: Long = 0,
  ): Preference<Long>

  fun getInt(
    key: String,
    defaultValue: Int = 0,
  ): Preference<Int>

  fun getFloat(
    key: String,
    defaultValue: Float = 0f,
  ): Preference<Float>

  fun getBoolean(
    key: String,
    defaultValue: Boolean = false,
  ): Preference<Boolean>

  fun getStringSet(
    key: String,
    defaultValue: Set<String> = emptySet(),
  ): Preference<Set<String>>

  fun <T> getObject(
    key: String,
    defaultValue: T,
    serializer: (T) -> String,
    deserializer: (String) -> T,
  ): Preference<T>

  fun getAll(): Map<String, *>

  /** The kind the app reads [key] as, or null if no preference declared it. */
  fun declaredKind(key: String): PreferenceKind? = null

  /** Whether [value] loads for a structured preference stored as text under [key]. */
  fun acceptsStoredText(
    key: String,
    value: String,
  ): Boolean = true
}

enum class PreferenceKind {
  STRING,
  INT,
  LONG,
  FLOAT,
  BOOLEAN,
  STRING_SET,
}

inline fun <reified T : Enum<T>> PreferenceStore.getEnum(
  key: String,
  defaultValue: T,
): Preference<T> =
  getObject(
    key = key,
    defaultValue = defaultValue,
    serializer = { it.name },
    deserializer = {
      try {
        enumValueOf(it)
      } catch (_: IllegalArgumentException) {
        defaultValue
      }
    },
  )
