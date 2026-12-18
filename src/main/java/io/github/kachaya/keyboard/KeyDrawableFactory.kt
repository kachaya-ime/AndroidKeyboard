package io.github.kachaya.keyboard

import android.content.Context
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.StateListDrawable
import android.util.StateSet

/**
 * コード上で動的にキートップの背景 Drawable (StateListDrawable + InsetDrawable) を生成するファクトリオブジェクトです。
 */
object KeyDrawableFactory {

    /**
     * [KeyBackgroundType] に基づいて動的な [Drawable] を生成します。
     *
     * @param context コンテキスト
     * @param type 背景種別（NORMAL, ACTION, ACTIVE）
     * @param cornerRadiusDp 角丸サイズ (dp)
     * @param insetDp キーの四方余白 (dp)
     * @param isDark ダークテーマかどうか
     * @param borderColor 枠線カラー（0で枠線なし）
     */
    fun createKeyDrawableByType(
        context: Context,
        type: KeyBackgroundType,
        cornerRadiusDp: Float = 4f,
        insetDp: Float = 2f,
        isDark: Boolean = KeyboardThemeManager.isDarkTheme(context),
        borderColor: Int = 0
    ): Drawable {
        val palette = KeyboardPalette.from(context, isDark)
        val (normalColor, pressedColor) = when (type) {
            KeyBackgroundType.NORMAL -> palette.keyBg to palette.keyPressedBg
            KeyBackgroundType.ACTION -> palette.actionKeyBg to palette.actionKeyPressedBg
            KeyBackgroundType.ACTIVE -> palette.activeKeyBg to palette.activeKeyPressedBg
        }

        return createKeyButtonDrawable(
            context = context,
            normalColor = normalColor,
            pressedColor = pressedColor,
            disabledColor = palette.disabledBg,
            borderColor = borderColor,
            cornerRadiusDp = cornerRadiusDp,
            insetDp = insetDp
        )
    }

    /**
     * 指定された各状態（Normal, Pressed, Disabled）のカラー、角丸、余白インセット、枠線に基づいて
     * キートップの StateListDrawable / InsetDrawable を動的生成します。
     */
    fun createKeyButtonDrawable(
        context: Context,
        normalColor: Int,
        pressedColor: Int,
        disabledColor: Int,
        borderColor: Int = 0,
        cornerRadiusDp: Float = 4f,
        insetDp: Float = 2f
    ): Drawable {
        val density = context.resources.displayMetrics.density
        val radiusPx = cornerRadiusDp * density
        val insetPx = (insetDp * density).toInt()
        val strokeWidthPx = (1 * density).toInt().coerceAtLeast(1)

        fun GradientDrawable.applyStroke() {
            if (borderColor != 0) {
                setStroke(strokeWidthPx, borderColor)
            }
        }

        val stateListDrawable = StateListDrawable().apply {
            addState(
                intArrayOf(-android.R.attr.state_enabled),
                GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    setColor(disabledColor)
                    cornerRadius = radiusPx
                    applyStroke()
                }
            )
            addState(
                intArrayOf(android.R.attr.state_pressed),
                GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    setColor(pressedColor)
                    cornerRadius = radiusPx
                    applyStroke()
                }
            )
            addState(
                intArrayOf(android.R.attr.state_selected),
                GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    setColor(pressedColor)
                    cornerRadius = radiusPx
                    applyStroke()
                }
            )
            addState(
                StateSet.WILD_CARD,
                GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    setColor(normalColor)
                    cornerRadius = radiusPx
                    applyStroke()
                }
            )
        }

        return if (insetPx > 0) {
            InsetDrawable(stateListDrawable, insetPx, insetPx, insetPx, insetPx)
        } else {
            stateListDrawable
        }
    }
}
