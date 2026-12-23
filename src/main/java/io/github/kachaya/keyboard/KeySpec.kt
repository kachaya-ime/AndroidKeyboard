package io.github.kachaya.keyboard

enum class QwertyMode {
    NORMAL,
    SHIFT,
    SYMBOL,
    CTRL
}

/**
 * 1つのキーの仕様を表すデータクラス (テーブル駆動レイアウト用)
 */
data class KeySpec(
    val normalText: String = "",
    val shiftText: String = normalText.uppercase(),
    val symbolText: String = normalText,
    val ctrlText: String = normalText,
    val subText: String = "",
    val subText2: String = "",
    val normalType: KeyType = KeyType.CHARACTER,
    val shiftType: KeyType = normalType,
    val symbolType: KeyType = normalType,
    val ctrlType: KeyType = normalType,
    val weight: Float = 1f,
    val textSize: Float = 22f,
    val repeatable: Boolean = false,
    val drawableResId: Int = 0,
    val modesText: Map<Int, String> = emptyMap(),
    val modesType: Map<Int, KeyType> = emptyMap(),
    val modesIcon: Map<Int, Int> = emptyMap(),
    val modesIconName: Map<Int, String> = emptyMap()
) {
    constructor(
        text: String,
        type: KeyType,
        drawableResId: Int,
        weight: Float = 1f,
        textSize: Float = 22f,
        repeatable: Boolean = false
    ) : this(
        normalText = text,
        shiftText = text,
        symbolText = text,
        ctrlText = text,
        normalType = type,
        shiftType = type,
        symbolType = type,
        ctrlType = type,
        weight = weight,
        textSize = textSize,
        repeatable = repeatable,
        drawableResId = drawableResId
    )

    constructor(
        text: String,
        subText: String = "",
        subText2: String = "",
        shiftText: String = text.uppercase(),
        weight: Float = 1f,
        textSize: Float = 22f
    ) : this(
        normalText = text,
        shiftText = shiftText,
        symbolText = text,
        ctrlText = text,
        subText = subText,
        subText2 = subText2,
        normalType = KeyType.CHARACTER,
        shiftType = KeyType.CHARACTER,
        symbolType = KeyType.CHARACTER,
        ctrlType = KeyType.CHARACTER,
        weight = weight,
        textSize = textSize
    )

    constructor(
        text: String,
        type: KeyType,
        subText: String = "",
        subText2: String = "",
        weight: Float = 1f,
        textSize: Float = 22f,
        repeatable: Boolean = false
    ) : this(
        normalText = text,
        shiftText = text,
        symbolText = text,
        ctrlText = text,
        subText = subText,
        subText2 = subText2,
        normalType = type,
        shiftType = type,
        symbolType = type,
        ctrlType = type,
        weight = weight,
        textSize = textSize,
        repeatable = repeatable
    )

    companion object {
        fun gap(weight: Float = 1f): KeySpec = KeySpec(
            normalType = KeyType.GAP,
            shiftType = KeyType.GAP,
            symbolType = KeyType.GAP,
            ctrlType = KeyType.GAP,
            weight = weight
        )
    }

    fun getType(mode: QwertyMode): KeyType = getType(mode.ordinal)

    fun getType(modeIndex: Int): KeyType {
        modesType[modeIndex]?.let { return it }
        return when (modeIndex) {
            0 -> normalType
            1 -> shiftType
            2 -> symbolType
            3 -> ctrlType
            else -> normalType
        }
    }



    fun getIcon(mode: QwertyMode): Int = getIcon(mode.ordinal)

    fun getIcon(modeIndex: Int): Int {
        modesIcon[modeIndex]?.let { if (it != 0) return it }
        return drawableResId
    }

    fun getIconName(mode: QwertyMode): String = getIconName(mode.ordinal)

    fun getIconName(modeIndex: Int): String {
        modesIconName[modeIndex]?.let { if (it.isNotEmpty()) return it }
        return ""
    }

    fun getText(mode: QwertyMode): String = getText(mode.ordinal)

    fun getText(modeIndex: Int): String {
        modesText[modeIndex]?.let { return it }
        return when (modeIndex) {
            0 -> normalText
            1 -> {
                if (shiftType != KeyType.CHARACTER || normalType != KeyType.CHARACTER) {
                    if (shiftText == normalText.uppercase()) normalText else shiftText
                } else {
                    shiftText
                }
            }
            2 -> symbolText
            3 -> ctrlText
            else -> normalText
        }
    }

    /**
     * 指定されたモードに応じたテキストとタイプを更新した新しい KeySpec を生成します。
     */
    fun withModeValue(mode: QwertyMode, text: String, type: KeyType = KeyType.CHARACTER): KeySpec =
        withLayerValue(mode.ordinal, text, type)

    /**
     * 指定されたレイヤー（S0, S1, ...）に応じたテキストとタイプを更新した新しい KeySpec を生成します。
     */
    fun withLayerValue(layerIndex: Int, text: String, type: KeyType = KeyType.CHARACTER): KeySpec {
        val newModesText = modesText.toMutableMap()
        val newModesType = modesType.toMutableMap()
        newModesText[layerIndex] = text
        newModesType[layerIndex] = type

        val updated = when (layerIndex) {
            0 -> copy(normalText = text, normalType = type)
            1 -> copy(shiftText = text, shiftType = type)
            2 -> copy(symbolText = text, symbolType = type)
            3 -> copy(ctrlText = text, ctrlType = type)
            else -> this
        }

        return updated.copy(
            modesText = newModesText,
            modesType = newModesType
        )
    }
}
