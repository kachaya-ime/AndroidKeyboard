package io.github.kachaya.keyboard

import android.content.ClipData
import android.content.ClipDescription
import android.graphics.Color
import android.graphics.Rect
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.util.TypedValue
import android.view.DragEvent
import android.view.Gravity
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.preference.PreferenceManager
import com.google.android.flexbox.FlexboxLayout
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.tabs.TabLayout
import io.github.kachaya.keyboard.R
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * キーボード配列のカスタマイズ（ドラッグ＆ドロップ編集）を行うためのアクティビティです。
 *
 * 画面上部に編集中のレイアウトプレビュー、中央に操作メニュー（保存・初期化）、
 * 下部にキーのパレットを表示します。パレットは「機能」「英字」「数字・記号」をタブで切り替えて使用します。
 * 全モード（NORMAL, SHIFT, SYMBOL）が同一の [KeySpec] グリッドを共有し、キーの増減や移動が全モードで同期します。
 */
class KeyboardCustomizerActivity : AppCompatActivity() {

    private var targetPrefKey: String = "custom_qwerty_layout"

    private lateinit var previewContainer: LinearLayout
    private lateinit var deleteZone: View
    private lateinit var paletteSpecial: FlexboxLayout
    private lateinit var paletteAlpha: FlexboxLayout
    private lateinit var paletteOther: FlexboxLayout
    private lateinit var paletteTabs: TabLayout

    private val usedChars = mutableSetOf<String>()

    private var currentLayer: Int = 0
    private var layerNames: List<String> = emptyList()

    /** 単一の真実のソースとなる統合レイアウトデータ (rows x cols) */
    private var unifiedLayout: MutableList<MutableList<KeySpec>> = mutableListOf()
    private var previousLayoutState: List<List<KeySpec>>? = null
    private var hasUnsavedChanges: Boolean = false
    private var isDragging: Boolean = false

    private val keyFeedbackHelper by lazy { KeyFeedbackHelper(this) }
    private lateinit var insertionIndicator: View

    private val backupLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
        ::backupLayout
    )

    private val restoreLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
        ::restoreLayout
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (android.os.Build.VERSION.SDK_INT >= 34) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
        setContentView(R.layout.kb_activity_customizer)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        targetPrefKey = intent.getStringExtra(EXTRA_PREF_KEY) ?: "custom_qwerty_layout"
        intent.getStringExtra(EXTRA_TITLE)?.let { title = it }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (isDragging) {
                    // ドラッグ中の画面端誤操作による戻るジェスチャーを無視する
                    return
                }
                confirmExitIfUnsaved()
            }
        })

        previewContainer = findViewById(R.id.kb_preview_container)
        previewContainer.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            updateGestureExclusion()
        }
        deleteZone = findViewById(R.id.kb_delete_zone)
        paletteSpecial = findViewById(R.id.kb_key_palette_special)
        paletteAlpha = findViewById(R.id.kb_key_palette_alpha)
        paletteOther = findViewById(R.id.kb_key_palette_other)
        paletteTabs = findViewById(R.id.kb_palette_tabs)

        paletteTabs.apply {
            addTab(newTab().setText("機能"))
            addTab(newTab().setText("英字"))
            addTab(newTab().setText("数字・記号"))
            addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
                override fun onTabSelected(tab: TabLayout.Tab) {
                    updatePaletteVisibility(tab.position)
                }

                override fun onTabUnselected(tab: TabLayout.Tab) {}

                override fun onTabReselected(tab: TabLayout.Tab) {}
            })
        }

        val modeSelector = findViewById<RadioGroup>(R.id.kb_mode_selector)
        setupModeSelector(modeSelector)

        keyFeedbackHelper.readPrefs()

        // 挿入位置を示すインジケーターの初期化
        insertionIndicator = View(this).apply {
            setBackgroundColor(0x6633B5E5) // 半透明の青色で挿入箇所を強調
        }

        deleteZone.setOnDragListener { _, event ->
            if (event.action == DragEvent.ACTION_DROP) {
                val draggedView = event.localState as? View
                val oldRowLayout = draggedView?.parent as? ViewGroup
                if (oldRowLayout != null && oldRowLayout.parent === previewContainer) {
                    val oldR = previewContainer.indexOfChild(oldRowLayout)
                    val oldC = getCleanChildIndex(oldRowLayout, draggedView)
                    if (oldR in unifiedLayout.indices && oldC in unifiedLayout[oldR].indices) {
                        unifiedLayout[oldR].removeAt(oldC)
                        hasUnsavedChanges = true
                        renderCurrentMode()
                        updateUsedChars()
                        setupPalette()
                    }
                }
            }
            true
        }

        loadLayout()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.kb_customizer_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        android.R.id.home -> {
            confirmExitIfUnsaved()
            true
        }

        R.id.kb_action_save -> {
            saveLayout()
            true
        }

        R.id.kb_action_backup -> {
            val layoutName = KeyboardLayoutManager.layoutConfig.normalizeLayoutName(targetPrefKey)
            val fileName = when (layoutName) {
                "tablet" -> "${exportFilePrefix}_tablet_layout.json"
                "builtin" -> "${exportFilePrefix}_builtin_layout.json"
                else -> "${exportFilePrefix}_qwerty_layout.json"
            }
            backupLauncher.launch(fileName)
            true
        }

        R.id.kb_action_restore -> {
            restoreLauncher.launch(arrayOf("application/json", "text/plain"))
            true
        }

        R.id.kb_action_reset -> {
            resetToDefault()
            true
        }

        else -> super.onOptionsItemSelected(item)
    }

    private fun getLayerCount(): Int {
        var maxLayer = 0
        for (row in unifiedLayout) {
            for (spec in row) {
                val keys = spec.modesText.keys + spec.modesType.keys + spec.modesIcon.keys + spec.modesIconName.keys
                if (keys.isNotEmpty()) {
                    val m = keys.maxOrNull() ?: 0
                    if (m > maxLayer) maxLayer = m
                }
            }
        }
        val layoutName = KeyboardLayoutManager.layoutConfig.normalizeLayoutName(targetPrefKey)
        val defaultCount = when {
            layoutName == "builtin" -> 1
            layoutName == "tablet" -> 2
            KeyboardLayoutManager.hasSymbolMode(targetPrefKey) -> 3
            else -> 2
        }
        return maxOf(defaultCount, layerNames.size, maxLayer + 1)
    }

    private fun getLayerDisplayName(layerIndex: Int): String {
        return layerNames.getOrNull(layerIndex)?.takeIf { it.isNotEmpty() } ?: "L$layerIndex"
    }

    private fun setupModeSelector(modeSelector: RadioGroup) {
        modeSelector.removeAllViews()
        val count = getLayerCount()
        if (count <= 1) {
            modeSelector.visibility = View.GONE
            currentLayer = 0
            return
        }

        modeSelector.visibility = View.VISIBLE
        for (i in 0 until count) {
            val radioButton = RadioButton(this).apply {
                id = View.generateViewId()
                text = getLayerDisplayName(i)
                tag = i
                setPadding(16, 0, 16, 0)
            }
            modeSelector.addView(radioButton)
            if (i == currentLayer) {
                radioButton.isChecked = true
            }
        }

        modeSelector.setOnCheckedChangeListener { group, checkedId ->
            val checkedRb = group.findViewById<RadioButton>(checkedId)
            val layerIndex = checkedRb?.tag as? Int ?: 0
            currentLayer = layerIndex

            renderCurrentMode()
            updateUsedChars()
            setupPalette()
        }
    }

    private fun updateUsedChars() {
        usedChars.clear()
        val count = getLayerCount()
        for (row in unifiedLayout) {
            for (spec in row) {
                for (layer in 0 until count) {
                    val label = spec.getText(layer)
                    if (label.isNotEmpty()) {
                        usedChars.add(label)
                    }
                }
            }
        }
    }

    private fun loadLayout() {
        val layoutName = KeyboardLayoutManager.layoutConfig.normalizeLayoutName(targetPrefKey)
        val loaded = KeyboardLayoutManager.loadUnifiedLayout(this, layoutName)
        unifiedLayout = loaded.map { it.toMutableList() }.toMutableList()
        layerNames = KeyboardLayoutManager.loadLayerNames(this, layoutName)
        val modeSelector = findViewById<RadioGroup>(R.id.kb_mode_selector)
        setupModeSelector(modeSelector)
        renderCurrentMode()
        updateUsedChars()
        setupPalette()
    }

    private fun renderCurrentMode() {
        previewContainer.removeAllViews()

        if (unifiedLayout.isEmpty()) {
            unifiedLayout.add(mutableListOf())
        }

        for ((r, rowSpecs) in unifiedLayout.withIndex()) {
            val rowLayout = createRowLayout()
            if (rowSpecs.isEmpty()) {
                val tv = TextView(this).apply {
                    text = "ここへキーをドラッグして追加"
                    setTextColor(Color.LTGRAY)
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    tag = "placeholder"
                }
                rowLayout.addView(tv)
            } else {
                for ((c, spec) in rowSpecs.withIndex()) {
                    rowLayout.addView(createKeyViewForSpec(spec, currentLayer, r, c))
                }
            }
            previewContainer.addView(rowLayout)
        }
    }

    private fun createRowLayout(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            resources.getDimension(R.dimen.kb_button_height).toInt()
        )
        setOnDragListener(RowDragListener())
    }

    private fun calculatePaletteItemWidth(): Int {
        val density = resources.displayMetrics.density
        val screenWidth = resources.displayMetrics.widthPixels
        val totalPadding = (24 * density).toInt()
        val scrollbarWidth = (4 * density).toInt()
        return (screenWidth - totalPadding - scrollbarWidth) / 10
    }

    private fun createKeyViewForSpec(spec: KeySpec, layerIndex: Int, r: Int, c: Int): View {
        val model = KeyPresentationResolver.resolve(spec, layerIndex, context = this)
        val config = KeyConfig(label = model.rawText, weight = spec.weight, code = model.code)

        val view: View = if (model.isGap) {
            TextView(this).apply {
                this.text = "Gap"
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                layoutParams = LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, spec.weight
                )
                setBackgroundColor(Color.LTGRAY)
                setTextColor(Color.GRAY)
                alpha = 0.6f
            }
        } else {
            KeyViewFactory.createKeyButton(this, model, tag = config).apply {
                minWidth = 0
                minimumWidth = 0
                layoutParams = LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, spec.weight
                )
            }
        }

        view.tag = config

        view.setOnClickListener { v ->
            keyFeedbackHelper.performFeedback(v, KeyFeedbackHelper.FeedbackType.STANDARD)
            showKeyEditDialog(r, c)
        }

        view.setOnLongClickListener { v ->
            keyFeedbackHelper.performFeedback(v, KeyFeedbackHelper.FeedbackType.LONG_PRESS)
            val item = ClipData.Item(config.toString())
            val dragData = ClipData(
                config.toString(),
                arrayOf(ClipDescription.MIMETYPE_TEXT_PLAIN),
                item
            )
            v.startDragAndDrop(dragData, View.DragShadowBuilder(view), v, 0)
            v.visibility = View.INVISIBLE
            true
        }

        return view
    }

    private fun createPaletteKeyView(config: KeyConfig): View {
        val paletteItemWidth = calculatePaletteItemWidth()
        val paletteMargin = 0
        val buttonHeight = resources.getDimension(R.dimen.kb_button_height).toInt()

        val model = KeyPresentationResolver.resolve(config)
        val view: View = if (model.isGap) {
            TextView(this).apply {
                this.text = "Gap"
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                layoutParams = FlexboxLayout.LayoutParams(paletteItemWidth, buttonHeight).apply {
                    setMargins(paletteMargin, paletteMargin, paletteMargin, paletteMargin)
                }
                setBackgroundColor(Color.DKGRAY)
                setTextColor(Color.WHITE)
            }
        } else {
            KeyViewFactory.createKeyButton(this, model, tag = config).apply {
                alpha = 1.0f
                setTextColor(if (config.label in usedChars) Color.WHITE else Color.GRAY)
                layoutParams = FlexboxLayout.LayoutParams(paletteItemWidth, buttonHeight).apply {
                    setMargins(paletteMargin, paletteMargin, paletteMargin, paletteMargin)
                }
            }
        }

        view.tag = config

        view.setOnLongClickListener { v ->
            keyFeedbackHelper.performFeedback(v, KeyFeedbackHelper.FeedbackType.LONG_PRESS)
            val item = ClipData.Item(config.toString())
            val dragData = ClipData(
                config.toString(),
                arrayOf(ClipDescription.MIMETYPE_TEXT_PLAIN),
                item
            )
            v.startDragAndDrop(dragData, View.DragShadowBuilder(view), v, 0)
            true
        }

        return view
    }

    private fun showKeyEditDialog(r: Int, c: Int) {
        if (r !in unifiedLayout.indices || c !in unifiedLayout[r].indices) return
        val spec = unifiedLayout[r][c]

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 20, 40, 20)
        }

        val isGap = spec.getType(currentLayer) == KeyType.GAP || spec.getText(currentLayer) == "GAP"
        val currentText = spec.getText(currentLayer)
        val currentCode = KeyConfigActionMapper.mapKeyTypeToCode(spec.getType(currentLayer))

        val currentConfig = KeyConfig(label = currentText, weight = spec.weight, code = currentCode)

        val configProvider = if (!isGap) {
            createFunctionalField(layout, currentConfig)
        } else {
            null
        }

        val editWeight = createField(layout, "ウェイト (1.0標準)", spec.weight.toString()).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }

        val displayName = getLayerDisplayName(currentLayer)
        MaterialAlertDialogBuilder(this)
            .setTitle(if (isGap) "GAPの調整" else "キーの編集 ($displayName)")
            .setView(layout)
            .setPositiveButton("OK") { _, _ ->
                try {
                    if (!isGap) {
                        configProvider?.applyTo(currentConfig)
                    }
                    val weight = editWeight.text.toString().toFloatOrNull() ?: spec.weight
                    val newText = currentConfig.label
                    val newType = KeyConfigActionMapper.mapCodeToKeyType(currentConfig.code)
                    val safeWeight = if (weight > 0) weight else spec.weight

                    val updatedSpec = if (currentLayer == 0) {
                        val followShift = spec.shiftText.isEmpty() || spec.shiftText == spec.normalText || spec.shiftText == spec.normalText.uppercase()
                        val followSymbol = spec.symbolText.isEmpty() || spec.symbolText == spec.normalText
                        val shiftText = if (followShift) (if (newText.length == 1 && newText[0].isLowerCase()) newText.uppercase() else newText) else spec.shiftText
                        val shiftType = if (spec.shiftType == spec.normalType) newType else spec.shiftType
                        val symbolText = if (followSymbol) newText else spec.symbolText
                        val symbolType = if (spec.symbolType == spec.normalType) newType else spec.symbolType

                        val modesText = spec.modesText.toMutableMap().apply {
                            put(0, newText)
                            if (followShift && containsKey(1)) put(1, shiftText)
                            if (followSymbol && containsKey(2)) put(2, symbolText)
                        }
                        val modesType = spec.modesType.toMutableMap().apply {
                            put(0, newType)
                            if (spec.shiftType == spec.normalType && containsKey(1)) put(1, shiftType)
                            if (spec.symbolType == spec.normalType && containsKey(2)) put(2, symbolType)
                        }

                        spec.copy(
                            normalText = newText,
                            normalType = newType,
                            shiftText = shiftText,
                            shiftType = shiftType,
                            symbolText = symbolText,
                            symbolType = symbolType,
                            ctrlText = newText,
                            ctrlType = newType,
                            modesText = modesText,
                            modesType = modesType,
                            weight = safeWeight
                        )
                    } else {
                        spec.withLayerValue(currentLayer, newText, newType).copy(weight = safeWeight)
                    }

                    unifiedLayout[r][c] = updatedSpec
                    renderCurrentMode()
                    updateUsedChars()
                    setupPalette()
                } catch (_: Exception) {}
            }
            .setNegativeButton("キャンセル", null)
            .create()
            .apply {
                window?.setWindowAnimations(0)
                show()
            }
    }

    private fun interface KeyConfigProvider {
        fun applyTo(config: KeyConfig)
    }

    private fun createFunctionalField(container: LinearLayout, config: KeyConfig): KeyConfigProvider {
        container.addView(
            TextView(this).apply {
                text = "入力文字 / 機能"
                textSize = 12f
                setPadding(0, 16, 0, 0)
            }
        )

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        val funcLabels = arrayOf(
            "(文字入力)", "Shift", "Enter", "Backspace", "Space", "@!?",
            "Ctrl", "Tab", "Esc", "左移動", "右移動", "上移動", "下移動", "abc", "設定"
        )
        val funcCodes = intArrayOf(
            KeyConfig.CODE_NONE, KeyConfig.CODE_SHIFT, KeyConfig.CODE_ENTER,
            KeyConfig.CODE_BACKSPACE, KeyConfig.CODE_SPACE, KeyConfig.CODE_SYM,
            KeyConfig.CODE_CTRL, KeyConfig.CODE_TAB, KeyConfig.CODE_ESC,
            KeyConfig.CODE_LEFT, KeyConfig.CODE_RIGHT, KeyConfig.CODE_UP,
            KeyConfig.CODE_DOWN, KeyConfig.CODE_ABC, KeyConfig.CODE_SETTINGS
        )

        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, funcLabels).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }

        val etLabel = EditText(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f)
            hint = "表示ラベル"
            setText(config.label)
        }

        val selected = if (config.code != KeyConfig.CODE_NONE) {
            funcCodes.indexOf(config.code).coerceAtLeast(0)
        } else {
            0
        }

        val spinner = Spinner(this).apply {
            this.adapter = adapter
            setSelection(selected)
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                private var isInitial = true

                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    if (isInitial) {
                        isInitial = false
                        return
                    }
                    val code = funcCodes[position]
                    if (code != KeyConfig.CODE_NONE) {
                        val defaultLabel = KeyConfig.getDefaultLabel(code)
                        if (defaultLabel.isNotEmpty()) {
                            etLabel.setText(defaultLabel)
                        }
                    }
                }

                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }
        }

        row.addView(spinner)
        row.addView(etLabel)
        container.addView(row)

        return KeyConfigProvider { cfg ->
            cfg.code = funcCodes[spinner.selectedItemPosition]
            cfg.label = etLabel.text.toString()
        }
    }

    private fun createField(container: LinearLayout, label: String, value: String): EditText {
        container.addView(
            TextView(this).apply {
                text = label
                textSize = 12f
            }
        )
        return EditText(this).apply {
            setText(value)
        }.also { container.addView(it) }
    }

    private fun updatePaletteVisibility(position: Int) {
        paletteSpecial.visibility = if (position == 0) View.VISIBLE else View.GONE
        paletteAlpha.visibility = if (position == 1) View.VISIBLE else View.GONE
        paletteOther.visibility = if (position == 2) View.VISIBLE else View.GONE
    }

    /**
     * パレット（キーのストック）を構築します。
     * 設定対象（QWERTY か記号バーか）に応じて、タブの表示やパレットの内容を動的に切り替えます。
     */
    private fun setupPalette() {
        paletteSpecial.removeAllViews()
        paletteAlpha.removeAllViews()
        paletteOther.removeAllViews()

        paletteTabs.visibility = View.VISIBLE
        populatePalette(paletteSpecial, KeyboardLayoutManager.getSpecialKeysPalette(targetPrefKey))
        populatePalette(paletteAlpha, KeyboardLayoutManager.getAlphaKeysPalette())
        populatePalette(paletteOther, KeyboardLayoutManager.getSymbolKeysPalette(targetPrefKey))
        updatePaletteVisibility(paletteTabs.selectedTabPosition)
    }

    private fun populatePalette(palette: FlexboxLayout, keys: List<KeyConfig>) {
        for (config in keys) {
            palette.addView(createPaletteKeyView(config))
        }
        fillPaletteDummies(palette, keys.size)
    }

    /**
     * パレットの各行が中途半端な数で終わった際、左寄せを維持するために不可視のダミービューを挿入します。
     */
    private fun fillPaletteDummies(palette: FlexboxLayout, currentCount: Int) {
        val remainder = currentCount % 10
        if (remainder == 0) return

        val paletteItemWidth = calculatePaletteItemWidth()
        val buttonHeight = resources.getDimension(R.dimen.kb_button_height).toInt()

        repeat(10 - remainder) {
            palette.addView(
                View(this).apply {
                    layoutParams = FlexboxLayout.LayoutParams(paletteItemWidth, buttonHeight)
                    visibility = View.INVISIBLE
                }
            )
        }
    }

    private fun confirmExitIfUnsaved() {
        if (!hasUnsavedChanges) {
            finish()
            return
        }
        MaterialAlertDialogBuilder(this)
            .setTitle("未保存の変更")
            .setMessage("キー配置に変更が加えられています。保存せずに終了しますか？")
            .setPositiveButton("破棄して閉じる") { _, _ ->
                finish()
            }
            .setNeutralButton("保存して閉じる") { _, _ ->
                saveLayout()
                finish()
            }
            .setNegativeButton("キャンセル", null)
            .create()
            .apply {
                window?.setWindowAnimations(0)
                show()
            }
    }

    /**
     * 編集したキーボードレイアウトを内部ストレージへ保存します。
     */
    private fun saveLayout() {
        val layoutName = KeyboardLayoutManager.layoutConfig.normalizeLayoutName(targetPrefKey)
        KeyboardLayoutManager.saveUnifiedLayout(this, layoutName, unifiedLayout, layerNames)

        PreferenceManager.getDefaultSharedPreferences(this).edit()
            .putLong(KeyboardLayoutManager.PREF_LAYOUT_UPDATED, System.currentTimeMillis())
            .apply()

        hasUnsavedChanges = false
        Toast.makeText(this, "配置を保存しました", Toast.LENGTH_SHORT).show()
    }

    /**
     * レイアウトを標準のデフォルト状態にリセットします。
     */
    private fun resetToDefault() {
        MaterialAlertDialogBuilder(this)
            .setTitle("レイアウトの初期化")
            .setMessage("このキーボードレイアウトの配置を初期状態に戻しますか？")
            .setPositiveButton("初期化") { _, _ ->
                // Undo用に直前状態を深層コピー保持
                previousLayoutState = unifiedLayout.map { row -> row.map { it.copy() }.toList() }

                KeyboardLayoutManager.clearLayout(this, targetPrefKey)
                loadLayout()
                hasUnsavedChanges = true

                PreferenceManager.getDefaultSharedPreferences(this).edit()
                    .putLong(KeyboardLayoutManager.PREF_LAYOUT_UPDATED, System.currentTimeMillis())
                    .apply()

                val rootLayout = findViewById<View>(android.R.id.content)
                Snackbar.make(
                    rootLayout,
                    "レイアウトを初期化しました",
                    Snackbar.LENGTH_LONG
                ).setAction("元に戻す") {
                    previousLayoutState?.let { backup ->
                        unifiedLayout = backup.map { row -> row.toMutableList() }.toMutableList()
                        renderCurrentMode()
                        updateUsedChars()
                        setupPalette()
                        Toast.makeText(this, "初期化を取り消しました", Toast.LENGTH_SHORT).show()
                    }
                }.show()
            }
            .setNegativeButton("キャンセル", null)
            .create()
            .apply {
                window?.setWindowAnimations(0)
                show()
            }
    }

    /**
     * キーボードレイアウトを JSON ファイルにバックアップします。
     */
    private fun backupLayout(uri: Uri?) {
        if (uri == null) return
        try {
            contentResolver.openOutputStream(uri, "wt")?.use { os ->
                saveLayout()
                val layoutName = KeyboardLayoutManager.layoutConfig.normalizeLayoutName(targetPrefKey)
                val jsonString = KeyboardLayoutParser.toJson(layoutName.uppercase(), unifiedLayout, layerNames)
                os.write(jsonString.toByteArray(Charsets.UTF_8))
                Toast.makeText(this, "配置をバックアップしました", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(this, "バックアップに失敗しました: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    /**
     * JSON ファイルからキーボードレイアウトを復元します。
     */
    private fun restoreLayout(uri: Uri?) {
        if (uri == null) return
        try {
            contentResolver.openInputStream(uri)?.use { inputStream ->
                BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).use { reader ->
                    val jsonString = reader.readText()
                    val parsed = KeyboardLayoutParser.parse(this, jsonString)
                    if (parsed.isNotEmpty()) {
                        unifiedLayout = parsed.map { it.toMutableList() }.toMutableList()
                        val restoredLayerNames = KeyboardLayoutParser.parseLayerNames(jsonString)
                        if (restoredLayerNames.isNotEmpty()) {
                            layerNames = restoredLayerNames
                        }
                        val layoutName = KeyboardLayoutManager.layoutConfig.normalizeLayoutName(targetPrefKey)
                        KeyboardLayoutManager.saveUnifiedLayout(this, layoutName, unifiedLayout, layerNames)
                        val modeSelector = findViewById<RadioGroup>(R.id.kb_mode_selector)
                        setupModeSelector(modeSelector)
                        renderCurrentMode()
                        updateUsedChars()
                        setupPalette()
                        PreferenceManager.getDefaultSharedPreferences(this).edit()
                            .putLong(KeyboardLayoutManager.PREF_LAYOUT_UPDATED, System.currentTimeMillis())
                            .apply()
                        Toast.makeText(this, "配置を復元しました", Toast.LENGTH_LONG).show()
                    } else {
                        Toast.makeText(this, "復元可能なレイアウトが見つかりませんでした", Toast.LENGTH_LONG).show()
                    }
                }
            }
        } catch (e: Exception) {
            Toast.makeText(this, "復元に失敗しました: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun createUnifiedKeySpecFromConfig(config: KeyConfig): KeySpec {
        val normalText = config.label
        val normalType = KeyConfigActionMapper.mapCodeToKeyType(config.code)

        val shiftText = if (normalText.length == 1 && normalText[0].isLowerCase()) {
            normalText.uppercase()
        } else {
            normalText
        }
        val symbolText = normalText

        return KeySpec(
            normalText = normalText,
            shiftText = shiftText,
            symbolText = symbolText,
            ctrlText = normalText,
            normalType = normalType,
            shiftType = normalType,
            symbolType = normalType,
            ctrlType = normalType,
            weight = config.weight
        )
    }

    private fun getCleanChildIndex(container: ViewGroup, target: View): Int {
        var index = 0
        for (i in 0 until container.childCount) {
            val child = container.getChildAt(i)
            if (child === insertionIndicator || child.tag == "placeholder") continue
            if (child === target) return index
            index++
        }
        return -1
    }

    /**
     * ドラッグ＆ドロップによるキー配置変更・挿入位置のリアルタイムプレビューを制御するリスナーです。
     */
    private inner class RowDragListener : View.OnDragListener {
        override fun onDrag(v: View, event: DragEvent): Boolean {
            val owner = v as ViewGroup
            when (event.action) {
                DragEvent.ACTION_DRAG_STARTED -> {
                    isDragging = true
                    val dragged = event.localState as? View
                    if (dragged != null && dragged.width > 0) {
                        insertionIndicator.layoutParams = LinearLayout.LayoutParams(
                            dragged.width,
                            resources.getDimension(R.dimen.kb_button_height).toInt()
                        )
                    }
                    return true
                }

                DragEvent.ACTION_DRAG_ENTERED -> {
                    owner.setBackgroundColor(0x1A33B5E5) // ドロップ対象行のリアルタイムハイライトプレビュー
                    return true
                }

                DragEvent.ACTION_DRAG_LOCATION -> {
                    val cleanIndex = calculateDropIndex(owner, event.x)
                    owner.findViewWithTag<View>("placeholder")?.visibility = View.GONE
                    val viewIndex = getChildViewIndexFromCleanIndex(owner, cleanIndex)
                    if (insertionIndicator.parent !== owner || owner.indexOfChild(insertionIndicator) != viewIndex) {
                        (insertionIndicator.parent as? ViewGroup)?.removeView(insertionIndicator)
                        owner.addView(insertionIndicator, viewIndex.coerceIn(0, owner.childCount))
                    }
                }

                DragEvent.ACTION_DRAG_EXITED -> {
                    owner.setBackgroundColor(Color.TRANSPARENT)
                    if (insertionIndicator.parent === owner) {
                        owner.removeView(insertionIndicator)
                    }
                    owner.findViewWithTag<View>("placeholder")?.visibility = View.VISIBLE
                }

                DragEvent.ACTION_DROP -> {
                    owner.setBackgroundColor(Color.TRANSPARENT)
                    (insertionIndicator.parent as? ViewGroup)?.removeView(insertionIndicator)
                    val draggedView = event.localState as? View
                    val newR = previewContainer.indexOfChild(owner)
                    if (newR == -1) return true

                    val oldRowLayout = draggedView?.parent as? ViewGroup
                    val isFromKeyboard = (oldRowLayout != null && oldRowLayout.parent === previewContainer)
                    val dropIndex = calculateDropIndex(owner, event.x)

                    if (isFromKeyboard) {
                        val oldR = previewContainer.indexOfChild(oldRowLayout)
                        val oldC = getCleanChildIndex(oldRowLayout, draggedView)
                        if (oldR in unifiedLayout.indices && oldC in unifiedLayout[oldR].indices) {
                            val spec = unifiedLayout[oldR].removeAt(oldC)
                            var targetIndex = dropIndex
                            if (oldR == newR && oldC < targetIndex) {
                                targetIndex--
                            }
                            val safeIndex = targetIndex.coerceIn(0, unifiedLayout[newR].size)
                            unifiedLayout[newR].add(safeIndex, spec)
                        }
                    } else {
                        val keyData = event.clipData.getItemAt(0).text.toString()
                        val config = KeyConfig.fromString(keyData)
                        val newSpec = createUnifiedKeySpecFromConfig(config)
                        val safeIndex = dropIndex.coerceIn(0, unifiedLayout[newR].size)
                        unifiedLayout[newR].add(safeIndex, newSpec)
                    }

                    hasUnsavedChanges = true
                    renderCurrentMode()
                    updateUsedChars()
                    setupPalette()
                }

                DragEvent.ACTION_DRAG_ENDED -> {
                    isDragging = false
                    owner.setBackgroundColor(Color.TRANSPARENT)
                    if (insertionIndicator.parent === owner) {
                        owner.removeView(insertionIndicator)
                    }
                    owner.findViewWithTag<View>("placeholder")?.visibility = View.VISIBLE
                    (event.localState as? View)?.visibility = View.VISIBLE
                }
            }
            return true
        }

        private fun getChildViewIndexFromCleanIndex(container: ViewGroup, cleanIndex: Int): Int {
            var currentClean = 0
            for (i in 0 until container.childCount) {
                val child = container.getChildAt(i)
                if (child === insertionIndicator || child.tag == "placeholder") continue
                if (currentClean == cleanIndex) return i
                currentClean++
            }
            return container.childCount
        }

        private fun calculateDropIndex(container: ViewGroup, x: Float): Int {
            var totalWeight = 0f
            val weights = mutableListOf<Float>()
            for (i in 0 until container.childCount) {
                val child = container.getChildAt(i)
                if (child === insertionIndicator || child.tag == "placeholder") continue
                val cfg = child.tag as? KeyConfig
                val w = cfg?.weight ?: 1.0f
                weights.add(w)
                totalWeight += w
            }

            if (totalWeight <= 0f) return 0

            val containerWidth = container.width.toFloat()
            if (containerWidth <= 0f) return 0

            val indicatorWidth = insertionIndicator.layoutParams?.width ?: 0
            val availableWidth = if (insertionIndicator.parent === container) {
                containerWidth - indicatorWidth
            } else {
                containerWidth
            }

            var accumulatedWeight = 0f
            weights.forEachIndexed { i, w ->
                val thresholdX = ((accumulatedWeight + w / 2f) / totalWeight) * availableWidth
                if (x < thresholdX) return i
                accumulatedWeight += w
            }
            return weights.size
        }
    }

    private fun updateGestureExclusion() {
        if (previewContainer.width > 0 && previewContainer.height > 0) {
            val maxExclusionHeight = (200 * resources.displayMetrics.density).toInt()
            val exclusionHeight = previewContainer.height.coerceAtMost(maxExclusionHeight)
            // キーボード編集エリア全体の縦幅（最大200dpまで）の左右端（幅全体）をジェスチャー除外領域として指定
            val rect = Rect(0, 0, previewContainer.width, exclusionHeight)
            ViewCompat.setSystemGestureExclusionRects(previewContainer, listOf(rect))
        }
    }

    override fun finish() {
        super.finish()
        if (android.os.Build.VERSION.SDK_INT >= 34) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    companion object {
        const val EXTRA_PREF_KEY = "pref_key"
        const val EXTRA_TITLE = "title"

        /** レイアウトバックアップ時のデフォルトファイル名プレフィックス */
        var exportFilePrefix: String = "keyboard"
    }
}
