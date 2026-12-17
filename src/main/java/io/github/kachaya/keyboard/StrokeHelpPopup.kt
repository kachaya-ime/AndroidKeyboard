package io.github.kachaya.keyboard

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupWindow
import android.widget.ViewFlipper
import kotlin.math.max

/**
 * ストローク入力のヘルプ画面をポップアップ表示するクラス。
 */
class StrokeHelpPopup {
    private var helpPopup: PopupWindow? = null

    /**
     * ストロークヘルプ画面のポップアップを表示します。
     *
     * @param context コンテキスト
     * @param anchorView 表示の基準となるアンカービュー
     */
    fun show(context: Context, anchorView: View) {
        if (helpPopup?.isShowing == true) return
        if (anchorView.windowToken == null || !anchorView.isAttachedToWindow) return

        val helpView = LayoutInflater.from(context).inflate(R.layout.kb_stroke_help, null)
        val screenWidth = context.resources.displayMetrics.widthPixels

        helpView.measure(
            View.MeasureSpec.makeMeasureSpec(screenWidth, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val helpHeight = helpView.measuredHeight

        val loc = IntArray(2)
        anchorView.getLocationOnScreen(loc)

        val popup = PopupWindow(helpView, screenWidth, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            isFocusable = true
            isOutsideTouchable = true
            isTouchable = true
            setBackgroundDrawable(ColorDrawable(0))
            animationStyle = 0
        }
        helpPopup = popup

        (helpView as ViewFlipper).setOnClickListener { helpView.showNext() }

        val statusBarHeight = getStatusBarHeight(context)
        val targetX = loc[0]
        val targetY = max(statusBarHeight, loc[1] - helpHeight)

        try {
            popup.showAtLocation(anchorView, 0, targetX, targetY)
        } catch (_: Exception) {
        }
    }

    /**
     * ヘルプポップアップを閉じます。
     */
    fun dismiss() {
        try {
            if (helpPopup?.isShowing == true) {
                helpPopup?.dismiss()
            }
        } catch (_: Exception) {
        }
        helpPopup = null
    }

    val isShowing: Boolean
        get() = helpPopup?.isShowing == true

    private fun getStatusBarHeight(context: Context): Int {
        val resourceId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resourceId > 0) {
            context.resources.getDimensionPixelSize(resourceId)
        } else {
            0
        }
    }
}
