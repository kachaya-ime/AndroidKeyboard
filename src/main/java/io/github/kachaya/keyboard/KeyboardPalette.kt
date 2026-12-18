package io.github.kachaya.keyboard

import android.content.Context
import androidx.core.content.ContextCompat

/**
 * 画面キーボード全体の動的カラーパレット（キー背景色、文字色、押下色、アクティブ色等）を一元保持するデータクラスです。
 */
data class KeyboardPalette(
    val isDark: Boolean,
    val keyBg: Int,
    val actionKeyBg: Int,
    val keyPressedBg: Int,
    val actionKeyPressedBg: Int,
    val activeKeyBg: Int,
    val activeKeyPressedBg: Int,
    val keyText: Int,
    val keySubText: Int,
    val activeKeyText: Int,
    val disabledBg: Int,
    val strokeBorderColor: Int
) {
    companion object {
        /**
         * Context および現在のテーマ（Dark / Light）から [KeyboardPalette] を生成します。
         */
        fun from(context: Context, isDark: Boolean = KeyboardThemeManager.isDarkTheme(context)): KeyboardPalette {
            val themedContext = KeyboardThemeManager.getThemedContext(context)
            val keyBg = ContextCompat.getColor(themedContext, R.color.kb_character_button_bg_normal)
            val actionKeyBg = ContextCompat.getColor(themedContext, R.color.kb_function_button_bg_normal)
            val keyPressedBg = ContextCompat.getColor(themedContext, R.color.kb_character_button_bg_pressed)
            val actionKeyPressedBg = ContextCompat.getColor(themedContext, R.color.kb_function_button_bg_pressed)
            val activeKeyBg = ContextCompat.getColor(themedContext, R.color.kb_button_bg_selected)
            val activeKeyPressedBg = ContextCompat.getColor(themedContext, R.color.kb_button_bg_pressed)
            val keyText = ContextCompat.getColor(themedContext, R.color.kb_character_button_fg)
            val keySubText = ContextCompat.getColor(themedContext, R.color.kb_neutral_variant_70)
            val activeKeyText = ContextCompat.getColor(themedContext, R.color.kb_character_button_fg)
            val disabledBg = ContextCompat.getColor(themedContext, R.color.kb_neutral_variant_40)
            val strokeBorderColor = ContextCompat.getColor(themedContext, R.color.kb_candidate_stroke_border)

            return KeyboardPalette(
                isDark = isDark,
                keyBg = keyBg,
                actionKeyBg = actionKeyBg,
                keyPressedBg = keyPressedBg,
                actionKeyPressedBg = actionKeyPressedBg,
                activeKeyBg = activeKeyBg,
                activeKeyPressedBg = activeKeyPressedBg,
                keyText = keyText,
                keySubText = keySubText,
                activeKeyText = activeKeyText,
                disabledBg = disabledBg,
                strokeBorderColor = strokeBorderColor
            )
        }
    }
}
