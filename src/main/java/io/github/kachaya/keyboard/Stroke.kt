package io.github.kachaya.keyboard

import android.content.Context
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import androidx.core.graphics.PathParser
import org.json.JSONArray
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 手書きのジェスチャ（Path）を解析し、登録された辞書から最適な文字コードを特定する認識エンジンクラスです。
 *
 * D:\JapaneseIME 側の `GraffitiStrokeRecognizer` に搭載されている機械学習型・重み付き k-NN 分類器
 * （Feature-based Weighted k-NN: 68次元特徴量ベクトル + 等距離リサンプリング + アスペクト比補正スケール）
 * のアルゴリズムを採用し、手書き軌跡の幾何学的特性を高精度に識別します。
 *
 * @param dictionary このエンジンが認識対象とする辞書エントリのリスト
 */
class Stroke(private val dictionary: List<StrokeDictionaryEntry>) {

    data class Point(val x: Float, val y: Float)

    /**
     * ストローク辞書に含まれる一つのエントリ（文字コードと特徴量）を表すクラスです。
     */
    data class StrokeDictionaryEntry(
        /** 文字コード（UnicodeまたはKey定数） */
        val code: Int,
        /** その文字に対応する機械学習用 68次元特徴量ベクトル */
        val featureVector: FloatArray,
        /** デバッグ・描画用の中心化点列（任意） */
        val points: List<Point> = emptyList()
    ) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (javaClass != other?.javaClass) return false
            other as StrokeDictionaryEntry
            if (code != other.code) return false
            if (!featureVector.contentEquals(other.featureVector)) return false
            return true
        }

        override fun hashCode(): Int {
            var result = code
            result = 31 * result + featureVector.contentHashCode()
            return result
        }
    }

    /**
     * 入力された Path を解析し、最適な文字コードを特定します (Weighted k-NN 分類器)。
     *
     * @param path 入力された手書きの軌跡
     * @return 最も一致する文字コード（UnicodeまたはKey定数）。一致するものがない場合や軌跡が短すぎる場合は 0
     */
    fun recognize(path: Path): Int {
        if (dictionary.isEmpty()) return 0
        val rawPoints = PathSampler.sample(path)
        if (rawPoints.size < 2) return 0

        val inputVector = extractFeatureVector(rawPoints) ?: return 0

        data class ScoredMatch(
            val entry: StrokeDictionaryEntry,
            val dist: Float
        )

        val scoredMatches = dictionary.map { entry ->
            val dist = featureDistance(inputVector, entry.featureVector)
            ScoredMatch(entry, dist)
        }.sortedBy { it.dist }

        // k-NN (k=5)
        val top5 = scoredMatches.take(5)

        // 重み付き投票 (Weighted k-NN)
        val classScores = mutableMapOf<Int, Float>()
        for ((idx, match) in top5.withIndex()) {
            if (match.entry.code == 0) continue
            val weight = 1.0f / (match.dist + 0.001f)
            val score = weight * (6 - idx) // 上位順位ボーナス
            classScores[match.entry.code] = (classScores[match.entry.code] ?: 0f) + score
        }

        val bestResultEntry = classScores.maxByOrNull { it.value }
        return bestResultEntry?.key ?: 0
    }

    companion object {
        private const val SQUARE_SIZE = 100f
        private const val DEFAULT_SAMPLING_COUNT = 32

        /** アルファベット辞書のリスト */
        val ALPHABET_DIC: MutableList<StrokeDictionaryEntry> = mutableListOf()

        /** 数字辞書のリスト */
        val NUMERIC_DIC: MutableList<StrokeDictionaryEntry> = mutableListOf()

        /** 記号辞書のリスト */
        val PUNCTUATION_DIC: MutableList<StrokeDictionaryEntry> = mutableListOf()

        /** アセットからロード済みかどうか */
        private var isLoadedFromAsset = false

        init {
            initDefaultDictionaries()
        }

        fun parseStrokeCode(codeStr: String?): Int {
            if (codeStr.isNullOrEmpty()) return 0
            return when (codeStr.lowercase(Locale.ROOT)) {
                "space" -> KeyConfig.CODE_SPACE
                "backspace" -> KeyConfig.CODE_BACKSPACE
                "shift" -> KeyConfig.CODE_SHIFT
                "return", "enter" -> KeyConfig.CODE_ENTER
                "ctrl" -> KeyConfig.CODE_CTRL
                "menu", "sym" -> KeyConfig.CODE_SYM
                "cancel" -> KeyConfig.CODE_CANCEL
                "dpad_right", "right" -> KeyConfig.CODE_RIGHT
                "dpad_down", "down" -> KeyConfig.CODE_DOWN
                "dpad_left", "left" -> KeyConfig.CODE_LEFT
                "dpad_up", "up" -> KeyConfig.CODE_UP
                "shortcut" -> KeyConfig.CODE_SHORTCUT
                "tab" -> KeyConfig.CODE_TAB
                "8_2_8" -> KeyConfig.CODE_8_2_8
                "10_4_10" -> KeyConfig.CODE_10_4_10
                else -> {
                    if (codeStr.length == 1) {
                        codeStr[0].code
                    } else {
                        0
                    }
                }
            }
        }

        /**
         * Path から固定数 (DEFAULT_SAMPLING_COUNT) の点列を均等サンプリングします。
         */
        private object PathSampler {
            fun sample(path: Path): List<Point> {
                val pts = ArrayList<Point>()
                val pm = PathMeasure(path, false)
                val length = pm.length
                if (length <= 0f) {
                    val bounds = RectF()
                    path.computeBounds(bounds, true)
                    if (!bounds.isEmpty) {
                        pts.add(Point(bounds.centerX(), bounds.centerY()))
                    }
                    return pts
                }
                val interval = length / (DEFAULT_SAMPLING_COUNT - 1)
                val pos = FloatArray(2)
                for (i in 0 until DEFAULT_SAMPLING_COUNT) {
                    val dist = minOf(i * interval, length)
                    pm.getPosTan(dist, pos, null)
                    pts.add(Point(pos[0], pos[1]))
                }
                return pts
            }
        }

        private fun samplePoints(points: List<Point>, count: Int = DEFAULT_SAMPLING_COUNT): List<Point> {
            if (points.isEmpty()) return emptyList()
            if (points.size == 1 || count <= 1) return List(count) { points[0] }

            val dists = FloatArray(points.size)
            dists[0] = 0f
            for (i in 0 until points.size - 1) {
                val d = hypot(points[i + 1].x - points[i].x, points[i + 1].y - points[i].y)
                dists[i + 1] = dists[i] + d
            }
            val totalLen = dists.last()
            if (totalLen <= 0f) return List(count) { points[0] }

            val interval = totalLen / (count - 1)
            val result = ArrayList<Point>(count)
            result.add(points.first())

            var segIdx = 0
            for (i in 1 until count - 1) {
                val targetDist = i * interval
                while (segIdx < points.size - 2 && dists[segIdx + 1] < targetDist) {
                    segIdx++
                }
                val segStartDist = dists[segIdx]
                val segEndDist = dists[segIdx + 1]
                val segLen = segEndDist - segStartDist
                val t = if (segLen > 0f) (targetDist - segStartDist) / segLen else 0f
                val p1 = points[segIdx]
                val p2 = points[segIdx + 1]
                val x = p1.x + t * (p2.x - p1.x)
                val y = p1.y + t * (p2.y - p1.y)
                result.add(Point(x, y))
            }
            result.add(points.last())
            return result
        }

        private fun computeBoundingBox(points: List<Point>): FloatArray {
            var minX = Float.MAX_VALUE
            var minY = Float.MAX_VALUE
            var maxX = -Float.MAX_VALUE
            var maxY = -Float.MAX_VALUE
            for (p in points) {
                minX = min(minX, p.x)
                minY = min(minY, p.y)
                maxX = max(maxX, p.x)
                maxY = max(maxY, p.y)
            }
            return floatArrayOf(minX, minY, maxX, maxY)
        }

        private fun scaleToSquare(points: List<Point>, size: Float = SQUARE_SIZE): List<Point> {
            if (points.isEmpty()) return emptyList()

            val (minX, minY, maxX, maxY) = computeBoundingBox(points)
            val w = maxX - minX
            val h = maxY - minY

            if (w <= h * 0.25f) {
                val scaleY = if (h > 0f) size / h else 1f
                return points.map { p ->
                    Point(
                        x = size / 2f,
                        y = (p.y - minY) * scaleY
                    )
                }
            } else if (h <= w * 0.25f) {
                val scaleX = if (w > 0f) size / w else 1f
                return points.map { p ->
                    Point(
                        x = (p.x - minX) * scaleX,
                        y = size / 2f
                    )
                }
            }

            val scaleX = if (w > 0f) size / w else 1f
            val scaleY = if (h > 0f) size / h else 1f

            return points.map { p ->
                Point(
                    x = (p.x - minX) * scaleX,
                    y = (p.y - minY) * scaleY
                )
            }
        }

        private fun translateToOrigin(points: List<Point>): List<Point> {
            val cx = points.map { it.x }.average().toFloat()
            val cy = points.map { it.y }.average().toFloat()
            return points.map { Point(it.x - cx, it.y - cy) }
        }

        /**
         * 68次元の機械学習用高次元特徴量ベクトルを抽出します。
         * 正規化した中心座標 (64次元) + 幾何学メトリクス (pathLength, startEndDistance, totalDx, totalDy)
         */
        private fun extractFeatureVector(rawPoints: List<Point>): FloatArray? {
            if (rawPoints.isEmpty()) return null
            val sampled = samplePoints(rawPoints, DEFAULT_SAMPLING_COUNT)
            if (sampled.isEmpty()) return null
            val scaled = scaleToSquare(sampled, SQUARE_SIZE)
            val centered = translateToOrigin(scaled)

            var totalDx = 0f
            var totalDy = 0f
            var pathLength = 0f
            for (i in 0 until scaled.size - 1) {
                val dx = scaled[i + 1].x - scaled[i].x
                val dy = scaled[i + 1].y - scaled[i].y
                totalDx += abs(dx)
                totalDy += abs(dy)
                pathLength += hypot(dx, dy)
            }
            val startEndDistance = if (scaled.size >= 2) {
                hypot(scaled.last().x - scaled.first().x, scaled.last().y - scaled.first().y)
            } else 0f

            val vec = FloatArray(centered.size * 2 + 4)
            for (i in centered.indices) {
                vec[i * 2] = centered[i].x / SQUARE_SIZE
                vec[i * 2 + 1] = centered[i].y / SQUARE_SIZE
            }
            val offset = centered.size * 2
            vec[offset] = pathLength / SQUARE_SIZE
            vec[offset + 1] = startEndDistance / SQUARE_SIZE
            vec[offset + 2] = totalDx / SQUARE_SIZE
            vec[offset + 3] = totalDy / SQUARE_SIZE
            return vec
        }

        private fun featureDistance(v1: FloatArray, v2: FloatArray): Float {
            if (v1.size != v2.size) return Float.MAX_VALUE
            var sum = 0f
            for (i in v1.indices) {
                val diff = v1[i] - v2[i]
                sum += diff * diff
            }
            return sqrt(sum)
        }

        private fun rotatePoints(points: List<Point>, angleDeg: Int): List<Point> {
            if (points.isEmpty()) return emptyList()
            val start = points.first()
            val rad = Math.toRadians(angleDeg.toDouble())
            val cos = cos(rad).toFloat()
            val sin = sin(rad).toFloat()

            return points.map { p ->
                val dx = p.x - start.x
                val dy = p.y - start.y
                val rx = dx * cos - dy * sin
                val ry = dx * sin + dy * cos
                Point(rx + start.x, ry + start.y)
            }
        }

        /**
         * assets 内の JSON 設定ファイル（`templates/stroke_template.json` など）から
         * ストローク辞書データを読み込み・パースして高精度特徴量辞書を構築します。
         */
        fun loadDictionariesFromAsset(context: Context, assetPath: String = "templates/stroke_template.json") {
            val jsonString = try {
                context.assets.open(assetPath).bufferedReader(Charsets.UTF_8).use { it.readText() }
            } catch (_: Exception) {
                null
            } ?: return

            try {
                val jsonArray = JSONArray(jsonString)
                val newAlphabet = mutableListOf<StrokeDictionaryEntry>()
                val newNumeric = mutableListOf<StrokeDictionaryEntry>()
                val newPunctuation = mutableListOf<StrokeDictionaryEntry>()

                for (i in 0 until jsonArray.length()) {
                    val item = jsonArray.optJSONObject(i) ?: continue
                    val pathSvg = item.optString("path", item.optString("svgPath", ""))
                    if (pathSvg.isEmpty()) continue

                    val basePath = try {
                        PathParser.createPathFromPathData(pathSvg)
                    } catch (_: Exception) {
                        continue
                    }
                    val basePoints = PathSampler.sample(basePath)
                    if (basePoints.size < 2) continue

                    data class RotationSpec(
                        val angle: Int,
                        val aCode: Int,
                        val nCode: Int,
                        val pCode: Int
                    )

                    val specsMap = mutableMapOf<Int, RotationSpec>()

                    if (item.has("rotations")) {
                        val rotationsArray = item.optJSONArray("rotations") ?: JSONArray()
                        for (j in 0 until rotationsArray.length()) {
                            val rotObj = rotationsArray.optJSONObject(j) ?: continue
                            val angle = rotObj.optInt("angle", 0)
                            val aStr = if (rotObj.has("a")) rotObj.optString("a") else rotObj.optString("alpha", "")
                            val nStr = if (rotObj.has("n")) rotObj.optString("n") else rotObj.optString("numeric", "")
                            val pStr = if (rotObj.has("p")) rotObj.optString("p") else rotObj.optString("punctuation", "")

                            val aCode = parseStrokeCode(aStr)
                            val nCode = parseStrokeCode(nStr)
                            val pCode = parseStrokeCode(pStr)

                            specsMap[angle] = RotationSpec(angle, aCode, nCode, pCode)
                        }
                    } else {
                        val aStr = if (item.has("a")) item.optString("a") else item.optString("alpha", "")
                        val nStr = if (item.has("n")) item.optString("n") else item.optString("numeric", "")
                        val pStr = if (item.has("p")) item.optString("p") else item.optString("punctuation", "")

                        val aCode = parseStrokeCode(aStr)
                        val nCode = parseStrokeCode(nStr)
                        val pCode = parseStrokeCode(pStr)

                        specsMap[0] = RotationSpec(0, aCode, nCode, pCode)
                    }

                    // 0, 90, 180, 270 度の回転サンプルを追加
                    for (angleDeg in 0 until 360 step 90) {
                        val spec = specsMap[angleDeg]
                        val aCode = spec?.aCode ?: 0
                        val nCode = spec?.nCode ?: 0
                        val pCode = spec?.pCode ?: 0

                        if (aCode == 0 && nCode == 0 && pCode == 0) continue

                        val rotatedPoints = rotatePoints(basePoints, angleDeg)
                        val fv = extractFeatureVector(rotatedPoints) ?: continue

                        val entryA = if (aCode != 0) StrokeDictionaryEntry(aCode, fv, rotatedPoints) else null
                        val entryN = if (nCode != 0) StrokeDictionaryEntry(nCode, fv, rotatedPoints) else null
                        val entryP = if (pCode != 0) StrokeDictionaryEntry(pCode, fv, rotatedPoints) else null

                        if (entryA != null) newAlphabet.add(entryA)
                        if (entryN != null) newNumeric.add(entryN)
                        if (entryP != null) newPunctuation.add(entryP)
                    }
                }

                synchronized(this) {
                    ALPHABET_DIC.clear()
                    ALPHABET_DIC.addAll(newAlphabet)
                    NUMERIC_DIC.clear()
                    NUMERIC_DIC.addAll(newNumeric)
                    PUNCTUATION_DIC.clear()
                    PUNCTUATION_DIC.addAll(newPunctuation)
                    isLoadedFromAsset = true
                }
            } catch (_: Exception) {
            }
        }

        private fun initDefaultDictionaries() {
            // デフォルトフォールバック用の基本ジェスチャ
            val defaultSources = listOf(
                Triple('i'.code, '1'.code, "m 6,1 v 10"),
                Triple(KeyConfig.CODE_SPACE, KeyConfig.CODE_SPACE, "m 1,6 h 10"),
                Triple(KeyConfig.CODE_BACKSPACE, KeyConfig.CODE_BACKSPACE, "m 11,6 h -10"),
                Triple(KeyConfig.CODE_ENTER, KeyConfig.CODE_ENTER, "m 10,2 -8,8")
            )
            for ((a, n, svg) in defaultSources) {
                try {
                    val path = PathParser.createPathFromPathData(svg)
                    val rawPts = PathSampler.sample(path)
                    val fv = extractFeatureVector(rawPts) ?: continue
                    ALPHABET_DIC.add(StrokeDictionaryEntry(a, fv, rawPts))
                    NUMERIC_DIC.add(StrokeDictionaryEntry(n, fv, rawPts))
                } catch (_: Exception) {
                }
            }
        }
    }
}
