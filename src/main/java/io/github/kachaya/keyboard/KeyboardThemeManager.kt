package io.github.kachaya.keyboard

import android.content.Context
import android.content.res.Configuration
import androidx.preference.PreferenceManager
import java.util.concurrent.CopyOnWriteArrayList

/**
 * 画面キーボードのテーマ（ライト／ダーク／システム連動）の判定および
 * テーマ適用済み Context / カラーパレットの生成・状態リスナーを一元管理するオブジェクトです。
 */
object KeyboardThemeManager {

    /** テーマ変更イベントを購読するリスナーインターフェース */
    fun interface OnThemeChangeListener {
        /** テーマ設定や夜間モードが変更された際に呼び出されます。 */
        fun onThemeChanged(isDark: Boolean)
    }

    private val listeners = CopyOnWriteArrayList<OnThemeChangeListener>()

    /**
     * SharedPreferences のテーマ設定キー名。
     * [KeyboardPrefKeys.current.keyboardTheme] に自動連動します。
     */
    var prefKey: String
        get() = KeyboardPrefKeys.current.keyboardTheme
        set(value) {
            KeyboardPrefKeys.current = KeyboardPrefKeys.current.copy(keyboardTheme = value)
        }

    enum class ThemeMode {
        AUTO,
        LIGHT,
        DARK;

        companion object {
            fun fromString(value: String?): ThemeMode = when (value?.lowercase()) {
                "light" -> LIGHT
                "dark" -> DARK
                "system", "auto" -> AUTO
                else -> AUTO
            }
        }
    }

    /**
     * 現在設定されている ThemeMode を返します。
     */
    fun getThemeMode(context: Context): ThemeMode {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val value = prefs.getString(prefKey, "auto")
        return ThemeMode.fromString(value)
    }

    /**
     * 現在のテーマ設定とシステム状態に基づいて、ダークテーマであるかどうかを判定します。
     */
    fun isDarkTheme(context: Context): Boolean = when (getThemeMode(context)) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.AUTO -> {
            (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }
    }

    /**
     * キーボード用テーマ（ライト／ダーク）および AppCompat テーマが適用された Context を生成して返します。
     * リソース（colors, drawables, styles）を DayNight 切り替えする際に使用します。
     */
    fun getThemedContext(context: Context): Context {
        val mode = getThemeMode(context)
        val config = Configuration(context.resources.configuration).apply {
            if (mode != ThemeMode.AUTO) {
                uiMode = when (mode) {
                    ThemeMode.DARK -> (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_YES
                    ThemeMode.LIGHT -> (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_NO
                    else -> uiMode
                }
            }
        }
        val configContext = context.createConfigurationContext(config)
        return androidx.appcompat.view.ContextThemeWrapper(configContext, androidx.appcompat.R.style.Theme_AppCompat_DayNight_NoActionBar)
    }

    /**
     * 現在のテーマ設定に応じた [KeyboardPalette] を生成して返します。
     */
    fun getPalette(context: Context): KeyboardPalette = KeyboardPalette.from(context, isDarkTheme(context))

    /**
     * 現在のテーマ設定に応じた [CandidateColors] を生成して返します。
     */
    fun getCandidateColors(context: Context): CandidateColors = CandidateColors.from(context)

    /**
     * テーマ変更リスナーを登録します。
     */
    fun addOnThemeChangeListener(listener: OnThemeChangeListener) {
        listeners.addIfAbsent(listener)
    }

    /**
     * テーマ変更リスナーを解除します。
     */
    fun removeOnThemeChangeListener(listener: OnThemeChangeListener) {
        listeners.remove(listener)
    }

    /**
     * テーマが変更されたことを全リスナーへ通知します。
     */
    fun notifyThemeChanged(context: Context) {
        val isDark = isDarkTheme(context)
        for (listener in listeners) {
            listener.onThemeChanged(isDark)
        }
    }
}
