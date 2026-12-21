package io.github.kachaya.keyboard

import android.content.Context
import android.graphics.Paint
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * tool 側で生成された emoji.txt を非同期に読み込み、グループごとに分類した絵文字アイテムを返すパーサークラスです。
 */
object EmojiParser {
    private const val TAG = "EmojiParser"

    @Volatile
    private var cachedGroupMap: Map<String, List<Item>>? = null

    /**
     * 絵文字データ（文字、説明、グループ名）を保持するデータクラス。
     */
    data class Item(
        val emoji: String,
        val description: String,
        val group: String
    )

    /**
     * キャッシュが存在すれば即時に返し、無ければ同期的にパースして結果をキャッシュ・返却します。
     *
     * @param context コンテキスト
     * @return グループ名をキーとする Item リストのマップ
     */
    fun parse(context: Context?): Map<String, List<Item>> {
        if (context == null) return getFallbackEmojis()
        cachedGroupMap?.let { return it }
        val result = parseInternal(context)
        cachedGroupMap = result
        return result
    }

    /**
     * バックグラウンド（Dispatchers.IO）で非同期に絵文字データの読み込みとフォント表示判定を行い、
     * パース完了後にメインスレッド（Dispatchers.Main）で [onComplete] コールバックを通知します。
     *
     * @param context コンテキスト
     * @param scope コルーチンスコープ（デフォルト: Dispatchers.IO）
     * @param onComplete パース完了時コールバック
     */
    fun parseAsync(
        context: Context?,
        scope: CoroutineScope = CoroutineScope(Dispatchers.IO),
        onComplete: (Map<String, List<Item>>) -> Unit
    ) {
        if (context == null) {
            onComplete(getFallbackEmojis())
            return
        }
        cachedGroupMap?.let {
            onComplete(it)
            return
        }

        scope.launch(Dispatchers.IO) {
            val result = parseInternal(context)
            cachedGroupMap = result
            withContext(Dispatchers.Main) {
                onComplete(result)
            }
        }
    }

    /**
     * アプリ起動時等に絵文字データをあらかじめバックグラウンドで事前ロード（ウォームアップ）します。
     */
    fun preloadAsync(context: Context?, scope: CoroutineScope = CoroutineScope(Dispatchers.IO)) {
        if (context == null || cachedGroupMap != null) return
        scope.launch(Dispatchers.IO) {
            cachedGroupMap = parseInternal(context)
        }
    }

    private fun parseInternal(context: Context): Map<String, List<Item>> {
        val text = AssetLoader.loadAssetString(context, "emoji.txt")
            ?: return getFallbackEmojis()

        val groupMap = linkedMapOf<String, MutableList<Item>>()
        val paint = Paint()

        try {
            var currentGroup = "Smileys & Emotion"
            var currentItems: MutableList<Item>? = null
            for (rawLine in text.lineSequence()) {
                val trimmed = rawLine.trim()
                if (trimmed.isEmpty()) continue
                if (trimmed.startsWith("# ")) {
                    currentGroup = trimmed.substring(2).trim()
                    currentItems = mutableListOf()
                    groupMap[currentGroup] = currentItems
                    continue
                }
                val items = currentItems ?: mutableListOf<Item>().also {
                    currentItems = it
                    groupMap[currentGroup] = it
                }
                // デバイスのフォントで描画可能な絵文字のみ追加
                if (paint.hasGlyph(trimmed)) {
                    items.add(Item(trimmed, "", currentGroup))
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse emoji.txt", e)
        }

        // 絵文字が1つもない空のグループを除去
        groupMap.entries.removeAll { it.value.isEmpty() }

        return groupMap.ifEmpty { getFallbackEmojis() }
    }

    private fun getFallbackEmojis(): Map<String, List<Item>> = linkedMapOf(
        "Smileys & Emotion" to listOf(
            Item("😀", "grinning face", "Smileys & Emotion"),
            Item("😂", "face with tears of joy", "Smileys & Emotion"),
            Item("😍", "smiling face with heart-eyes", "Smileys & Emotion"),
            Item("👍", "thumbs up", "People & Body"),
            Item("❤️", "red heart", "Smileys & Emotion")
        )
    )
}
