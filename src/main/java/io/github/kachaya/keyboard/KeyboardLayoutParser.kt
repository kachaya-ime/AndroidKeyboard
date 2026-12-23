package io.github.kachaya.keyboard

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

// assets/templates/*.json または保存された JSON 文字列から画面キーボード定義をパース・シリアライズするユーティリティクラス。
// KeySpec の 2次元配列（行×キー）と JSON との相互変換を提供します。
object KeyboardLayoutParser {

    private val cache = mutableMapOf<String, List<List<KeySpec>>>()
    private val threePaneCache = mutableMapOf<String, ThreePaneLayoutSpec>()

    fun parseFromAsset(context: Context, assetPath: String): List<List<KeySpec>> {
        cache[assetPath]?.let { return it }

        val jsonString = try {
            context.assets.open(assetPath).bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (_: Exception) {
            return emptyList()
        }

        val parsed = parse(context, jsonString)
        if (parsed.isNotEmpty()) {
            cache[assetPath] = parsed
        }
        return parsed
    }

    fun parseThreePaneFromAsset(context: Context, assetPath: String): ThreePaneLayoutSpec? {
        threePaneCache[assetPath]?.let { return it }

        val jsonString = try {
            context.assets.open(assetPath).bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (_: Exception) {
            return null
        }

        val parsed = parseThreePane(context, jsonString)
        if (parsed != null) {
            threePaneCache[assetPath] = parsed
        }
        return parsed
    }

    fun parseThreePane(context: Context?, jsonString: String): ThreePaneLayoutSpec? {
        val root = try {
            JSONObject(jsonString)
        } catch (_: Exception) {
            return null
        }

        val name = root.optString("name", "ThreePaneLayout")
        val alignStr = root.optString("defaultAlignment", "CENTER").uppercase()
        val defaultAlignment = try {
            KeyboardAlignment.valueOf(alignStr)
        } catch (_: Exception) {
            KeyboardAlignment.CENTER
        }

        val leftObj = root.optJSONObject("leftPanel")
        val leftPane = if (leftObj != null) {
            val weight = leftObj.optDouble("weight", 1.5).toFloat()
            val rows = leftObj.optJSONArray("rows")?.let { parseRows(context, it) } ?: emptyList()
            PaneSpec(weight, rows)
        } else PaneSpec()

        val centerObj = root.optJSONObject("centerView")
        val centerPane = if (centerObj != null) {
            val type = centerObj.optString("type", "STROKE_VIEW")
            val weight = centerObj.optDouble("weight", 4.0).toFloat()
            CenterPaneSpec(type, weight)
        } else CenterPaneSpec()

        val rightObj = root.optJSONObject("rightPanel")
        val rightPane = if (rightObj != null) {
            val weight = rightObj.optDouble("weight", 1.5).toFloat()
            val rows = rightObj.optJSONArray("rows")?.let { parseRows(context, it) } ?: emptyList()
            PaneSpec(weight, rows)
        } else PaneSpec()

        return ThreePaneLayoutSpec(
            name = name,
            defaultAlignment = defaultAlignment,
            leftPanel = leftPane,
            centerView = centerPane,
            rightPanel = rightPane
        )
    }

    fun parse(context: Context? = null, jsonString: String): List<List<KeySpec>> {
        val root = try {
            JSONObject(jsonString)
        } catch (_: Exception) {
            return emptyList()
        }

        val rowsArray = root.optJSONArray("rows") ?: return emptyList()
        return parseRows(context, rowsArray)
    }

    fun parseLayerNames(jsonString: String): List<String> {
        val root = try {
            JSONObject(jsonString)
        } catch (_: Exception) {
            return emptyList()
        }
        val layersArray = root.optJSONArray("layers") ?: return emptyList()
        return (0 until layersArray.length()).map { layersArray.optString(it, "") }
    }

    private fun parseRows(context: Context?, rowsArray: JSONArray): List<List<KeySpec>> {
        val result = mutableListOf<List<KeySpec>>()

        for (i in 0 until rowsArray.length()) {
            val rowArray = rowsArray.optJSONArray(i) ?: continue
            val rowSpecs = mutableListOf<KeySpec>()

            for (j in 0 until rowArray.length()) {
                val keyObj = rowArray.optJSONObject(j) ?: continue

                val normalText = keyObj.optString("normal", keyObj.optString("l0", ""))
                val normalTypeName = keyObj.optString("normalType", keyObj.optString("l0Type", keyObj.optString("action", "CHARACTER")))
                val normalType = parseKeyType(normalTypeName)

                val shiftText = keyObj.optString(
                    "shift",
                    keyObj.optString("l1", if (normalText.length == 1 && normalText[0].isLowerCase()) normalText.uppercase() else normalText)
                )
                val shiftTypeName = keyObj.optString("shiftType", keyObj.optString("l1Type", normalTypeName))
                val shiftType = parseKeyType(shiftTypeName)

                val symbolText = keyObj.optString("symbol", keyObj.optString("l2", normalText))
                val symbolTypeName = keyObj.optString("symbolType", keyObj.optString("l2Type", normalTypeName))
                val symbolType = parseKeyType(symbolTypeName)

                val ctrlText = keyObj.optString("ctrl", keyObj.optString("l3", normalText))
                val ctrlTypeName = keyObj.optString("ctrlType", keyObj.optString("l3Type", normalTypeName))
                val ctrlType = parseKeyType(ctrlTypeName)

                val weight = keyObj.optDouble("weight", 1.0).toFloat()
                val repeatable = keyObj.optBoolean("repeatable", false)
                val textSize = keyObj.optDouble("textSize", 22.0).toFloat()

                val iconName = keyObj.optString("icon", "")
                val drawableResId = if (iconName.isNotEmpty()) {
                    val direct = KeyIconResolver.getDrawableResByName(iconName)
                    if (direct != 0) direct
                    else if (context != null) {
                        val id = context.resources.getIdentifier(iconName, "drawable", "io.github.kachaya.keyboard")
                        if (id != 0) id else context.resources.getIdentifier(iconName, "drawable", context.packageName)
                    } else 0
                } else 0

                val modesTextMap = mutableMapOf<Int, String>()
                val modesTypeMap = mutableMapOf<Int, KeyType>()
                val modesIconMap = mutableMapOf<Int, Int>()
                val modesIconNameMap = mutableMapOf<Int, String>()

                for (m in 0..15) {
                    val hasText = keyObj.has("l$m") || keyObj.has("s$m")
                    val hasType = keyObj.has("l${m}Type") || keyObj.has("s${m}Type")
                    val hasIcon = keyObj.has("l${m}Icon") || keyObj.has("s${m}Icon")

                    if (hasText || hasType || hasIcon) {
                        val text = if (keyObj.has("l$m")) keyObj.optString("l$m", "") else keyObj.optString("s$m", "")
                        modesTextMap[m] = text
                    }
                    if (hasType) {
                        val typeStr = if (keyObj.has("l${m}Type")) keyObj.optString("l${m}Type") else keyObj.optString("s${m}Type")
                        modesTypeMap[m] = parseKeyType(typeStr)
                    }
                    if (hasIcon) {
                        val modeIconName = if (keyObj.has("l${m}Icon")) keyObj.optString("l${m}Icon", "") else keyObj.optString("s${m}Icon", "")
                        if (modeIconName.isNotEmpty()) {
                            modesIconNameMap[m] = modeIconName
                            val direct = KeyIconResolver.getDrawableResByName(modeIconName)
                            val resId = if (direct != 0) direct
                            else if (context != null) {
                                val id = context.resources.getIdentifier(modeIconName, "drawable", "io.github.kachaya.keyboard")
                                if (id != 0) id else context.resources.getIdentifier(modeIconName, "drawable", context.packageName)
                            } else 0
                            modesIconMap[m] = resId
                        }
                    }
                }

                val keySpec = KeySpec(
                    normalText = normalText,
                    shiftText = shiftText,
                    symbolText = symbolText,
                    ctrlText = ctrlText,
                    normalType = normalType,
                    shiftType = shiftType,
                    symbolType = symbolType,
                    ctrlType = ctrlType,
                    weight = weight,
                    textSize = textSize,
                    repeatable = repeatable,
                    drawableResId = drawableResId,
                    modesText = modesTextMap,
                    modesType = modesTypeMap,
                    modesIcon = modesIconMap,
                    modesIconName = modesIconNameMap
                )
                rowSpecs.add(keySpec)
            }
            result.add(rowSpecs)
        }
        return result
    }

    /**
     * 2次元の KeySpec リストを JSON 文字列にシリアライズします（カスタマイズ保存用）。
     */
    fun toJson(name: String, layout: List<List<KeySpec>>, layers: List<String> = emptyList()): String {
        val root = JSONObject()
        root.put("name", name)
        if (layers.isNotEmpty()) {
            val layersArray = JSONArray()
            for (l in layers) {
                layersArray.put(l)
            }
            root.put("layers", layersArray)
        }
        val rowsArray = JSONArray()

        for (row in layout) {
            val rowArray = JSONArray()
            for (spec in row) {
                val obj = JSONObject()
                if (spec.modesText.isNotEmpty() || spec.modesType.isNotEmpty() || spec.modesIconName.isNotEmpty()) {
                    val allKeys = spec.modesText.keys + spec.modesType.keys + spec.modesIconName.keys
                    for (m in allKeys.sorted()) {
                        val text = spec.modesText[m]
                        val type = spec.modesType[m]
                        val iconName = spec.modesIconName[m]

                        if (!text.isNullOrEmpty()) {
                            obj.put("l$m", text)
                        }
                        if (type != null) {
                            val typeName = type.toLayerIndex?.let { "L$it" } ?: type.name
                            obj.put("l${m}Type", typeName)
                        }
                        if (!iconName.isNullOrEmpty()) {
                            obj.put("l${m}Icon", iconName)
                        }
                    }
                } else {
                    if (spec.normalText.isNotEmpty()) obj.put("normal", spec.normalText)
                    if (spec.shiftText.isNotEmpty() && spec.shiftText != spec.normalText) obj.put("shift", spec.shiftText)
                    if (spec.symbolText.isNotEmpty() && spec.symbolText != spec.normalText) obj.put("symbol", spec.symbolText)
                    if (spec.ctrlText.isNotEmpty() && spec.ctrlText != spec.normalText) obj.put("ctrl", spec.ctrlText)

                    if (spec.normalType != KeyType.CHARACTER) {
                        val typeName = spec.normalType.toLayerIndex?.let { "L$it" } ?: spec.normalType.name
                        obj.put("normalType", typeName)
                    }
                    if (spec.shiftType != spec.normalType) {
                        val typeName = spec.shiftType.toLayerIndex?.let { "L$it" } ?: spec.shiftType.name
                        obj.put("shiftType", typeName)
                    }
                    if (spec.symbolType != spec.normalType) {
                        val typeName = spec.symbolType.toLayerIndex?.let { "L$it" } ?: spec.symbolType.name
                        obj.put("symbolType", typeName)
                    }
                    if (spec.ctrlType != spec.normalType) {
                        val typeName = spec.ctrlType.toLayerIndex?.let { "L$it" } ?: spec.ctrlType.name
                        obj.put("ctrlType", typeName)
                    }
                }

                if (spec.weight != 1.0f) obj.put("weight", spec.weight.toDouble())
                if (spec.repeatable) obj.put("repeatable", true)
                if (spec.textSize != 22.0f) obj.put("textSize", spec.textSize.toDouble())

                rowArray.put(obj)
            }
            rowsArray.put(rowArray)
        }
        root.put("rows", rowsArray)
        return root.toString(2)
    }

    private fun parseKeyType(typeName: String): KeyType {
        val upper = typeName.uppercase()
        val mapped = when (upper) {
            "L0", "TO_L0", "S0", "TO_S0" -> KeyType.TO_L0
            "L1", "TO_L1", "S1", "TO_S1" -> KeyType.TO_L1
            "L2", "TO_L2", "S2", "TO_S2" -> KeyType.TO_L2
            "L3", "TO_L3", "S3", "TO_S3" -> KeyType.TO_L3
            "L4", "TO_L4", "S4", "TO_S4" -> KeyType.TO_L4
            "L5", "TO_L5", "S5", "TO_S5" -> KeyType.TO_L5
            "L6", "TO_L6", "S6", "TO_S6" -> KeyType.TO_L6
            "L7", "TO_L7", "S7", "TO_S7" -> KeyType.TO_L7
            "L8", "TO_L8", "S8", "TO_S8" -> KeyType.TO_L8
            "L9", "TO_L9", "S9", "TO_S9" -> KeyType.TO_L9
            "L10", "TO_L10", "S10", "TO_S10" -> KeyType.TO_L10
            "L11", "TO_L11", "S11", "TO_S11" -> KeyType.TO_L11
            "L12", "TO_L12", "S12", "TO_S12" -> KeyType.TO_L12
            "L13", "TO_L13", "S13", "TO_S13" -> KeyType.TO_L13
            "L14", "TO_L14", "S14", "TO_S14" -> KeyType.TO_L14
            "L15", "TO_L15", "S15", "TO_S15" -> KeyType.TO_L15
            "SHIFT" -> KeyType.SHIFT
            "SYMBOL" -> KeyType.SYMBOL
            "NORMAL" -> KeyType.NORMAL
            "CTRL" -> KeyType.CTRL
            else -> null
        }
        if (mapped != null) return mapped
        return try {
            KeyType.valueOf(upper)
        } catch (_: Exception) {
            KeyType.CHARACTER
        }
    }
}
