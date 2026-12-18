package io.github.kachaya.keyboard

import android.content.Context
import android.media.AudioManager
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import androidx.preference.PreferenceManager

/**
 * 画面キーボードタップ時の触覚（バイブレーション）および音響（キー打鍵音）フィードバックを一元管理するヘルパークラスです。
 */
class KeyFeedbackHelper(private val context: Context) {

    /** 触覚フィードバックが有効かどうか */
    var isHapticEnabled: Boolean = true

    /** 音響フィードバックが有効かどうか */
    var isSoundEnabled: Boolean = true

    private var audioManager: AudioManager? = null
    private var lastFeedbackTimeMs: Long = 0L

    init {
        audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        readPrefs()
    }

    /**
     * 共有設定から触覚・音響フィードバックの設定値を最新状態に更新します。
     */
    fun readPrefs() {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        isHapticEnabled = prefs.getBoolean("haptic_feedback", true)
        isSoundEnabled = prefs.getBoolean("sound_feedback", true)
    }

    /**
     * キー操作に応じたフィードバックの種別
     */
    enum class FeedbackType {
        /** 通常のキータップ（標準効果音 / 標準バイブ） */
        STANDARD,

        /** スペースキーのタップ */
        SPACEBAR,

        /** バックスペース／削除キーのタップ */
        DELETE,

        /** 改行／確定キーのタップ */
        RETURN,

        /** キー長押し */
        LONG_PRESS
    }

    /**
     * 指定されたビューに対して、触覚（バイブレーション）および音響（効果音）フィードバックを実行します。
     *
     * @param view 対象のビュー
     * @param type フィードバックの種別 [FeedbackType]
     */
    fun performFeedback(view: View, type: FeedbackType = FeedbackType.STANDARD) {
        val now = SystemClock.uptimeMillis()
        if (now - lastFeedbackTimeMs < 10) return
        lastFeedbackTimeMs = now

        // 1. 触覚フィードバック（バイブレーション）
        if (isHapticEnabled) {
            view.isHapticFeedbackEnabled = true
            val hapticConstant = when (type) {
                FeedbackType.LONG_PRESS -> HapticFeedbackConstants.LONG_PRESS
                else -> HapticFeedbackConstants.KEYBOARD_TAP
            }
            view.performHapticFeedback(hapticConstant)
        }

        // 2. 音響フィードバック（キータップ音）
        if (isSoundEnabled) {
            val fx = when (type) {
                FeedbackType.SPACEBAR -> AudioManager.FX_KEYPRESS_SPACEBAR
                FeedbackType.DELETE -> AudioManager.FX_KEYPRESS_DELETE
                FeedbackType.RETURN -> AudioManager.FX_KEYPRESS_RETURN
                FeedbackType.LONG_PRESS -> AudioManager.FX_KEYPRESS_STANDARD
                FeedbackType.STANDARD -> AudioManager.FX_KEYPRESS_STANDARD
            }
            try {
                audioManager?.playSoundEffect(fx)
            } catch (_: Exception) {
            }
        }
    }

    /**
     * [KeyType] または [KeyEvent] のキーコードに基づいて適切な [FeedbackType] を自動判定し、フィードバックを実行します。
     */
    fun performFeedbackForKey(view: View, keyType: KeyType? = null, keyCode: Int? = null) {
        val type = when {
            keyType == KeyType.SPACE || keyCode == KeyEvent.KEYCODE_SPACE -> FeedbackType.SPACEBAR
            keyType == KeyType.BACKSPACE || keyCode == KeyEvent.KEYCODE_DEL || keyCode == KeyEvent.KEYCODE_FORWARD_DEL -> FeedbackType.DELETE
            keyType == KeyType.ENTER || keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER -> FeedbackType.RETURN
            else -> FeedbackType.STANDARD
        }
        performFeedback(view, type)
    }

    /**
     * [KeyConfig] の設定コードに基づいて適切な [FeedbackType] を自動判定し、フィードバックを実行します。
     */
    fun performFeedbackForKeyConfig(view: View, config: KeyConfig) {
        val type = when (config.code) {
            KeyEvent.KEYCODE_SPACE -> FeedbackType.SPACEBAR
            KeyEvent.KEYCODE_DEL, KeyEvent.KEYCODE_FORWARD_DEL -> FeedbackType.DELETE
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> FeedbackType.RETURN
            else -> FeedbackType.STANDARD
        }
        performFeedback(view, type)
    }

    /**
     * [KeySpec] に基づいて適切な [FeedbackType] を自動判定し、フィードバックを実行します。
     */
    fun performFeedbackForKeySpec(view: View, spec: KeySpec) {
        performFeedbackForKey(view, spec.normalType, null)
    }
}
