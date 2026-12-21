package io.github.kachaya.keyboard

import android.view.KeyEvent
import org.junit.Assert.assertEquals
import org.junit.Test

class HardwareKeyboardHandlerTest {

    @Test
    fun testShortcutResolution() {
        val handler = HardwareKeyboardHandler()
        handler.reloadShortcuts(null)

        // actionId -> InputEvent の解決ロジックを直接検証
        assertEquals(
            InputEvent.Command(InputEvent.CommandType.COMMIT_HIRAGANA),
            handler.resolveShortcutInputEvent(KeyEvent.KEYCODE_Y, "hiragana")
        )

        assertEquals(
            InputEvent.Command(InputEvent.CommandType.CLAUSE_EXTEND),
            handler.resolveShortcutInputEvent(KeyEvent.KEYCODE_K, "clause_extend")
        )

        assertEquals(
            InputEvent.Command(InputEvent.CommandType.PREV_CLAUSE),
            handler.resolveShortcutInputEvent(KeyEvent.KEYCODE_B, "clause_prev")
        )

        assertEquals(
            InputEvent.ControlKey(KeyEvent.KEYCODE_A),
            handler.resolveShortcutInputEvent(KeyEvent.KEYCODE_A, "select_all")
        )
    }
}
