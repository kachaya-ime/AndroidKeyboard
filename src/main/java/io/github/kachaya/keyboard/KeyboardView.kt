package io.github.kachaya.keyboard

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.LinearLayout

/**
 * すべてのソフトウェアキーボードビューの基底抽象クラスです。
 *
 * 共通のリスナー管理、触覚（バイブレーション）・音響（効果音）フィードバック、および修飾キー状態の更新インターフェースを提供します。
 */
abstract class KeyboardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {

    /** キー押下時のアクション通知コールバック。 */
    var onKeyAction: ((KeyConfig) -> Unit)? = null

    /** キーボードの行の高さ（ピクセル）。サブクラスで必要に応じてオーバーライドします。 */
    open var rowHeight: Int = 0

    /** 触覚・音響フィードバックの一元管理ヘルパー */
    val keyFeedbackHelper: KeyFeedbackHelper by lazy { KeyFeedbackHelper(context) }

    /** 音響フィードバックが有効かどうか */
    protected var soundEnabled: Boolean
        get() = keyFeedbackHelper.isSoundEnabled
        set(value) {
            keyFeedbackHelper.isSoundEnabled = value
        }

    /**
     * 共有設定から最新の設定（触覚・音響フィードバックの有無等）を読み込みます。
     * サブクラスでオーバーライドする場合は super.readPrefs() を呼び出す必要があります。
     */
    open fun readPrefs() {
        keyFeedbackHelper.readPrefs()
    }

    /**
     * キーボードの修飾キー状態（Shift, Ctrl 等）を反映させます。
     *
     * @param state 新しい状態
     */
    abstract fun updateState(state: KeyboardState)

    /**
     * 設定で有効な場合のみ、指定されたビューに対して触覚・音響フィードバックを実行します。
     *
     * @param v 対象のビュー
     * @param type フィードバック種別 [KeyFeedbackHelper.FeedbackType]
     */
    protected open fun performKeyFeedback(
        v: View,
        type: KeyFeedbackHelper.FeedbackType = KeyFeedbackHelper.FeedbackType.STANDARD
    ) {
        keyFeedbackHelper.performFeedback(v, type)
    }

    /**
     * [KeyType] や keyCode に応じて自動判定されたフィードバックを実行します。
     */
    protected open fun performKeyFeedback(v: View, keyType: KeyType? = null, keyCode: Int? = null) {
        keyFeedbackHelper.performFeedbackForKey(v, keyType, keyCode)
    }

    /**
     * [KeyConfig] に応じて自動判定されたフィードバックを実行します。
     */
    protected open fun performKeyFeedback(v: View, config: KeyConfig) {
        keyFeedbackHelper.performFeedbackForKeyConfig(v, config)
    }
}
