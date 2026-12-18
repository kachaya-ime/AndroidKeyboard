package io.github.kachaya.keyboard

import android.content.Context
import android.view.View
import java.util.Locale

/**
 * キーボードレイアウトのテーブル（レジストリ）管理オブジェクト。
 * 各キーボードレイアウトIDに対応する [KeyboardLayoutProvider] を管理・提供します。
 *
 * 各 IME アプリケーションは [setAvailableProviders] または [registerProvider] を呼び出して、
 * 自アプリで利用可能なプロバイダ一覧を登録・制御します。
 */
object KeyboardLayoutRegistry {

    /** QWERTY 配列プロバイダ */
    val qwertyProvider: KeyboardLayoutProvider = object : KeyboardLayoutProvider {
        override val layoutId: String = "qwerty"
        override val displayName: String = "QWERTY"
        override val rowCount: Int = 5
        private var currentView: BaseLayoutKeyboardView.Qwerty? = null

        override fun createContainer(context: Context, rowHeight: Int, onAction: (InputEvent) -> Unit): View {
            return BaseLayoutKeyboardView.Qwerty(context).apply {
                this.rowHeight = rowHeight
                currentView = this
            }
        }

        override fun updateState(state: KeyboardState) {
            currentView?.updateState(state)
        }
    }

    /** Tablet 配列プロバイダ */
    val tabletProvider: KeyboardLayoutProvider = object : KeyboardLayoutProvider {
        override val layoutId: String = "tablet"
        override val displayName: String = "Tablet"
        override val rowCount: Int = 5
        private var currentView: BaseLayoutKeyboardView.Tablet? = null

        override fun createContainer(context: Context, rowHeight: Int, onAction: (InputEvent) -> Unit): View {
            return BaseLayoutKeyboardView.Tablet(context).apply {
                this.rowHeight = rowHeight
                currentView = this
            }
        }

        override fun updateState(state: KeyboardState) {
            currentView?.updateState(state)
        }
    }

    /** 物理キーボード一体型（内蔵）端末用プロバイダ */
    val builtinProvider: KeyboardLayoutProvider = object : KeyboardLayoutProvider {
        override val layoutId: String = "builtin"
        override val displayName: String = "物理キーボード一体型"
        override val rowCount: Int = 2
        private var currentView: BaseLayoutKeyboardView.Builtin? = null

        override fun createContainer(context: Context, rowHeight: Int, onAction: (InputEvent) -> Unit): View {
            return BaseLayoutKeyboardView.Builtin(context).apply {
                this.rowHeight = rowHeight
                currentView = this
            }
        }

        override fun updateState(state: KeyboardState) {
            currentView?.updateState(state)
        }
    }

    /** ニコタッチ（12キー・2タッチ）配列プロバイダ */
    val nikoProvider: KeyboardLayoutProvider = KeyboardLayoutNiko

    /** Emoji パレットプロバイダ */
    val emojiProvider: KeyboardLayoutProvider = object : KeyboardLayoutProvider {
        override val layoutId: String = "emoji"
        override val displayName: String = "絵文字"
        override val rowCount: Int = 5

        override fun createContainer(context: Context, rowHeight: Int, onAction: (InputEvent) -> Unit): View {
            return EmojiKeyboardView(context).apply {
                this.rowHeight = rowHeight
            }
        }
    }

    /** Symbol 記号パレット・記号バープロバイダ */
    val symbolsProvider: KeyboardLayoutProvider = object : KeyboardLayoutProvider {
        override val layoutId: String = "symbols"
        override val displayName: String = "記号バー"
        override val rowCount: Int = 1

        override fun createContainer(context: Context, rowHeight: Int, onAction: (InputEvent) -> Unit): View {
            return SymbolKeyboardView(context).apply {
                this.rowHeight = rowHeight
            }
        }
    }

    /** Stroke （3ペイン手書き）配列プロバイダ */
    val strokeProvider: KeyboardLayoutProvider = object : KeyboardLayoutProvider {
        override val layoutId: String = "stroke"
        override val displayName: String = "ストローク (手書き)"
        override val rowCount: Int = 4
        private var currentView: ThreePaneKeyboardView? = null

        override fun createContainer(context: Context, rowHeight: Int, onAction: (InputEvent) -> Unit): View {
            val spec = KeyboardLayoutParser.parseThreePaneFromAsset(context, "templates/stroke_layout.json")
            return ThreePaneKeyboardView(context).apply {
                this.rowHeight = rowHeight
                this.layoutSpec = spec
                this.onKeyAction = { keyConfig ->
                    val event = KeyConfigActionMapper.map(keyConfig, this)
                    if (event != null) {
                        onAction(event)
                    }
                }
                currentView = this
            }
        }

        override fun updateState(state: KeyboardState) {
            currentView?.updateState(state)
        }
    }

    /** なし（ソフトウェアキーボード非表示）プロバイダ */
    val noneProvider: KeyboardLayoutProvider = object : KeyboardLayoutProvider {
        override val layoutId: String = "none"
        override val displayName: String = "なし"
        override val rowCount: Int = 0

        override fun createContainer(context: Context, rowHeight: Int, onAction: (InputEvent) -> Unit): View {
            return View(context)
        }
    }

    /** 標準で定義されている全プロバイダの初期マップ */
    private val builtInProviders: Map<String, KeyboardLayoutProvider> = mapOf(
        "qwerty" to qwertyProvider,
        "tablet" to tabletProvider,
        "builtin" to builtinProvider,
        "niko" to nikoProvider,
        "stroke" to strokeProvider,
        "symbols" to symbolsProvider,
        "emoji" to emojiProvider,
        "none" to noneProvider
    )

    /** IDからプロバイダを検索するための全マップ */
    private val allProvidersMap = HashMap<String, KeyboardLayoutProvider>(builtInProviders)

    /** 設定画面等でユーザーが選択可能なアクティブプロバイダ一覧 */
    private var activeUserSelectableProviders: List<KeyboardLayoutProvider>? = null

    /**
     * 各 IME アプリケーションで利用可能なユーザー選択可能プロバイダ一覧を一括登録します。
     *
     * @param providers IMEが許可する [KeyboardLayoutProvider] のリスト
     */
    fun setAvailableProviders(providers: List<KeyboardLayoutProvider>) {
        activeUserSelectableProviders = providers.toList()
        providers.forEach { p ->
            allProvidersMap[p.layoutId.lowercase(Locale.getDefault())] = p
        }
    }

    /**
     * カスタムプロバイダ（例: Strokeプロバイダ等）を追加登録します。
     *
     * @param provider 追加登録する [KeyboardLayoutProvider]
     */
    fun registerProvider(provider: KeyboardLayoutProvider) {
        val key = provider.layoutId.lowercase(Locale.getDefault())
        allProvidersMap[key] = provider
        val current = activeUserSelectableProviders
        if (current != null && current.none { it.layoutId.equals(provider.layoutId, ignoreCase = true) }) {
            activeUserSelectableProviders = current + provider
        }
    }

    /**
     * 設定画面等でユーザーが選択可能なキーボードプロバイダ一覧を取得します。
     * [setAvailableProviders] が呼ばれていない場合はデフォルトの全プロバイダ一覧を返します。
     */
    val userSelectableProviders: List<KeyboardLayoutProvider>
        get() = activeUserSelectableProviders ?: listOf(
            symbolsProvider,
            qwertyProvider,
            tabletProvider,
            builtinProvider,
            nikoProvider,
            strokeProvider,
            noneProvider
        )

    /**
     * 指定されたレイアウト名に対応する [KeyboardLayoutProvider] を取得します。
     */
    fun getProvider(layoutName: String): KeyboardLayoutProvider {
        val key = layoutName.lowercase(Locale.getDefault())
        return allProvidersMap[key] ?: qwertyProvider
    }
}
