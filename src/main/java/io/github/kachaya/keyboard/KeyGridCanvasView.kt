package io.github.kachaya.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.text.Layout
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.util.AttributeSet
import android.util.SparseArray
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat

/**
 * [KeyGridCanvasView] 上に描画される 1 つのキーのモデルです。
 */
data class CanvasKey(
    var weight: Float = 1.0f,
    var isGap: Boolean = false,
    var isEnabled: Boolean = true,
    var label: CharSequence = "",
    var subText: String = "",
    var subText2: String = "",
    var iconResId: Int = 0,
    var backgroundType: KeyBackgroundType = KeyBackgroundType.NORMAL,
    var isSelected: Boolean = false,
    var showBorder: Boolean = false,
    var isNikoStyle: Boolean = false,
    var repeatable: Boolean = false,
    var tag: Any? = null,
    val rect: RectF = RectF()
)

/**
 * 複数のキーを単一の [Canvas] に直接描画し、`pointerId` ベースのマルチタッチ・
 * 指移動時の選択ハイライト追従を一元管理するカスタム [View] です。
 */
class KeyGridCanvasView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    /**
     * 1行あたりの固定高さ（px）。
     * 0 以下の場合は親から与えられた高さを行数で均等分割します。
     */
    var rowHeightPx: Int = 0
        set(value) {
            if (field != value) {
                field = value
                requestLayout()
            }
        }

    /** ポインタ押下時のコールバック */
    var onKeyDown: ((key: CanvasKey, pointerId: Int) -> Unit)? = null

    /** ポインタ移動で対象キーが変化した時のコールバック */
    var onKeySlide: ((oldKey: CanvasKey?, newKey: CanvasKey?, pointerId: Int) -> Unit)? = null

    /** ポインタ離上時のコールバック（領域外で離した場合は key が null） */
    var onKeyUp: ((key: CanvasKey?, initialKey: CanvasKey?, pointerId: Int) -> Unit)? = null

    /** タッチキャンセル時のコールバック */
    var onTouchCancel: (() -> Unit)? = null

    private var rows: List<List<CanvasKey>> = emptyList()

    /** pointerId -> 現在指の下にあるキー */
    private val activePointers = mutableMapOf<Int, CanvasKey>()

    /** pointerId -> 最初に押下されたキー */
    private val initialPointers = mutableMapOf<Int, CanvasKey>()

    private var palette: KeyboardPalette = KeyboardPalette.from(context)
    private val iconCache = SparseArray<Drawable?>()

    private val density: Float get() = resources.displayMetrics.density
    private val scaledDensity: Float get() = resources.displayMetrics.scaledDensity

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val mainTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val subTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val drawRect = RectF()

    init {
        isClickable = true
        isFocusable = false
    }

    /**
     * テーマ変更時などにカラーパレットとアイコンキャッシュを再読み込みします。
     */
    fun refreshPalette() {
        palette = KeyboardPalette.from(context)
        iconCache.clear()
        invalidate()
    }

    /**
     * 描画対象のキー行リストを設定します。
     */
    fun setRows(newRows: List<List<CanvasKey>>) {
        val rowCountChanged = rows.size != newRows.size
        rows = newRows
        activePointers.clear()
        initialPointers.clear()
        if (width > 0 && height > 0) {
            layoutKeys(width, height)
        }
        if (rowCountChanged && rowHeightPx > 0) {
            requestLayout()
        } else {
            invalidate()
        }
    }

    /**
     * 現在のキー行リストを返します。
     */
    fun getRows(): List<List<CanvasKey>> = rows

    /**
     * 現在いずれかのポインタで押下中（またはスライド選択中）のキー一覧を返します。
     */
    fun getActiveKeys(): Collection<CanvasKey> = activePointers.values

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredWidth = MeasureSpec.getSize(widthMeasureSpec)
        val desiredHeight = if (rowHeightPx > 0 && rows.isNotEmpty()) {
            rowHeightPx * rows.size
        } else {
            MeasureSpec.getSize(heightMeasureSpec)
        }
        setMeasuredDimension(
            resolveSize(desiredWidth, widthMeasureSpec),
            resolveSize(desiredHeight, heightMeasureSpec)
        )
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        layoutKeys(w, h)
    }

    internal fun layoutKeys(w: Int, h: Int) {
        if (rows.isEmpty() || w <= 0 || h <= 0) return
        val rowCount = rows.size
        val rHeight = if (rowHeightPx > 0) rowHeightPx.toFloat() else h.toFloat() / rowCount

        for (r in 0 until rowCount) {
            val row = rows[r]
            var totalWeight = 0f
            for (k in row) {
                totalWeight += k.weight
            }
            if (totalWeight <= 0f) continue

            val top = r * rHeight
            val bottom = top + rHeight
            var x = 0f
            for (k in row) {
                val kw = w * (k.weight / totalWeight)
                k.rect.set(x, top, x + kw, bottom)
                x += kw
            }
        }
    }

    /**
     * 指定座標 ([x], [y]) にある操作可能な [CanvasKey] を返します。
     */
    fun findKeyAt(x: Float, y: Float): CanvasKey? {
        for (row in rows) {
            for (key in row) {
                if (key.isGap || !key.isEnabled) continue
                if (key.rect.contains(x, y)) {
                    return key
                }
            }
        }
        return null
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val idx = event.actionIndex
                val pointerId = event.getPointerId(idx)
                val key = findKeyAt(event.getX(idx), event.getY(idx))
                if (key != null) {
                    activePointers[pointerId] = key
                    initialPointers[pointerId] = key
                    invalidate()
                    onKeyDown?.invoke(key, pointerId)
                }
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                var changed = false
                for (i in 0 until event.pointerCount) {
                    val pointerId = event.getPointerId(i)
                    if (!initialPointers.containsKey(pointerId)) continue
                    val oldKey = activePointers[pointerId]
                    val newKey = findKeyAt(event.getX(i), event.getY(i))
                    if (newKey !== oldKey) {
                        if (newKey != null) {
                            activePointers[pointerId] = newKey
                        } else {
                            activePointers.remove(pointerId)
                        }
                        changed = true
                        onKeySlide?.invoke(oldKey, newKey, pointerId)
                    }
                }
                if (changed) {
                    invalidate()
                }
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val idx = event.actionIndex
                val pointerId = event.getPointerId(idx)
                val activeKey = activePointers.remove(pointerId)
                val initialKey = initialPointers.remove(pointerId)
                invalidate()
                if (initialKey != null) {
                    onKeyUp?.invoke(activeKey, initialKey, pointerId)
                }
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                val hadPointers = activePointers.isNotEmpty() || initialPointers.isNotEmpty()
                activePointers.clear()
                initialPointers.clear()
                if (hadPointers) {
                    invalidate()
                    onTouchCancel?.invoke()
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (rows.isEmpty()) return

        val insetPx = 2f * density
        val radiusPx = 4f * density
        val strokeWidthPx = (1f * density).coerceAtLeast(1f)
        borderPaint.strokeWidth = strokeWidthPx
        borderPaint.color = palette.strokeBorderColor

        for (row in rows) {
            for (key in row) {
                if (key.isGap) continue
                drawKey(canvas, key, insetPx, radiusPx)
            }
        }
    }

    private fun drawKey(canvas: Canvas, key: CanvasKey, insetPx: Float, radiusPx: Float) {
        val isPressed = isKeyPressed(key)
        val bgColor = when {
            !key.isEnabled -> palette.disabledBg
            isPressed || key.isSelected -> when (key.backgroundType) {
                KeyBackgroundType.NORMAL -> palette.keyPressedBg
                KeyBackgroundType.ACTION -> palette.actionKeyPressedBg
                KeyBackgroundType.ACTIVE -> palette.activeKeyPressedBg
            }
            else -> when (key.backgroundType) {
                KeyBackgroundType.NORMAL -> palette.keyBg
                KeyBackgroundType.ACTION -> palette.actionKeyBg
                KeyBackgroundType.ACTIVE -> palette.activeKeyBg
            }
        }

        drawRect.set(
            key.rect.left + insetPx,
            key.rect.top + insetPx,
            key.rect.right - insetPx,
            key.rect.bottom - insetPx
        )

        bgPaint.color = bgColor
        canvas.drawRoundRect(drawRect, radiusPx, radiusPx, bgPaint)

        if (key.showBorder) {
            canvas.drawRoundRect(drawRect, radiusPx, radiusPx, borderPaint)
        }

        val textColor = if (key.backgroundType == KeyBackgroundType.ACTIVE) {
            palette.activeKeyText
        } else {
            palette.keyText
        }

        // 1. アイコン描画
        if (key.iconResId != 0) {
            val drawable = getCachedIcon(key.iconResId, textColor)
            if (drawable != null) {
                val iconSize = (20f * density).toInt()
                val cx = key.rect.centerX().toInt()
                val cy = key.rect.centerY().toInt()
                drawable.setBounds(
                    cx - iconSize / 2,
                    cy - iconSize / 2,
                    cx + iconSize / 2,
                    cy + iconSize / 2
                )
                drawable.draw(canvas)
                return
            }
        }

        // 2. Spanned テキスト（ニコタッチの言語切替 "あ1" 等）
        val label = key.label
        if (label is Spanned && key.rect.width() > 0f) {
            drawSpannedText(canvas, key, label, textColor)
            return
        }

        // 3. ニコタッチのメイン文字 + サブテキスト2段
        if (key.isNikoStyle && (key.subText.isNotEmpty() || key.subText2.isNotEmpty())) {
            drawNikoKeyText(canvas, key, textColor)
            return
        }

        // 4. 通常テキストラベル
        drawStandardText(canvas, key, textColor)
    }

    private fun isKeyPressed(key: CanvasKey): Boolean {
        for (active in activePointers.values) {
            if (active === key) return true
        }
        return false
    }

    private fun getCachedIcon(resId: Int, tintColor: Int): Drawable? {
        val cached = iconCache.get(resId)
        if (cached != null) {
            DrawableCompat.setTint(cached, tintColor)
            return cached
        }
        val themedContext = KeyboardThemeManager.getThemedContext(context)
        val drawable = ContextCompat.getDrawable(themedContext, resId)?.mutate()
        if (drawable != null) {
            DrawableCompat.setTint(drawable, tintColor)
            iconCache.put(resId, drawable)
        }
        return drawable
    }

    private fun drawSpannedText(canvas: Canvas, key: CanvasKey, text: Spanned, textColor: Int) {
        mainTextPaint.textSize = 16f * density
        mainTextPaint.color = textColor
        mainTextPaint.textAlign = Paint.Align.LEFT

        val widthPx = key.rect.width().toInt().coerceAtLeast(1)
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, mainTextPaint, widthPx)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .build()

        canvas.save()
        val y = key.rect.top + (key.rect.height() - layout.height) / 2f
        canvas.translate(key.rect.left, y)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun drawNikoKeyText(canvas: Canvas, key: CanvasKey, textColor: Int) {
        val mainT = key.label.toString()
        val subT = key.subText
        val subT2 = key.subText2

        mainTextPaint.textSize = 20f * density
        mainTextPaint.color = textColor
        mainTextPaint.textAlign = Paint.Align.RIGHT

        subTextPaint.textSize = 10f * density
        subTextPaint.color = textColor
        subTextPaint.textAlign = Paint.Align.LEFT

        val mainMetrics = mainTextPaint.fontMetrics
        val subMetrics = subTextPaint.fontMetrics

        val mainHeight = mainMetrics.descent - mainMetrics.ascent
        val subLineHeight = subMetrics.descent - subMetrics.ascent
        val subGap = 2f * density
        val totalSubHeight = subLineHeight * 2 + subGap

        val groupHeight = maxOf(mainHeight, totalSubHeight)
        val groupTop = key.rect.top + (key.rect.height() - groupHeight) / 2f
        val commonBottom = groupTop + groupHeight

        val mainY = commonBottom - mainMetrics.descent
        val sub2Y = commonBottom - subMetrics.descent
        val sub1Y = sub2Y - subLineHeight - subGap

        val centerX = key.rect.centerX()
        val gap = 3f * density

        canvas.drawText(mainT, centerX - gap, mainY, mainTextPaint)

        val rightX = centerX + gap
        canvas.drawText(subT, rightX, sub1Y, subTextPaint)
        canvas.drawText(subT2, rightX, sub2Y, subTextPaint)
    }

    private fun drawStandardText(canvas: Canvas, key: CanvasKey, textColor: Int) {
        val t = key.label.toString()
        if (t.isEmpty()) return

        mainTextPaint.textSize = if (key.isNikoStyle) {
            (if (t.length >= 2) 14f else 20f) * density
        } else {
            (if (t.length >= 2) 12f else 22f) * scaledDensity
        }
        mainTextPaint.color = textColor
        mainTextPaint.textAlign = Paint.Align.CENTER

        val metrics = mainTextPaint.fontMetrics
        val y = key.rect.centerY() - (metrics.descent + metrics.ascent) / 2f
        canvas.drawText(t, key.rect.centerX(), y, mainTextPaint)
    }
}
