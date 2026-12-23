package io.github.kachaya.keyboard

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView

/**
 * カーソル位置や InputView / アンカー直上に
 * モード切り替えや各種状態通知メッセージを短時間（自動消去タイマー付き）でポップアップ表示する
 * オーバーレイ管理ヘルパークラスです。
 *
 * Material Design 3 に準拠したスタイリングと自動消去（Auto Dismiss）機能を備えています。
 */
class FloatingTooltipOverlay(
    private val context: Context,
    private val dpToPx: (Float) -> Int = { dp -> (dp * context.resources.displayMetrics.density).toInt() },
    private val getThemeColors: () -> CandidateColors = { CandidateColors.from(context) },
    private val getAnchorView: () -> View?,
    private val getInputView: () -> View? = { null },
    private val defaultAutoDismissDelayMs: Long = 1000L
) {

    private var popupWindow: PopupWindow? = null
    private var messageTextView: TextView? = null

    private val handler = Handler(Looper.getMainLooper())
    private var dismissRunnable: Runnable? = null

    private var lastX: Int = Int.MIN_VALUE
    private var lastY: Int = Int.MIN_VALUE
    private var lastWidth: Int = Int.MIN_VALUE
    private var lastHeight: Int = Int.MIN_VALUE

    companion object {
        private const val TAG = "FloatingTooltipOverlay"
    }

    private fun scheduleAutoDismiss(delayMs: Long) {
        dismissRunnable?.let { handler.removeCallbacks(it) }
        val runnable = Runnable { dismiss() }
        dismissRunnable = runnable
        handler.postDelayed(runnable, delayMs)
    }

    private fun cancelAutoDismiss() {
        dismissRunnable?.let { handler.removeCallbacks(it) }
        dismissRunnable = null
    }

    private fun createPopupWindow(): PopupWindow {
        val density = context.resources.displayMetrics.density
        val colors = getThemeColors()

        val container = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dpToPx(6f), dpToPx(4f), dpToPx(6f), dpToPx(4f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(colors.candidateBg)
                cornerRadius = 6 * density
                setStroke(dpToPx(1f), colors.strokeBorderColor)
            }
            elevation = dpToPx(6f).toFloat()
        }

        // Material Design 3 準拠 (Label Small: 12sp Medium)
        val tv = TextView(context).apply {
            textSize = 12f
            setPadding(dpToPx(2f), dpToPx(1f), dpToPx(2f), dpToPx(1f))
            setTextColor(colors.candidateText)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }

        container.addView(
            tv,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        )

        messageTextView = tv

        return PopupWindow(
            container,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            false
        ).apply {
            isOutsideTouchable = false
            isFocusable = false
            isClippingEnabled = false
            elevation = dpToPx(6f).toFloat()
            animationStyle = android.R.style.Animation
        }
    }

    /**
     * 指定されたメッセージをツールチップとしてポップアップ表示します。
     *
     * @param message 表示する文字列（例: "かな", "英数", "Shift Lock" 等）
     * @param isCursorAnchorValid カーソル座標情報が有効かどうか
     * @param cursorX カーソルのX座標
     * @param cursorYBottom カーソルのY座標下端
     * @param cursorYTop カーソルのY座標上端
     * @param autoDismissDelayMs 自動消去までの時間 (ミリ秒)
     */
    fun showTooltip(
        message: String,
        isCursorAnchorValid: Boolean = false,
        cursorX: Float = Float.NaN,
        cursorYBottom: Float = Float.NaN,
        cursorYTop: Float = Float.NaN,
        autoDismissDelayMs: Long = defaultAutoDismissDelayMs,
        tooltipPosition: String = "top"
    ) {
        cancelAutoDismiss()
        scheduleAutoDismiss(autoDismissDelayMs)

        if (popupWindow == null) {
            popupWindow = createPopupWindow()
        }

        val tv = messageTextView ?: return
        tv.text = message

        showInternal(isCursorAnchorValid, cursorX, cursorYBottom, cursorYTop, tooltipPosition)
    }

    private fun showInternal(
        isCursorAnchorValid: Boolean,
        cursorX: Float,
        cursorYBottom: Float,
        cursorYTop: Float,
        tooltipPosition: String = "top"
    ) {
        val popup = popupWindow ?: return
        val contentView = popup.contentView ?: return

        val displayMetrics = context.resources.displayMetrics
        val screenWidth = displayMetrics.widthPixels
        val screenHeight = displayMetrics.heightPixels

        val inputView = getInputView()
        val inputViewLoc = IntArray(2)
        val inputViewTopY: Int
        if (inputView != null && inputView.isShown) {
            inputView.getLocationOnScreen(inputViewLoc)
            inputViewTopY = if (inputViewLoc[1] > 0) inputViewLoc[1] else (screenHeight - dpToPx(280f))
        } else {
            val anchor = getAnchorView()
            if (anchor != null && anchor.isShown) {
                anchor.getLocationOnScreen(inputViewLoc)
                inputViewTopY = if (inputViewLoc[1] > 0) inputViewLoc[1] else (screenHeight - dpToPx(280f))
            } else {
                inputViewTopY = screenHeight - dpToPx(280f)
            }
        }

        val maxBottomY = minOf(inputViewTopY - dpToPx(8f), screenHeight - dpToPx(8f))

        contentView.measure(
            View.MeasureSpec.makeMeasureSpec(screenWidth - dpToPx(32f), View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(screenHeight, View.MeasureSpec.AT_MOST)
        )

        val popupWidth = contentView.measuredWidth
        val popupHeight = contentView.measuredHeight

        var screenX: Int
        var screenY: Int

        if (isCursorAnchorValid && (!cursorYBottom.isNaN() || !cursorYTop.isNaN())) {
            if (cursorX.isNaN()) {
                screenX = dpToPx(16f)
            } else {
                screenX = cursorX.toInt()
                screenX = screenX.coerceIn(dpToPx(16f), maxOf(dpToPx(16f), screenWidth - popupWidth - dpToPx(16f)))
            }

            if ("top" == tooltipPosition) {
                val preferredY = if (!cursorYTop.isNaN()) cursorYTop.toInt() - popupHeight - dpToPx(4f) else cursorYBottom.toInt() - popupHeight - dpToPx(4f)
                if (preferredY >= dpToPx(8f)) {
                    screenY = preferredY
                } else {
                    screenY = if (!cursorYBottom.isNaN()) cursorYBottom.toInt() + dpToPx(4f) else preferredY
                }
            } else {
                val preferredY = if (!cursorYBottom.isNaN()) cursorYBottom.toInt() + dpToPx(4f) else cursorYTop.toInt() + dpToPx(4f)
                if (preferredY + popupHeight <= maxBottomY) {
                    screenY = preferredY
                } else {
                    screenY = if (!cursorYTop.isNaN()) cursorYTop.toInt() - popupHeight - dpToPx(4f) else preferredY
                }
            }
        } else {
            screenX = dpToPx(16f)
            val anchor = getAnchorView()
            val loc = IntArray(2)
            if (anchor != null && anchor.isShown) {
                anchor.getLocationOnScreen(loc)
                screenY = loc[1] - popupHeight - dpToPx(8f)
            } else {
                screenY = screenHeight - popupHeight - dpToPx(100f)
            }
        }

        screenY = maxOf(dpToPx(8f), minOf(screenY, maxBottomY - popupHeight))

        if (popup.isShowing &&
            kotlin.math.abs(lastX - screenX) < 3 &&
            kotlin.math.abs(lastY - screenY) < 3 &&
            kotlin.math.abs(lastWidth - popupWidth) < 3 &&
            kotlin.math.abs(lastHeight - popupHeight) < dpToPx(16f)
        ) {
            return
        }

        lastX = screenX
        lastY = screenY
        lastWidth = popupWidth
        lastHeight = popupHeight

        showPopupAtScreenLocationWithSize(popup, screenX, screenY, popupWidth, popupHeight)
    }

    private fun showPopupAtScreenLocationWithSize(
        popup: PopupWindow,
        screenX: Int,
        screenY: Int,
        width: Int,
        height: Int
    ) {
        val anchor = getAnchorView() ?: return
        if (anchor.windowToken == null || !anchor.isAttachedToWindow) {
            if (popup.isShowing) {
                try {
                    popup.dismiss()
                } catch (_: Exception) {
                }
            }
            return
        }

        val loc = IntArray(2)
        anchor.getLocationOnScreen(loc)

        val x = screenX - loc[0]
        val y = screenY - loc[1]

        try {
            popup.isClippingEnabled = false
            if (popup.isShowing) {
                popup.update(x, y, width, height)
            } else {
                popup.showAtLocation(anchor, Gravity.NO_GRAVITY, x, y)
                popup.update(x, y, width, height)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to show floating tooltip popup", e)
        }
    }

    /**
     * 現在表示中のツールチップを消去します。
     */
    fun dismiss() {
        cancelAutoDismiss()
        popupWindow?.dismiss()
        lastX = Int.MIN_VALUE
        lastY = Int.MIN_VALUE
        lastWidth = Int.MIN_VALUE
        lastHeight = Int.MIN_VALUE
    }
}
