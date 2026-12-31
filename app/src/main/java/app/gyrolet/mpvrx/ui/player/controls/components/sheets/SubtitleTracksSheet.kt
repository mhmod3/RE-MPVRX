/*
 * SPDX-License-Identifier: AGPL-3.0-or-later
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published
 * by the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package app.gyrolet.mpvrx.ui.player.controls.components.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.gyrolet.mpvrx.R
import app.gyrolet.mpvrx.presentation.components.PlayerSheetAction
import app.gyrolet.mpvrx.presentation.components.TrackSheet
import app.gyrolet.mpvrx.ui.icons.Icons
import app.gyrolet.mpvrx.ui.player.TrackNode
import app.gyrolet.mpvrx.ui.player.controls.components.panels.DelayType
import app.gyrolet.mpvrx.ui.player.controls.components.panels.TrackSyncRow
import app.gyrolet.mpvrx.ui.player.controls.components.rememberTvInitialFocusRequester
import app.gyrolet.mpvrx.ui.player.controls.components.tvFocusHighlight
import app.gyrolet.mpvrx.ui.player.controls.components.tvInitialFocus
import app.gyrolet.mpvrx.ui.theme.AppConnectedShapeTokens
import app.gyrolet.mpvrx.ui.theme.ConnectedLayout
import app.gyrolet.mpvrx.ui.theme.appPressFeedback
import app.gyrolet.mpvrx.ui.theme.connectedShape
import app.gyrolet.mpvrx.ui.theme.spacing
import app.gyrolet.mpvrx.ui.utils.rememberAppHaptics
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import java.util.Locale
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

sealed class SubtitleItem {
  data class Track(
    val node: TrackNode,
  ) : SubtitleItem()

  data class Header(
    val title: String,
  ) : SubtitleItem()

  object Divider : SubtitleItem()

  object Off : SubtitleItem()
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SubtitlesSheet(
  tracks: ImmutableList<TrackNode>,
  onToggleSubtitle: (Int) -> Unit,
  isSubtitleSelected: (Int) -> Boolean,
  subtitleSelectionIndicator: (Int) -> String?,
  onAddSubtitle: () -> Unit,
  onOpenSubtitleSettings: () -> Unit,
  onRemoveSubtitle: (Int) -> Unit,
  onOpenOnlineSearch: () -> Unit,
  onDismissRequest: () -> Unit,
  subtitlesOff: Boolean = false,
  onDisableSubtitles: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val initialFocusRequester = rememberTvInitialFocusRequester()
  val languages = remember(tracks) {
    tracks.mapNotNull { it.effectiveLang?.trim()?.lowercase(Locale.ROOT)?.takeIf(String::isNotEmpty) }.distinct().sorted()
  }
  var filter by remember(languages) { mutableStateOf<String?>(null) }
  val items =
    remember(tracks, filter) {
      val list = mutableListOf<SubtitleItem>()
      list.add(SubtitleItem.Off)
      val visible = tracks.filter { filter == null || it.effectiveLang?.trim().equals(filter, ignoreCase = true) }
      val (external, internal) = visible.partition { it.external == true }

      if (internal.isNotEmpty() || external.isNotEmpty()) {
        list.add(SubtitleItem.Header(if (internal.isNotEmpty()) "Embedded Subtitles" else "Local Subtitles"))
        internal.forEach { track ->
          list.add(SubtitleItem.Track(track))
        }
        if (internal.isNotEmpty() && external.isNotEmpty()) {
          list.add(SubtitleItem.Header("External Subtitles"))
        }
        external.forEach { track ->
          list.add(SubtitleItem.Track(track))
        }
      }

      list.toImmutableList()
    }

  val rowShapes = remember(items) { playerConnectedEntryShapes(items) { it is SubtitleItem.Track } }

  TrackSheet(
    onDismissRequest = onDismissRequest,
    title = stringResource(R.string.btn_label_subtitles),
    modifier = modifier,
    adjustmentsFirst = true,
    hasLanguages = languages.size > 1,
    languages = { layout ->
      item { TrackSectionTitle(stringResource(R.string.pref_subtitles_search_languages)) }
      itemsIndexed(listOf<String?>(null) + languages, key = { _, code -> "lang:" + code.orEmpty() }) { index, code ->
        val shape = connectedShape(index, languages.size + 1, layout)
        val active = code == filter
        val label = if (code == null) stringResource(R.string.track_all_languages) else {
          remember(code, Locale.getDefault()) {
            Locale.forLanguageTag(code).displayLanguage.takeIf { it.isNotBlank() } ?: code
          }
        }
        Text(
          text = label,
          color = trackInk(active),
          style = MaterialTheme.typography.titleMedium,
          modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
            .tvFocusHighlight(shape).clip(shape)
            .background(trackSurface(active))
            .playerSheetOutline(shape, active)
            .selectable(selected = active, role = Role.RadioButton) { filter = code }
            .padding(horizontal = 12.dp, vertical = 12.dp),
        )
      }
    },
    tracks = {
      itemsIndexed(
        items,
        key = { _, item ->
          when (item) {
            is SubtitleItem.Track -> item.node.id
            is SubtitleItem.Header -> item.title
            is SubtitleItem.Off -> "off"
            is SubtitleItem.Divider -> "divider"
          }
        },
        contentType = { _, item -> item.javaClass.simpleName },
      ) { index, item ->
        when (item) {
          is SubtitleItem.Track -> {
            val track = item.node
            // Only consecutive tracks within the same section connect; headers and Off break groups.
            SubtitleTrackRow(
              shape = checkNotNull(rowShapes[index]),
              track = track,
              isSelected = isSubtitleSelected(track.id),
              selectionIndicator = subtitleSelectionIndicator(track.id),
              isExternal = track.external == true,
              onToggle = { onToggleSubtitle(track.id) },
              onRemove = { onRemoveSubtitle(track.id) },
            )
          }
          is SubtitleItem.Header -> {
            TrackSectionTitle(item.title)
          }
          is SubtitleItem.Off -> {
            val haptics = rememberAppHaptics()
            val shape = connectedShape(0, 1, ConnectedLayout.Vertical)
            Surface(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 8.dp, vertical = 2.dp)
                  .tvInitialFocus(initialFocusRequester)
                  .tvFocusHighlight(shape)
                  .clip(shape)
                  .selectable(selected = subtitlesOff, role = Role.RadioButton) {
                    onDisableSubtitles()
                    if (!subtitlesOff) haptics.selection(false)
                  },
              shape = shape,
              color = trackSurface(subtitlesOff),
              border = playerSheetBorder(subtitlesOff),
            ) {
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .heightIn(
                      min = 56.dp,
                    ).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Text(
                  stringResource(R.string.player_sheets_off),
                  style = MaterialTheme.typography.titleMedium,
                  color = trackInk(subtitlesOff),
                  modifier = Modifier.weight(1f),
                )
                TrackCheck(subtitlesOff)
              }
            }
          }
          SubtitleItem.Divider -> {
            HorizontalDivider(
              modifier =
                Modifier.padding(
                  horizontal = MaterialTheme.spacing.medium,
                  vertical = MaterialTheme.spacing.small,
                ),
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            )
          }
        }
      }
    },
    adjustments = {
      item(key = "subtitle_actions") {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 2.dp), verticalArrangement = Arrangement.spacedBy(AppConnectedShapeTokens.spacing)) {
          val actionCount = 3
          PlaybackActionRow(
            Icons.RoundedFilled.Search,
            stringResource(R.string.pref_subtitle_search_title),
            onOpenOnlineSearch,
            shape = connectedShape(0, actionCount, ConnectedLayout.Vertical),
          )
          PlaybackActionRow(Icons.RoundedFilled.Add, stringResource(R.string.player_sheets_add_ext_sub), onAddSubtitle, shape = connectedShape(1, actionCount, ConnectedLayout.Vertical))
          PlaybackActionRow(
            Icons.RoundedFilled.Palette,
            stringResource(R.string.player_sheets_subtitles_settings_title),
            onOpenSubtitleSettings,
            shape = connectedShape(2, actionCount, ConnectedLayout.Vertical),
          )
        }
      }
      item(key = "track_sync") {
        TrackSyncRow(DelayType.Subtitle)
      }

    },
  )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SubtitleTrackRow(
  track: TrackNode,
  isSelected: Boolean,
  selectionIndicator: String?,
  isExternal: Boolean,
  onToggle: () -> Unit,
  onRemove: () -> Unit,
  modifier: Modifier = Modifier,
  shape: Shape = connectedShape(0, 1, ConnectedLayout.Vertical),
) {
  val haptics = rememberAppHaptics()
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val containerColor = trackSurface(isSelected, pressed)
  val badges = subtitleTrackBadges(track, selectionIndicator, isExternal)
  val toggleModifier =
    Modifier
      .tvFocusHighlight(shape)
      .appPressFeedback(interactionSource, pressedScale = 0.985f)
      .clip(shape)
      .toggleable(
        value = isSelected,
        role = Role.Checkbox,
        interactionSource = interactionSource,
        indication = androidx.compose.material3.ripple(),
        onValueChange = { selected ->
          onToggle()
          haptics.selection(selected)
        },
      )
  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 2.dp)
        .then(if (isExternal) Modifier.clip(shape) else toggleModifier),
    shape = shape,
    color = containerColor,
    border = playerSheetBorder(isSelected),
    contentColor = trackInk(isSelected),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Row(
        modifier =
          Modifier
            .weight(1f)
            .then(if (isExternal) toggleModifier else Modifier)
            .heightIn(min = 52.dp).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
          Text(
            text = getTrackTitle(track),
            style = MaterialTheme.typography.titleMedium,
            color = trackInk(isSelected),
          )
          TrackBadgeFlow(badges = badges, selected = isSelected)
        }
        TrackCheck(isSelected)
      }
      if (isExternal) {
        Row(
          modifier = Modifier.padding(end = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          PlayerSheetAction(Icons.RoundedFilled.Delete, stringResource(R.string.ui_remove), onRemove)
        }
      }
    }
  }
}

@Composable
private fun subtitleTrackBadges(
  track: TrackNode,
  selectionIndicator: String?,
  isExternal: Boolean,
): List<TrackBadge> {
  val primaryLabel = stringResource(R.string.track_badge_primary)
  val secondaryLabel = stringResource(R.string.track_badge_secondary)
  val defaultLabel = stringResource(R.string.theme_default)
  val forcedLabel = stringResource(R.string.track_badge_forced)
  val externalLabel = stringResource(R.string.track_badge_external)
  return remember(
    track,
    selectionIndicator,
    isExternal,
    primaryLabel,
    secondaryLabel,
    defaultLabel,
    forcedLabel,
    externalLabel,
  ) {
    buildList {
      selectionIndicator?.let { indicator ->
        val label =
          when (indicator) {
            "P" -> primaryLabel
            "S" -> secondaryLabel
            else -> indicator
          }
        add(TrackBadge(label, emphasized = true))
      }
      track.effectiveLang?.takeIf(String::isNotBlank)?.let { add(TrackBadge(it.uppercase(Locale.ROOT))) }
      (track.codec?.takeIf(String::isNotBlank) ?: track.codecDesc?.takeIf(String::isNotBlank))
        ?.let { add(TrackBadge(it.uppercase(Locale.ROOT))) }
      if (track.default == true) add(TrackBadge(defaultLabel))
      if (track.forced == true) add(TrackBadge(forcedLabel))
      if (track.hearingImpaired == true) add(TrackBadge("SDH"))
      if (isExternal) add(TrackBadge(externalLabel))
    }.distinctBy(TrackBadge::text)
  }
}
