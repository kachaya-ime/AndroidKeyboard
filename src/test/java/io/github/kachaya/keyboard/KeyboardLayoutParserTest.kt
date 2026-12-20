package io.github.kachaya.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardLayoutParserTest {

    @Test
    fun parse_omittedS0StringWithS0Type_setsEmptyStringInModesTextMap() {
        val jsonString = """
            {
              "name": "TestLayout",
              "rows": [
                [
                  { "s0Type": "BACKSPACE", "repeatable": true },
                  { "s0": "あ", "s0Type": "CHARACTER" }
                ]
              ]
            }
        """.trimIndent()

        val layout = KeyboardLayoutParser.parse(jsonString = jsonString)

        assertEquals(1, layout.size)
        val row = layout[0]
        assertEquals(2, row.size)

        val backspaceKey = row[0]
        assertEquals("", backspaceKey.getText(0))
        assertEquals(KeyType.BACKSPACE, backspaceKey.getType(0))
        assertTrue(backspaceKey.repeatable)

        val textKey = row[1]
        assertEquals("あ", textKey.getText(0))
        assertEquals(KeyType.CHARACTER, textKey.getType(0))
    }

    @Test
    fun toJson_omitsEmptyS0TextWhenS0TypeIsPresent() {
        val jsonString = """
            {
              "name": "TestLayout",
              "rows": [
                [
                  { "s0": "", "s0Type": "ENTER", "weight": 1.5 }
                ]
              ]
            }
        """.trimIndent()

        val layout = KeyboardLayoutParser.parse(jsonString = jsonString)
        val jsonOutput = KeyboardLayoutParser.toJson("TestLayout", layout)

        assertTrue(jsonOutput.contains("\"s0Type\": \"ENTER\""))
        assertFalse(jsonOutput.contains("\"s0\": \"\""))
    }

    @Test
    fun parse_sModeTypes_correctlyMapsToSKeyTypes() {
        val jsonString = """
            {
              "name": "NikoTestLayout",
              "rows": [
                [
                  { "s0": "あ", "s0Type": "S1", "s1": "あ", "s1Type": "S0" },
                  { "s0": "か", "s0Type": "S2" },
                  { "s0": "わ", "s0Type": "S10" }
                ]
              ]
            }
        """.trimIndent()

        val layout = KeyboardLayoutParser.parse(jsonString = jsonString)

        assertEquals(1, layout.size)
        val row = layout[0]

        val aKey = row[0]
        assertEquals(KeyType.TO_S1, aKey.getType(0))
        assertEquals(KeyType.TO_S0, aKey.getType(1))

        val kaKey = row[1]
        assertEquals(KeyType.TO_S2, kaKey.getType(0))

        val waKey = row[2]
        assertEquals(KeyType.TO_S10, waKey.getType(0))
    }

    @Test
    fun parse_s11Mode_correctlyParsesS11TextAndType() {
        val jsonString = """
            {
              "name": "NikoTestLayout",
              "rows": [
                [
                  { "s0": "あ", "s0Type": "S1", "s11": "1", "s11Type": "CHARACTER" }
                ]
              ]
            }
        """.trimIndent()

        val layout = KeyboardLayoutParser.parse(jsonString = jsonString)

        assertEquals(1, layout.size)
        val row = layout[0]
        val key = row[0]

        assertEquals("1", key.getText(11))
        assertEquals(KeyType.CHARACTER, key.getType(11))
    }

    @Test
    fun parse_sModeIcons_correctlyParsesIconNameAndSerializesToJson() {
        val jsonString = """
            {
              "name": "IconTestLayout",
              "rows": [
                [
                  { "s0Icon": "kb_ic_emoji_emotions_24", "s0Type": "EMOJI", "s1Icon": "kb_backspace_24px" }
                ]
              ]
            }
        """.trimIndent()

        val layout = KeyboardLayoutParser.parse(jsonString = jsonString)

        assertEquals(1, layout.size)
        val row = layout[0]
        val key = row[0]

        assertEquals("kb_ic_emoji_emotions_24", key.getIconName(0))
        assertEquals("kb_backspace_24px", key.getIconName(1))

        val jsonOutput = KeyboardLayoutParser.toJson("IconTestLayout", layout)
        assertTrue(jsonOutput.contains("\"s0Icon\": \"kb_ic_emoji_emotions_24\""))
        assertTrue(jsonOutput.contains("\"s1Icon\": \"kb_backspace_24px\""))
    }
}
