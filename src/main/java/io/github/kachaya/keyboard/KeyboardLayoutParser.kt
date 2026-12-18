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

    private fun parseRows(context: Context?, rowsArray: JSONArray): List<List<KeySpec>> {
        val result = mutableListOf<List<KeySpec>>()

        for (i in 0 until rowsArray.length()) {
            val rowArray = rowsArray.optJSONArray(i) ?: continue
            val rowSpecs = mutableListOf<KeySpec>()

            for (j in 0 until rowArray.length()) {
                val keyObj = rowArray.optJSONObject(j) ?: continue

                val normalText = keyObj.optString("normal", "")
                val shiftText = keyObj.optString(
                    "shift",
                    if (normalText.length == 1 && normalText[0].isLowerCase()) normalText.uppercase() else normalText
                )
                val symbolText = keyObj.optString("symbol", normalText)
                val ctrlText = keyObj.optString("ctrl", normalText)

                val normalTypeName = keyObj.optString("normalType", keyObj.optString("action", "CHARACTER"))
                val normalType = parseKeyType(normalTypeName)

                val shiftTypeName = keyObj.optString("shiftType", normalTypeName)
                val shiftType = parseKeyType(shiftTypeName)

                val symbolTypeName = keyObj.optString("symbolType", normalTypeName)
                val symbolType = parseKeyType(symbolTypeName)

                val ctrlTypeName = keyObj.optString("ctrlType", normalTypeName)
                val ctrlType = parseKeyType(ctrlTypeName)

                val weight = keyObj.optDouble("weight", 1.0).toFloat()
                val repeatable = keyObj.optBoolean("repeatable", false)
                val textSize = keyObj.optDouble("textSize", 22.0).toFloat()

                val iconName = keyObj.optString("icon", "")
                val drawableResId = if (iconName.isNotEmpty() && context != null) {
                    context.resources.getIdentifier(iconName, "drawable", context.packageName)
                } else {
                    0
                }

                val modesTextMap = mutableMapOf<Int, String>()
                val modesTypeMap = mutableMapOf<Int, KeyType>()

                for (m in 0..15) {
                    val hasText = keyObj.has("s$m")
                    val hasType = keyObj.has("s${m}Type")
                    if (hasText || hasType) {
                        modesTextMap[m] = keyObj.optString("s$m", "")
                    }
                    if (hasType) {
                        modesTypeMap[m] = parseKeyType(keyObj.optString("s${m}Type"))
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
                    modesType = modesTypeMap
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
    fun toJson(name: String, layout: List<List<KeySpec>>): String {
        val root = JSONObject()
        root.put("name", name)
        val rowsArray = JSONArray()

        for (row in layout) {
            val rowArray = JSONArray()
            for (spec in row) {
                val obj = JSONObject()
                if (spec.modesText.isNotEmpty() || spec.modesType.isNotEmpty()) {
                    val allKeys = spec.modesText.keys + spec.modesType.keys
                    for (m in allKeys.sorted()) {
                        val text = spec.modesText[m]
                        val type = spec.modesType[m]

                        if (!text.isNullOrEmpty()) {
                            obj.put("s$m", text)
                        }
                        if (type != null) {
                            obj.put("s${m}Type", type.name)
                        }
                    }
                } else {
                    if (spec.normalText.isNotEmpty()) obj.put("normal", spec.normalText)
                    if (spec.shiftText.isNotEmpty() && spec.shiftText != spec.normalText) obj.put("shift", spec.shiftText)
                    if (spec.symbolText.isNotEmpty() && spec.symbolText != spec.normalText) obj.put("symbol", spec.symbolText)
                    if (spec.ctrlText.isNotEmpty() && spec.ctrlText != spec.normalText) obj.put("ctrl", spec.ctrlText)

                    if (spec.normalType != KeyType.CHARACTER) obj.put("normalType", spec.normalType.name)
                    if (spec.shiftType != spec.normalType) obj.put("shiftType", spec.shiftType.name)
                    if (spec.symbolType != spec.normalType) obj.put("symbolType", spec.symbolType.name)
                    if (spec.ctrlType != spec.normalType) obj.put("ctrlType", spec.ctrlType.name)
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
            "S0" -> KeyType.TO_S0
            "S1" -> KeyType.TO_S1
            "S2" -> KeyType.TO_S2
            "S3" -> KeyType.TO_S3
            "S4" -> KeyType.TO_S4
            "S5" -> KeyType.TO_S5
            "S6" -> KeyType.TO_S6
            "S7" -> KeyType.TO_S7
            "S8" -> KeyType.TO_S8
            "S9" -> KeyType.TO_S9
            "S10" -> KeyType.TO_S10
            "S11" -> KeyType.TO_S11
            "S12" -> KeyType.TO_S12
            "S13" -> KeyType.TO_S13
            "S14" -> KeyType.TO_S14
            "S15" -> KeyType.TO_S15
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
