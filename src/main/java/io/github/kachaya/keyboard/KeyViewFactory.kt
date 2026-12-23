package io.github.kachaya.keyboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.util.TypedValue
import android.view.inputmethod.EditorInfo
import android.widget.Button
import androidx.appcompat.widget.AppCompatButton
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.DrawableCompat

/**
 * キーボードの各キー（Button）を生成し、共通のスタイルを適用するためのファクトリクラスです。
 *
 * 実際の入力ビュー（InputView）とカスタマイズ画面（KeyboardCustomizerActivity）の両方で
 * 一貫した見た目を維持するために使用されます。
 */
object KeyViewFactory {

    /**
     * アイコン（Drawable）をボタンの上下左右の中央に描画するカスタム Button です。
     */
    private class CenteredIconButton(context: Context) : AppCompatButton(context, null, 0) {
        init {
            gravity = android.view.Gravity.CENTER
        }

        var centerIcon: Drawable? = null
            set(value) {
                field = value
                invalidate()
            }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val icon = centerIcon ?: return
            val iconSize = (20f * resources.displayMetrics.density).toInt()
            val left = (width - iconSize) / 2
            val top = (height - iconSize) / 2
            icon.setBounds(left, top, left + iconSize, top + iconSize)
            icon.draw(canvas)
        }
    }

    /**
     * [KeyPresentationModel] に基づいて、スタイル適用済みの Button を生成します。
     *
     * @param context コンテキスト
     * @param model 解決済みのキートップ表示情報
     * @param tag ボタンに付与するタグオブジェクト（KeyConfig または KeySpec 等）
     * @return スタイルが適用された Button インスタンス
     */
    fun createKeyButton(
        context: Context,
        model: KeyPresentationModel,
        tag: Any? = null
    ): Button {
        val themedContext = KeyboardThemeManager.getThemedContext(context)
        val bgRes = if (model.isFunctional) R.drawable.kb_bg_function_button_selector else R.drawable.kb_bg_character_button_selector

        return CenteredIconButton(themedContext).apply {
            this.tag = tag ?: model
            gravity = android.view.Gravity.CENTER
            isAllCaps = false
            setPadding(0, 0, 0, 0)
            setBackgroundResource(bgRes)
            updateKeyButton(this, model, tag)
        }
    }

    /**
     * 指定された KeyConfig に基づいて、スタイル適用済みの Button を生成します。
     *
     * @param context コンテキスト
     * @param config キーの構成情報
     * @param editorInfo エディタ情報（Enter キーアイコン解決用）
     * @param defaultIconResId デフォルトのアイコンリソースID（指定がある場合）
     * @return スタイルが適用された Button インスタンス
     */
    fun createKeyButton(
        context: Context,
        config: KeyConfig,
        editorInfo: EditorInfo? = null,
        defaultIconResId: Int = 0
    ): Button {
        val model = KeyPresentationResolver.resolve(config, editorInfo, defaultIconResId)
        return createKeyButton(context, model, tag = config)
    }

    /**
     * [KeyPresentationModel] に基づいて、キーボタンの表示（ラベル、アイコン、フォントサイズ、機能キー用背景・テキスト色）を更新します。
     *
     * @param b 対象の Button
     * @param model 解決済みのキートップ表示情報
     * @param tag ボタンに付与するタグオブジェクト
     */
    fun updateKeyButton(
        b: Button?,
        model: KeyPresentationModel?,
        tag: Any? = null
    ) {
        if (b == null) return
        if (model == null) {
            updateKeyLabel(b, "")
            (b as? CenteredIconButton)?.centerIcon = null
            b.setCompoundDrawables(null, null, null, null)
            b.tag = null
            return
        }

        b.tag = tag ?: model
        b.background = KeyDrawableFactory.createKeyDrawableByType(b.context, model.backgroundType)

        val themedContext = KeyboardThemeManager.getThemedContext(b.context)
        val palette = KeyboardPalette.from(b.context)
        val textColor = palette.keyText
        b.setTextColor(textColor)

        // キートップアイコンの解決
        if (model.iconResId != 0) {
            val drawable = ContextCompat.getDrawable(themedContext, model.iconResId)?.mutate()
            if (drawable != null) {
                DrawableCompat.setTint(drawable, textColor)
                if (b is CenteredIconButton) {
                    b.setCompoundDrawables(null, null, null, null)
                    b.centerIcon = drawable
                } else {
                    val iconSize = (20f * b.resources.displayMetrics.density).toInt()
                    drawable.setBounds(0, 0, iconSize, iconSize)
                    b.setCompoundDrawables(drawable, null, null, null)
                }
                b.text = "" // アイコン描画時はテキストを空にする
                return
            }
        }

        // アイコンがない場合はテキストラベルを描画
        (b as? CenteredIconButton)?.centerIcon = null
        b.setCompoundDrawables(null, null, null, null)
        updateKeyLabel(b, model.label)
    }

    /**
     * キーボタンの構成（ラベル、アイコン、フォントサイズ、機能キー用背景・テキスト色）を最新の KeyConfig に更新します。
     *
     * @param b 対象の Button
     * @param config 設定するキーの構成情報
     * @param editorInfo エディタ情報（Enter キーアイコン解決用）
     * @param defaultIconResId デフォルトのアイコンリソースID（指定がある場合）
     */
    fun updateKeyButton(
        b: Button?,
        config: KeyConfig?,
        editorInfo: EditorInfo? = null,
        defaultIconResId: Int = 0
    ) {
        if (config == null) {
            updateKeyButton(b, null as KeyPresentationModel?, null)
        } else {
            val model = KeyPresentationResolver.resolve(config, editorInfo, defaultIconResId)
            updateKeyButton(b, model, tag = config)
        }
    }

    /**
     * キーボタンのラベルテキストを設定し、文字数に応じて適切なフォントサイズ（2文字以上は12sp、1文字以下は22sp）を適用します。
     *
     * @param b 対象の Button
     * @param label 設定するラベル文字列（CharSequence または Spannable）
     */
    fun updateKeyLabel(b: Button?, label: CharSequence?) {
        if (b == null) return
        b.text = label
        val textSizeSp = if (label != null && label.length >= 2) 12f else 22f
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSizeSp)
    }
}
