# Android Keyboard Submodule (`:keyboard`)

IME 構築および動作確認のための再利用可能なキーボード UI / 候補表示 / 物理キーボードライブラリです。

## 主な機能
- **ソフトウェアキーボード**: QWERTY, Tablet, Niko 12キー, Stroke (手書き), Symbol, Emoji
- **3ペイン構造**: 左右操作パネル ＋ 中央メイン入力ビュー (片手寄せモード対応)
- **入力フィードバック**: 触覚（バイブレーション） ＆ 音響（キータップ効果音）の一元管理 (`KeyFeedbackHelper`)
- **フローティング表示**: カーソル追従フローティング候補表示 ＆ モード通知ツールチップ (`FloatingTooltipOverlay`)
- **物理キーボード & ショートカット抽象化**: SandS (`HardwareKeyboardHandler`), 物理キーバインド (`PhysicalKeyBinding`), アセットベースのデフォルトキーマップ定義 (`default_key_shortcuts.json`)
- **アクション定義の一本化 ＆ ラベルオーバーライド**: アクションEnum (`ShortcutAction`), アクションラベル代替登録 (`ShortcutActionRegistry`)
- **組み込みアクティビティ ＆ テーマ継承**: ショートカット設定 (`KeyShortcutListActivity`), レイアウトカスタマイザー (`KeyboardCustomizerActivity`)
- **非同期絵文字ピッカー**: 非同期パース ＆ 事前ウォームアップキャッシュ (`EmojiParser.parseAsync` / `preloadAsync`)

---

## 使い方・注意事項

### 1. キーショートカット設定とマルチIME対応 (`default_key_shortcuts.json`, `ShortcutActionRegistry`)

本ライブラリでは、物理キーボード等の `Ctrl + <キー>` ショートカット設定のデフォルト定義を `keyboard/src/main/assets/default_key_shortcuts.json` に保持しています。

#### JSON フォーマット
```json
[
  { "key": "a", "display": "Ctrl + A", "action": "select_all", "isReserved": true },
  { "key": "b", "display": "Ctrl + B", "action": "clause_prev", "isReserved": false },
  { "key": "k", "display": "Ctrl + K", "action": "clause_extend", "isReserved": false },
  { "key": "y", "display": "Ctrl + Y", "action": "hiragana", "isReserved": false }
]
```
* **`isReserved`**: `true` に設定されたキーは標準予約キーとして保護され、設定画面でのユーザー変更が不可（グレーアウト）となります。

#### マルチIME（AndroidSKK 等）でのカスタマイズ方法
別の IME アプリ（例: `AndroidSKK`）を作成する場合、`:keyboard` サブモジュールのソースコードを変更する必要はありません。
該当 IME アプリの `src/main/assets/default_key_shortcuts.json` にカスタマイズ版の JSON を配置するだけで、Android Gradle Plugin (AGP) のアセットオーバーライド機能により自動的にアプリ側の定義が優先されます。

> **※ 注意**: AGP のアセットオーバーライドは**ファイル単位（ファイル丸ごとの置換）**で動作します。そのため、別 IME アプリ側でカスタマイズ用 JSON を配置する際は、該当 IME における A〜Z の全キー定義テーブル（完全な配列）を記述してください。

例: `AndroidSKK` 用のカスタマイズ（`Ctrl + J` を SKK かなモード切り替えの変更不可キーにする場合）:
```json
[
  { "key": "a", "display": "Ctrl + A", "action": "select_all", "isReserved": true },
  ...
  { "key": "j", "display": "Ctrl + J", "action": "skk_kana_mode", "isReserved": true },
  { "key": "q", "display": "Ctrl + Q", "action": "skk_kanji_mode", "isReserved": true },
  ...
  { "key": "z", "display": "Ctrl + Z", "action": "undo", "isReserved": true }
]
```

#### ホスト IME 固有アクション表示ラベルのオーバーライド (`ShortcutActionRegistry`)
ホスト IME 固有のアクション（例: `skk_kana_mode` 等）を追加する場合や、特定のアクションの表示名を変えたい場合は、ホストアプリの初期化時に `ShortcutActionRegistry.customActionLabels` へマップを設定することで、設定画面の表示ラベルを自在にカスタマイズ可能です。

```kotlin
// 例: AndroidSKK 側でのアクション表示ラベル登録
ShortcutActionRegistry.customActionLabels = mapOf(
    "skk_kana_mode" to "SKKかなモード切り替え",
    "skk_kanji_mode" to "SKK見出し語漢字モード切り替え"
)
```

---

### 2. 組み込みアクティビティとテーマの自動継承 (`KeyShortcutListActivity`, `KeyboardCustomizerActivity`)

本ライブラリには、キーショートカット管理 (`KeyShortcutListActivity`) およびドラッグ＆ドロップキー配置編集 (`KeyboardCustomizerActivity`) のアクティビティが組み込まれています。

#### ホストアプリのテーマ自動継承
これらのアクティビティは `:keyboard` モジュールの `AndroidManifest.xml` 内で独自の `android:theme` を固定指定していません。
そのため、呼び出し元ホストアプリ（`JapaneseIME`, `AndroidSKK` 等）の `AndroidManifest.xml` 内の `<application android:theme="...">`（例: `@style/Theme.IME` や Material 3 テーマ）が**自動的に継承・適用**され、各 IME のデザインポリシーに自然になじむ設計となっています。

---

### 3. カーソル／カレット位置の同期と `onUpdateCursorAnchorInfo`

`keyboard` モジュールのツールチップ（`FloatingTooltipOverlay`）やフローティング候補表示（`FloatingCandidateOverlay`）を文字入力エリアのカレット（カーソル）位置に正しく追従・表示させるためには、ホスト IME サービス (`InputMethodService`) 側で OS からのカレット位置通知を受け取り、`InputView` に伝達する必要があります。
また、物理キーボード接続時にも IME ツールバー等の `InputView` を常に画面上に維持して表示位置計算を正常に行うため、`onEvaluateInputViewShown()` で常に `true` を返します。

#### ① 常に `InputView` を表示するための `onEvaluateInputViewShown` オーバーライド

物理キーボード（ハードウェアキーボード）接続時に OS のデフォルト評価によって `InputView` が非表示になるのを防止します。

```kotlin
override fun onEvaluateInputViewShown(): Boolean {
    return true
}
```

#### ② `onStartInputView` での座標更新リクエスト

入力開始時に `requestCursorUpdates` を呼び出し、OS に対してカレット位置のリアルタイム監視をリクエストします。

```kotlin
override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
    super.onStartInputView(info, restarting)
    inputView.readPrefs()
    inputView.doStartInputView(info ?: EditorInfo(), restarting)

    try {
        currentInputConnection?.requestCursorUpdates(
            InputConnection.CURSOR_UPDATE_IMMEDIATE or InputConnection.CURSOR_UPDATE_MONITOR
        )
    } catch (e: Exception) {
        Log.w(TAG, "Failed to request cursor updates", e)
    }
}
```

#### ③ `onUpdateCursorAnchorInfo` から `InputView` への伝達

`InputMethodService.onUpdateCursorAnchorInfo` をオーバーライドし、OS から渡された `CursorAnchorInfo` をそのまま `inputView.updateCursorAnchorInfo(...)` に渡します。

```kotlin
override fun onUpdateCursorAnchorInfo(cursorAnchorInfo: CursorAnchorInfo?) {
    super.onUpdateCursorAnchorInfo(cursorAnchorInfo)
    if (::inputView.isInitialized) {
        // CursorAnchorInfo から画面上の絶対座標を自動計算し、InputView のカレット位置情報を更新
        inputView.updateCursorAnchorInfo(cursorAnchorInfo)
    }
}
```

#### ④ ツールチップ表示の呼び出し

IME サービス側でモード切り替え（例: かな / 英数 / ニコタッチ / Shift Lock）が発生した際、`inputView.showTooltip(...)` を呼ぶだけで、カレット位置に自動追従して指定のメッセージが表示されます。

```kotlin
// 例: モード切り替え時
inputView.showTooltip("かな")
inputView.showTooltip("英数")
```
