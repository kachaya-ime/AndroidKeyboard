# Android Keyboard Submodule (`:keyboard`)

IME 構築および動作確認のための再利用可能なキーボード UI / 候補表示ライブラリです。

## 主な機能
- **ソフトウェアキーボード**: QWERTY, Tablet, Niko 12キー, Stroke (手書き), Symbol, Emoji
- **3ペイン構造**: 左右操作パネル ＋ 中央メイン入力ビュー (片手寄せモード対応)
- **入力フィードバック**: 触覚（バイブレーション） ＆ 音響（キータップ効果音）の一元管理 (`KeyFeedbackHelper`)
- **フローティング表示**: カーソル追従フローティング候補表示 ＆ モード通知ツールチップ (`FloatingTooltipOverlay`)

---

## 使い方・注意事項

### カーソル／カレット位置の同期と `onUpdateCursorAnchorInfo`

`keyboard` モジュールのツールチップ（`FloatingTooltipOverlay`）やフローティング候補表示（`FloatingCandidateOverlay`）を文字入力エリアのカレット（カーソル）位置に正しく追従・表示させるためには、ホスト IME サービス (`InputMethodService`) 側で OS からのカレット位置通知を受け取り、`InputView` に伝達する必要があります。
また、物理キーボード接続時にも IME ツールバー等の `InputView` を常に画面上に維持して表示位置計算を正常に行うため、`onEvaluateInputViewShown()` で常に `true` を返します。

#### 1. 常に `InputView` を表示するための `onEvaluateInputViewShown` オーバーライド

物理キーボード（ハードウェアキーボード）接続時に OS のデフォルト評価によって `InputView` が非表示になるのを防止します。

```kotlin
override fun onEvaluateInputViewShown(): Boolean {
    return true
}
```

#### 2. `onStartInputView` での座標更新リクエスト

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

#### 3. `onUpdateCursorAnchorInfo` から `InputView` への伝達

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

#### 4. ツールチップ表示の呼び出し

IME サービス側でモード切り替え（例: かな / 英数 / ニコタッチ / Shift Lock）が発生した際、`inputView.showTooltip(...)` を呼ぶだけで、カレット位置に自動追従して指定のメッセージが表示されます。

```kotlin
// 例: モード切り替え時
inputView.showTooltip("かな")
inputView.showTooltip("英数")
```
