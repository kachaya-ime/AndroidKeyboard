package io.github.kachaya.keyboard

import android.content.Context
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan

/**
 * モード切り替えキー（例: 「あ1」や「あa」）用に
 * 現在アクティブな文字と非アクティブな文字の色を視覚的に描き分ける 2色ハイライト Spannable テキストの生成ヘルパー。
 */
object KeyTextBuilder {

    /**
     * 入力モード切り替えキー（かな／数字など）用の2色ハイライト Spannable テキストを生成します。
     *
     * @param context コンテキスト
     * @param inputMode 現在の入力モード
     * @param isDark ダークテーマかどうか
     */
    fun buildInputModeKeyText(
        context: Context,
        inputMode: InputMode,
        isDark: Boolean = KeyboardThemeManager.isDarkTheme(context)
    ): CharSequence {
        val palette = KeyboardPalette.from(context, isDark)
        val mainColor = palette.keyText
        val subColor = palette.keySubText

        val hColor = if (inputMode == InputMode.HIRAGANA) mainColor else subColor
        val nColor = if (inputMode == InputMode.NUMERIC) mainColor else subColor

        return SpannableStringBuilder().apply {
            val hStart = length
            append("あ")
            setSpan(ForegroundColorSpan(hColor), hStart, length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)

            val nStart = length
            append("1")
            setSpan(ForegroundColorSpan(nColor), nStart, length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }

    /**
     * 言語切り替えキー（かな／英数など）用の2色ハイライト Spannable テキストを生成します。
     *
     * @param context コンテキスト
     * @param isEnglishMode 英語入力モードかどうか
     * @param isDark ダークテーマかどうか
     */
    fun buildLangKeyText(
        context: Context,
        isEnglishMode: Boolean,
        isDark: Boolean = KeyboardThemeManager.isDarkTheme(context)
    ): CharSequence {
        val palette = KeyboardPalette.from(context, isDark)
        val mainColor = palette.keyText
        val subColor = palette.keySubText

        val hColor = if (!isEnglishMode) mainColor else subColor
        val aColor = if (isEnglishMode) mainColor else subColor

        return SpannableStringBuilder().apply {
            val hStart = length
            append("あ")
            setSpan(ForegroundColorSpan(hColor), hStart, length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)

            val aStart = length
            append("a")
            setSpan(ForegroundColorSpan(aColor), aStart, length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
    }
}
