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
    // The audio visualizer renderers were removed with the in-app music player, and the
    // seekbar's audio-reactive overlay lost its data source there, so these keys drove nothing.
    "audio_visualizer_style",
    "show_audio_visualizer",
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
    // AI integration (PR #15): these keys drive nothing any more.
    "ai_anthropic_api_key",
    "ai_auto_translate_languages",
    "ai_available_models",
    "ai_available_models_anthropic",
    "ai_available_models_custom_openai",
    "ai_available_models_groq",
    "ai_available_models_openai",
    "ai_available_models_opencode",
    "ai_available_models_openrouter",
    "ai_available_models_together",
    "ai_custom_openai_api_key",
    "ai_custom_openai_base_url",
    "ai_custom_prompt",
    "ai_custom_prompt_enabled",
    "ai_custom_rename_prompt",
    "ai_custom_subtitle_format_prompt",
    "ai_custom_subtitle_translation_prompt",
    "ai_enabled",
    "ai_groq_api_key",
    "ai_last_verified",
    "ai_openai_api_key",
    "ai_opencode_api_key",
    "ai_openrouter_api_key",
    "ai_provider",
    "ai_rename_enabled",
    "ai_selected_model",
    "ai_selected_model_anthropic",
    "ai_selected_model_custom_openai",
    "ai_selected_model_groq",
    "ai_selected_model_openai",
    "ai_selected_model_opencode",
    "ai_selected_model_openrouter",
    "ai_selected_model_together",
    "ai_subtitle_format_enabled",
    "ai_subtitle_translation_enabled",
    "ai_subtitle_translation_first_time",
    "ai_together_api_key",
    // Ambient Mode (PR #5): these keys drive nothing any more.
    "ambient_ambilight_blur_samples",
    "ambient_ambilight_fade_curve",
    "ambient_ambilight_intensity",
    "ambient_ambilight_opacity",
    "ambient_ambilight_sat_boost",
    "ambient_ambilight_spread",
    "ambient_ambilight_vignette",
    "ambient_ambilight_warmth",
    "ambient_battery_saver",
    "ambient_blur_samples",
    "ambient_cinema_blur_samples",
    "ambient_cinema_fade_curve",
    "ambient_cinema_intensity",
    "ambient_cinema_opacity",
    "ambient_cinema_sat_boost",
    "ambient_cinema_spread",
    "ambient_cinema_vignette",
    "ambient_cinema_warmth",
    "ambient_echo_blur_samples",
    "ambient_echo_fade_curve",
    "ambient_echo_intensity",
    "ambient_echo_opacity",
    "ambient_echo_sat_boost",
    "ambient_echo_spread",
    "ambient_echo_vignette",
    "ambient_echo_warmth",
    "ambient_enabled",
    "ambient_fade_curve",
    "ambient_glow_edge_blend",
    "ambient_glow_intensity",
    "ambient_max_radius",
    "ambient_mirror_blur_samples",
    "ambient_mirror_fade_curve",
    "ambient_mirror_intensity",
    "ambient_mirror_opacity",
    "ambient_mirror_sat_boost",
    "ambient_mirror_spread",
    "ambient_mirror_vignette",
    "ambient_mirror_warmth",
    "ambient_opacity",
    "ambient_sat_boost",
    "ambient_style",
    "ambient_vignette_strength",
    "ambient_warmth",
    "ambient_youtube_edge_blend",
    // Anime4K upscaling (PR #4): these keys drive nothing any more.
    "anime4k_darken",
    "anime4k_deblur",
    "anime4k_in_4k",
    "anime4k_mode",
    "anime4k_quality",
    "anime4k_thin",
    "enable_anime4k",
    // Lua/JS scripting and custom buttons (PR #9, #10): these keys drive nothing any more.
    "custom_buttons_json",
    "enable_lua_scripts",
    "selected_lua_scripts",
    // Google Cast (PR #2): these keys drive nothing any more.
    "cast_button_migration_complete",
    // In-app music player UI, artwork fetchers and lyrics (PR #19): these keys drive nothing any more.
    "audio_ambient_mode",
    "audio_animated_album_artwork",
    "audio_animated_artwork_apple_music",
    "audio_animated_artwork_spotify",
    "audio_animated_artwork_tidal",
    "audio_dual_pane_for_tablet",
    "audio_full_artwork",
    "audio_high_quality_artwork",
    "audio_immersive_artwork",
    "audio_show_volume_slider",
    "audio_tap_artwork_side_to_seek",
    "audio_wavy_seekbar",
    "floating_lyrics_dock_end",
    "floating_lyrics_enabled",
    "floating_lyrics_y",
    "lyrics_auto_fetch_online",
    "lyrics_auto_translate",
    "lyrics_estimated_word_animation",
    "lyrics_target_language",
    "spotify_sp_dc_cookie",
    // Audiobook Library (PR #17): these keys drive nothing any more.
    "media_server_audiobook_source_provider",
    // Player layout migration flags and leftovers of removed feature areas.
    "switch_player_layout_button_migration_complete",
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
