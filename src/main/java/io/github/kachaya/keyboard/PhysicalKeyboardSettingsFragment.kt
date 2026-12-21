package io.github.kachaya.keyboard

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import androidx.preference.PreferenceManager

/**
 * 物理キーボード設定サブ画面のフラグメントクラスです。
 */
class PhysicalKeyboardSettingsFragment : PreferenceFragmentCompat() {

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.kb_preferences_physical_keyboard, rootKey)

        KeyboardLayoutPreferenceHelper.setupPreference(
            preference = findPreference(KeyboardPrefKeys.current.physicalKeyboardType),
            defaultLayoutId = "none"
        )

        setupKeyPref(PhysicalKeyBinding.KEY_TOGGLE_EN_JP, "日英切り替えキー")
        setupKeyPref(PhysicalKeyBinding.KEY_JAPANESE_MODE, "日本語モード変更キー")
        setupKeyPref(PhysicalKeyBinding.KEY_ENGLISH_MODE, "英語モード変更キー")

        setupShortcutCustomizerPref()
        updateKeyPrefEnabledState()
    }

    override fun onResume() {
        super.onResume()
        updateShortcutCustomizerSummary()
    }

    private fun setupShortcutCustomizerPref() {
        val handler = onShortcutCustomizerClick
        val category = findPreference<PreferenceCategory>("category_shortcut_customizer")
        if (handler == null) {
            category?.isVisible = false
        } else {
            category?.isVisible = true
            findPreference<Preference>("ctrl_shortcut_customizer")?.let { pref ->
                updateShortcutCustomizerSummary()
                pref.setOnPreferenceClickListener {
                    handler(requireContext())
                    true
                }
            }
        }
    }

    private fun updateShortcutCustomizerSummary() {
        val pref = findPreference<Preference>("ctrl_shortcut_customizer") ?: return
        val context = context ?: return
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        val customJson = prefs.getString("pref_key_shortcuts_json", null)
        val items = KeyShortcutItem.fromJsonString(customJson, context)
        val customCount = items.count { !it.isReserved && it.actionId != "none" }
        pref.summary = "Ctrlキーや特殊キーとの組み合わせを定義 (全 ${items.size} 件 / 設定中: ${customCount} 件)"
    }

    private fun updateKeyPrefEnabledState() {
        findPreference<PreferenceCategory>("category_mode_keys")?.apply {
            isEnabled = true
            summary = null
        }
    }

    private fun setupKeyPref(
        prefKey: String,
        title: String,
        defaultSerialized: String = PhysicalKeyBinding.getDefaultSerialized(prefKey)
    ) {
        val pref = findPreference<Preference>(prefKey) ?: return
        val binding = PhysicalKeyBinding.load(requireContext(), prefKey)
        pref.summary = binding.displayLabel

        pref.setOnPreferenceClickListener {
            showKeyCaptureDialog(pref, prefKey, defaultSerialized, title)
            true
        }
    }

    private fun showKeyCaptureDialog(
        pref: Preference,
        prefKey: String,
        defaultSerialized: String,
        title: String
    ) {
        val context = requireContext()
        var capturedBinding = PhysicalKeyBinding.load(context, prefKey)

        val dialogView = LayoutInflater.from(context).inflate(R.layout.kb_dialog_key_capture, null)
        val keyLabelText = dialogView.findViewById<TextView>(R.id.text_captured_key)
        val buttonClear = dialogView.findViewById<Button>(R.id.button_clear)
        val buttonResetDefault = dialogView.findViewById<Button>(R.id.button_reset_default)

        keyLabelText.text = capturedBinding.displayLabel

        val dialog = AlertDialog.Builder(context)
            .setTitle(title)
            .setView(dialogView)
            .setPositiveButton("保存") { _, _ ->
                PhysicalKeyBinding.save(context, prefKey, capturedBinding)
                pref.summary = capturedBinding.displayLabel
            }
            .setNegativeButton("キャンセル", null)
            .create()

        buttonClear.setOnClickListener {
            capturedBinding = PhysicalKeyBinding(0)
            keyLabelText.text = capturedBinding.displayLabel
        }

        buttonResetDefault.setOnClickListener {
            capturedBinding = PhysicalKeyBinding.deserialize(defaultSerialized)
            keyLabelText.text = capturedBinding.displayLabel
        }

        dialog.setOnKeyListener { _, keyCode, event ->
            if (event.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false

            if (keyCode == KeyEvent.KEYCODE_BACK && event.repeatCount == 0) {
                dialog.dismiss()
                return@setOnKeyListener true
            }

            if (keyCode in MODIFIER_KEY_CODES) {
                return@setOnKeyListener true
            }

            val meta = PhysicalKeyBinding.getNormalizedMetaState(event)
            capturedBinding = PhysicalKeyBinding(keyCode, meta)
            keyLabelText.text = capturedBinding.displayLabel
            true
        }

        dialog.show()
    }

    companion object {
        /** ホスト IME 固有のショートカットカスタマイズ画面を起動するためのコールバック */
        var onShortcutCustomizerClick: ((Context) -> Unit)? = { context ->
            context.startActivity(Intent(context, KeyShortcutListActivity::class.java))
        }

        private val MODIFIER_KEY_CODES = setOf(
            KeyEvent.KEYCODE_FUNCTION,
            KeyEvent.KEYCODE_SHIFT_LEFT,
            KeyEvent.KEYCODE_SHIFT_RIGHT,
            KeyEvent.KEYCODE_CTRL_LEFT,
            KeyEvent.KEYCODE_CTRL_RIGHT,
            KeyEvent.KEYCODE_ALT_LEFT,
            KeyEvent.KEYCODE_ALT_RIGHT
        )
    }
}
