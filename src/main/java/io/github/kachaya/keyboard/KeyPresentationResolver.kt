package io.github.kachaya.keyboard

import android.content.Context
import android.view.inputmethod.EditorInfo

/**
 * キー（キートップ）の表示に必要な解決済み情報を表すデータクラス。
 *
 * IME の [CanvasKey] 描画と、カスタマイズ画面（[KeyViewFactory]）の
 * 両方で共通して使用され、キートップ表示の不整合を防ぎます。
 */
data class KeyPresentationModel(
    val label: String,
    val iconResId: Int,
    val backgroundType: KeyBackgroundType,
    val isFunctional: Boolean,
    val isGap: Boolean,
    val weight: Float,
    val code: Int = KeyConfig.CODE_NONE,
    val rawText: String = label
)

/**
 * [KeySpec] や [KeyConfig] から、キートップのラベル・アイコン・背景種別などを
 * 一元的に解決するオブジェクト。
 */
object KeyPresentationResolver {

    /**
     * [KeySpec] とレイヤー（モード）インデックスからキートップ表示情報を解決します。
     */
    fun resolve(
        spec: KeySpec,
        layerIndex: Int = 0,
        editorInfo: EditorInfo? = null,
        context: Context? = null,
        isShiftLocked: Boolean = false,
        isEnglishMode: Boolean = false,
        isNumericMode: Boolean = false
    ): KeyPresentationModel {
        val rawText = spec.getText(layerIndex)
        val type = spec.getType(layerIndex)
        val isGap = type == KeyType.GAP || spec.normalType == KeyType.GAP || rawText == "GAP"
        if (isGap) {
            return KeyPresentationModel(
                label = "",
                iconResId = 0,
                backgroundType = KeyBackgroundType.NORMAL,
                isFunctional = false,
                isGap = true,
                weight = spec.weight,
                code = KeyConfig.CODE_GAP,
                rawText = "GAP"
            )
        }

        val code = KeyConfigActionMapper.mapKeyTypeToCode(type)
        val iconName = spec.getIconName(layerIndex)
        val defaultIconRes = spec.getIcon(layerIndex).let { res ->
            if (res != 0) res
            else if (iconName.isNotEmpty()) {
                val direct = KeyIconResolver.getDrawableResByName(iconName)
                if (direct != 0) direct
                else if (context != null) {
                    val id = context.resources.getIdentifier(iconName, "drawable", "io.github.kachaya.keyboard")
                    if (id != 0) id else context.resources.getIdentifier(iconName, "drawable", context.packageName)
                } else 0
            } else 0
        }

        val autoIconRes = when {
            type == KeyType.ENTER || code == KeyConfig.CODE_ENTER ->
                KeyIconResolver.getEnterKeyDrawableResId(editorInfo)
            type == KeyType.SHIFT || code == KeyConfig.CODE_SHIFT ->
                KeyIconResolver.getShiftKeyDrawableResId(isShiftLocked)
            type == KeyType.LANG || code == KeyConfig.CODE_LANG ->
                KeyIconResolver.getLangKeyDrawableResId(isEnglishMode)
            type == KeyType.NIKO_LANG ->
                KeyIconResolver.getNikoLangKeyDrawableResId(isNumericMode)
            else ->
                KeyIconResolver.getDrawableResId(type, editorInfo, 0).let { res ->
                    if (res != 0) res else KeyIconResolver.getDrawableResId(code, editorInfo, 0)
                }
        }
        val iconRes = if (defaultIconRes != 0) {
            if (type == KeyType.ENTER || code == KeyConfig.CODE_ENTER) {
                KeyIconResolver.getEnterKeyDrawableResId(editorInfo)
            } else if (type == KeyType.SHIFT || code == KeyConfig.CODE_SHIFT) {
                KeyIconResolver.getShiftKeyDrawableResId(isShiftLocked)
            } else if (type == KeyType.LANG || code == KeyConfig.CODE_LANG) {
                KeyIconResolver.getLangKeyDrawableResId(isEnglishMode)
            } else if (type == KeyType.NIKO_LANG) {
                KeyIconResolver.getNikoLangKeyDrawableResId(isNumericMode)
            } else {
                defaultIconRes
            }
        } else if (type == KeyType.SHIFT || code == KeyConfig.CODE_SHIFT ||
            type == KeyType.LANG || code == KeyConfig.CODE_LANG ||
            type == KeyType.NIKO_LANG
        ) {
            autoIconRes
        } else if (rawText.isNotEmpty()) {
            0
        } else {
            autoIconRes
        }
        val isFunctional = code != KeyConfig.CODE_NONE || iconRes != 0
        val backgroundType = if (isFunctional) KeyBackgroundType.ACTION else KeyBackgroundType.NORMAL
        val displayLabel = if (iconRes != 0) "" else rawText

        return KeyPresentationModel(
            label = displayLabel,
            iconResId = iconRes,
            backgroundType = backgroundType,
            isFunctional = isFunctional,
            isGap = false,
            weight = spec.weight,
            code = code,
            rawText = rawText
        )
    }

    /**
     * [KeyConfig] からキートップ表示情報を解決します（パレットキー等）。
     */
    fun resolve(
        config: KeyConfig,
        editorInfo: EditorInfo? = null,
        defaultIconResId: Int = 0,
        isShiftLocked: Boolean = false,
        isEnglishMode: Boolean = false
    ): KeyPresentationModel {
        val isGap = config.code == KeyConfig.CODE_GAP || config.label == "GAP"
        if (isGap) {
            return KeyPresentationModel(
                label = "",
                iconResId = 0,
                backgroundType = KeyBackgroundType.NORMAL,
                isFunctional = false,
                isGap = true,
                weight = config.weight,
                code = KeyConfig.CODE_GAP,
                rawText = "GAP"
            )
        }

        val iconRes = when (config.code) {
            KeyConfig.CODE_ENTER -> KeyIconResolver.getEnterKeyDrawableResId(editorInfo)
            KeyConfig.CODE_SHIFT -> KeyIconResolver.getShiftKeyDrawableResId(isShiftLocked)
            KeyConfig.CODE_LANG -> KeyIconResolver.getLangKeyDrawableResId(isEnglishMode)
            else -> KeyIconResolver.getDrawableResId(config.code, editorInfo, defaultIconResId)
        }
        val isFunctional = config.code != KeyConfig.CODE_NONE || iconRes != 0
        val backgroundType = if (isFunctional) KeyBackgroundType.ACTION else KeyBackgroundType.NORMAL
        val displayLabel = if (iconRes != 0) "" else config.label

        return KeyPresentationModel(
            label = displayLabel,
            iconResId = iconRes,
            backgroundType = backgroundType,
            isFunctional = isFunctional,
            isGap = false,
            weight = config.weight,
            code = config.code,
            rawText = config.label
        )
    }
}
