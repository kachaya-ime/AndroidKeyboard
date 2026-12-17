package io.github.kachaya.keyboard

import androidx.preference.ListPreference
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat

/**
 * 画面キーボード選択用 [ListPreference] に、
 * 登録された [KeyboardLayoutProvider] から動的に選択肢（entries / entryValues）を設定するヘルパーオブジェクト。
 */
object KeyboardLayoutPreferenceHelper {

    /**
     * 指定された [KeyboardLayoutProvider] リストに基づいて、
     * ListPreference の選択肢および値を設定します。
     *
     * @param preference 対象の ListPreference
     * @param availableProviders 選択肢として表示するレイアウトプロバイダの一覧（デフォルトは KeyboardLayoutRegistry の登録一覧）
     * @param defaultLayoutId 現在値が無効または空の場合に設定するデフォルトレイアウトID
     */
    fun setupPreference(
        preference: ListPreference?,
        availableProviders: List<KeyboardLayoutProvider> = KeyboardLayoutRegistry.userSelectableProviders,
        defaultLayoutId: String = "qwerty"
    ) {
        if (preference == null) return

        val entries = availableProviders.map { it.displayName }.toTypedArray()
        val values = availableProviders.map { it.layoutId }.toTypedArray()

        preference.entries = entries
        preference.entryValues = values

        // 現在の値が空または選択肢に含まれていない場合はデフォルト値をセット
        if (preference.value.isNullOrEmpty() || !values.contains(preference.value)) {
            preference.value = defaultLayoutId
        }
    }

    /**
     * 画面キーボード設定フラグメント全体に対して、キーボード種類選択肢の構築と
     * 選択肢に含まれていないプロバイダの設定カテゴリ（ニコタッチ設定等）の自動非表示制御を一括して行います。
     *
     * @param fragment 設定画面フラグメント
     * @param keyboardTypeKey キーボード選択Preferenceのキー
     * @param defaultLayoutId デフォルトレイアウトID
     * @param availableProviders 利用可能なレイアウトプロバイダ一覧
     */
    fun setupKeyboardSettingsScreen(
        fragment: PreferenceFragmentCompat,
        keyboardTypeKey: String = "keyboard_type",
        defaultLayoutId: String = "qwerty",
        availableProviders: List<KeyboardLayoutProvider> = KeyboardLayoutRegistry.userSelectableProviders
    ) {
        val pref = fragment.findPreference<ListPreference>(keyboardTypeKey)
        setupPreference(
            preference = pref,
            availableProviders = availableProviders,
            defaultLayoutId = defaultLayoutId
        )

        val availableIds = availableProviders.map { it.layoutId.lowercase() }.toSet()

        // 選択可能リストに含まれていないレイアウトの設定カテゴリ（例: niko が無ければ category_niko）を自動除去
        if (!availableIds.contains("niko")) {
            fragment.findPreference<PreferenceCategory>("category_niko")?.let { category ->
                fragment.preferenceScreen.removePreference(category)
            }
        }
    }

    /**
     * 許可されたレイアウトIDリストとプロバイダ検索関数を用いて、
     * ListPreference の選択肢を設定します。
     *
     * @param preference 対象の ListPreference
     * @param allowedLayoutIds 表示を許可するレイアウトID一覧
     * @param providerLookup IDから KeyboardLayoutProvider を検索する関数
     * @param defaultLayoutId デフォルトレイアウトID
     */
    fun setupPreferenceWithIds(
        preference: ListPreference?,
        allowedLayoutIds: List<String>,
        providerLookup: (String) -> KeyboardLayoutProvider?,
        defaultLayoutId: String = "qwerty"
    ) {
        val providers = allowedLayoutIds.mapNotNull { providerLookup(it) }
        setupPreference(preference, providers, defaultLayoutId)
    }
}
