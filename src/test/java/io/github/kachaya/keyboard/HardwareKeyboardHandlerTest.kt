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
            InputEvent.FunctionalKey(KeyEvent.KEYCODE_DPAD_LEFT),
            handler.resolveShortcutInputEvent(KeyEvent.KEYCODE_B, "cursor_left")
        )

        assertEquals(
            InputEvent.Command(InputEvent.CommandType.SELECT_ALL),
            handler.resolveShortcutInputEvent(KeyEvent.KEYCODE_A, "select_all")
        )
    }

    @Test
    fun testGetCharFromKeyCode() {
        assertEquals("a", HardwareKeyboardHandler.getCharFromKeyCode(KeyEvent.KEYCODE_A))
        assertEquals("z", HardwareKeyboardHandler.getCharFromKeyCode(KeyEvent.KEYCODE_Z))
        assertEquals("[", HardwareKeyboardHandler.getCharFromKeyCode(KeyEvent.KEYCODE_LEFT_BRACKET))
        assertEquals("]", HardwareKeyboardHandler.getCharFromKeyCode(KeyEvent.KEYCODE_RIGHT_BRACKET))
        assertEquals("/", HardwareKeyboardHandler.getCharFromKeyCode(KeyEvent.KEYCODE_SLASH))
        assertEquals(null, HardwareKeyboardHandler.getCharFromKeyCode(KeyEvent.KEYCODE_ENTER))
    }
}
