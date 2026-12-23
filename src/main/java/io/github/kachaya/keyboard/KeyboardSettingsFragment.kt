package io.github.kachaya.keyboard

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat

/**
 * 画面キーボード設定サブ画面のフラグメントクラスです。
 *
 * キーボード種別、テーマ、入力フィードバック（振動・音）、
 * 各種レイアウト（QWERTY, Tablet, Niko, Stroke, 記号バー等）の高さ・寄せ・フローティング候補設定を管理します。
 */
class KeyboardSettingsFragment : PreferenceFragmentCompat() {

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.kb_preferences_screen_keyboard, rootKey)

        KeyboardLayoutPreferenceHelper.setupKeyboardSettingsScreen(
            fragment = this,
            keyboardTypeKey = KeyboardPrefKeys.current.keyboardType,
            defaultLayoutId = "qwerty",
            availableProviders = KeyboardLayoutRegistry.userSelectableProviders
        )

        setupCustomizerPref("symbols_customizer", "custom_builtin_layout", "記号バーのカスタマイズ")
        setupCustomizerPref("keyboard_customizer_qwerty", "custom_qwerty_layout", "QWERTY配列のカスタマイズ")
        setupCustomizerPref("keyboard_customizer_tablet", "custom_tablet_layout", "Tablet配列のカスタマイズ")
    }

    private fun setupCustomizerPref(prefKey: String, layoutPrefKey: String, title: String) {
        findPreference<Preference>(prefKey)?.setOnPreferenceClickListener {
            val context = requireContext()
            val handler = onKeyboardCustomizerClick
            if (handler != null) {
                handler(context, layoutPrefKey, title)
            } else {
                val intent = Intent(context, KeyboardCustomizerActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
                    putExtra("pref_key", layoutPrefKey)
                    putExtra("title", title)
                }
                context.startActivity(intent)
            }
            true
        }
    }

    companion object {
        /**
         * キー配列カスタマイザー画面を起動するカスタムハンドラ。
         */
        var onKeyboardCustomizerClick: ((context: Context, layoutPrefKey: String, title: String) -> Unit)? = null
    }
}
