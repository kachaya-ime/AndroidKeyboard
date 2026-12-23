package io.github.kachaya.keyboard

/**
 * `:keyboard` モジュールが参照する SharedPreferences キー名の定義。
 * ホスト IME ごとに独自のキー名を使用したい場合は、[current] を差し替えて利用します。
 */
data class KeyboardPrefKeys(
    val keyboardType: String = "keyboard_type",
    val keyboardTheme: String = "keyboard_theme",
    val hapticFeedback: String = "haptic_feedback",
    val soundFeedback: String = "sound_feedback",
    val showAnnotation: String = "show_annotation",
    val keyboardHeightScale: String = "keyboard_height_scale",
    val candidateHeightScale: String = "candidate_height_scale",
    val physicalKeyboardLayout: String = "physical_keyboard_layout",
    val physicalKeyboardType: String = "physical_keyboard_type",
    val strokeAlign: String = "stroke_align",
    val strokeWidthScale: String = "stroke_width_scale",
    val tabletAlign: String = "tablet_align",
    val tabletWidthScale: String = "tablet_width_scale",
    val tooltipPosition: String = "tooltip_position"
) {
    companion object {
        @Volatile
        var current: KeyboardPrefKeys = KeyboardPrefKeys()
    }
}
