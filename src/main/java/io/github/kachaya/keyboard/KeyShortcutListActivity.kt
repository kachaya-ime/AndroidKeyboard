package io.github.kachaya.keyboard

import android.os.Bundle
import android.view.MenuItem
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.preference.PreferenceManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * ユーザー定義キーショートカットの管理・編集アクティビティ
 */
class KeyShortcutListActivity : AppCompatActivity() {

    private val prefs by lazy { PreferenceManager.getDefaultSharedPreferences(this) }
    private var currentItems: List<KeyShortcutItem> = emptyList()

    private lateinit var tvShortcutCount: TextView
    private lateinit var btnResetDefaults: Button
    private lateinit var rvShortcutList: RecyclerView
    private lateinit var adapter: KeyShortcutAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.kb_activity_key_shortcut_list)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.setTitle("キーショートカットの設定")

        val mainLayout: View = findViewById(R.id.keyShortcutListMainLayout)
        val baseLeft = mainLayout.paddingLeft
        val baseTop = mainLayout.paddingTop
        val baseRight = mainLayout.paddingRight
        val baseBottom = mainLayout.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(mainLayout) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(
                baseLeft + systemBars.left,
                baseTop + systemBars.top,
                baseRight + systemBars.right,
                baseBottom + systemBars.bottom
            )
            insets
        }

        initViews()
        loadData()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) {
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private fun initViews() {
        tvShortcutCount = findViewById(R.id.tvShortcutCount)
        btnResetDefaults = findViewById(R.id.btnResetDefaults)
        rvShortcutList = findViewById(R.id.rvShortcutList)

        adapter = KeyShortcutAdapter(onItemClick = ::onShortcutItemClick)
        rvShortcutList.adapter = adapter

        btnResetDefaults.setOnClickListener { showResetConfirmDialog() }
    }

    // ---------------------------------------------------------------------------------------------
    // Region: Data Persistence & Interaction Handlers
    // ---------------------------------------------------------------------------------------------

    private fun loadData() {
        val json = prefs.getString("pref_key_shortcuts_json", null)
        currentItems = KeyShortcutItem.fromJsonString(json, this)
        adapter.submitList(currentItems)
        tvShortcutCount.text = "登録キー: 全${currentItems.size}件"
    }

    private fun saveItems(items: List<KeyShortcutItem>) {
        currentItems = items
        val json = KeyShortcutItem.toJsonString(items)
        prefs.edit {
            putString("pref_key_shortcuts_json", json)
        }
        loadData()
    }

    private fun onShortcutItemClick(item: KeyShortcutItem) {
        if (item.isReserved) {
            Toast.makeText(this, "標準のショートカットキーは変更できません", Toast.LENGTH_SHORT).show()
        } else {
            showActionSelectionDialog(item)
        }
    }

    private fun showActionSelectionDialog(target: KeyShortcutItem) {
        val actionIds = KeyShortcutItem.configurableActionIds
        val labels = actionIds.map { KeyShortcutItem.getActionLabel(it) }.toTypedArray()
        val initialIndex = actionIds.indexOf(target.actionId).coerceAtLeast(0)

        var selectedIndex = initialIndex

        MaterialAlertDialogBuilder(this)
            .setTitle("${target.displayKeyCombo} のアクション選択")
            .setSingleChoiceItems(labels, initialIndex) { _, which ->
                selectedIndex = which
            }
            .setPositiveButton("選択") { _, _ ->
                val newActionId = actionIds[selectedIndex]
                val updatedItems = currentItems.map { item ->
                    if (item.shortcutKey == target.shortcutKey) {
                        item.copy(actionId = newActionId)
                    } else {
                        item
                    }
                }
                saveItems(updatedItems)
                Toast.makeText(this, "${target.displayKeyCombo} のアクションを変更しました", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("キャンセル", null)
            .show()
    }

    private fun showResetConfirmDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle("初期値に戻す")
            .setMessage("すべてのキーショートカット設定をデフォルトの標準状態に戻しますか？")
            .setPositiveButton("復元") { _, _ ->
                saveItems(KeyShortcutItem.getDefaultList(this))
                Toast.makeText(this, "ショートカット設定を初期値に復元しました", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("キャンセル", null)
            .show()
    }
}
