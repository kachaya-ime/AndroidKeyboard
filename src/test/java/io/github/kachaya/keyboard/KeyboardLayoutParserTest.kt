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

    @Test
    fun settingsAction_roundTripsJsonMapsToLaunchSettingsAndResolvesIcon() {
        val jsonString = """
            {
              "name": "SettingsTestLayout",
              "rows": [
                [
                  { "normalType": "SETTINGS" }
                ]
              ]
            }
        """.trimIndent()

        val layout = KeyboardLayoutParser.parse(jsonString = jsonString)
        assertEquals(1, layout.size)
        val settingsKey = layout[0][0]
        assertEquals(KeyType.SETTINGS, settingsKey.normalType)

        val jsonOutput = KeyboardLayoutParser.toJson("SettingsTestLayout", layout)
        assertTrue(jsonOutput.contains("\"normalType\": \"SETTINGS\""))

        assertEquals("SETTINGS", KeyConfig.codeToString(KeyConfig.CODE_SETTINGS))
        assertEquals(KeyConfig.CODE_SETTINGS, KeyConfig.stringToCode("SETTINGS"))
        assertEquals(KeyConfig.CODE_SETTINGS, KeyConfigActionMapper.mapKeyTypeToCode(KeyType.SETTINGS))
        assertEquals(KeyType.SETTINGS, KeyConfigActionMapper.mapCodeToKeyType(KeyConfig.CODE_SETTINGS))

        val event = KeyConfigActionMapper.map(KeyConfig(KeyConfig.CODE_SETTINGS), null)
        assertEquals(InputEvent.Command(InputEvent.CommandType.LAUNCH_SETTINGS), event)

        assertEquals(R.drawable.kb_settings_24px, KeyIconResolver.getDrawableResId(KeyConfig.CODE_SETTINGS))
        assertEquals(R.drawable.kb_settings_24px, KeyIconResolver.getDrawableResId(KeyType.SETTINGS))
    }

    @Test
    fun clauseOperations_codeAndEventMapping() {
        assertEquals("CLAUSE_SHRINK", KeyConfig.codeToString(KeyConfig.CODE_CLAUSE_SHRINK))
        assertEquals(KeyConfig.CODE_CLAUSE_SHRINK, KeyConfig.stringToCode("CLAUSE_SHRINK"))
        assertEquals(
            InputEvent.Command(InputEvent.CommandType.CLAUSE_SHRINK),
            KeyConfigActionMapper.map(KeyConfig(KeyConfig.CODE_CLAUSE_SHRINK), null)
        )

        assertEquals("CLAUSE_EXTEND", KeyConfig.codeToString(KeyConfig.CODE_CLAUSE_EXTEND))
        assertEquals(KeyConfig.CODE_CLAUSE_EXTEND, KeyConfig.stringToCode("CLAUSE_EXTEND"))
        assertEquals(
            InputEvent.Command(InputEvent.CommandType.CLAUSE_EXTEND),
            KeyConfigActionMapper.map(KeyConfig(KeyConfig.CODE_CLAUSE_EXTEND), null)
        )

        assertEquals("PREV_CLAUSE", KeyConfig.codeToString(KeyConfig.CODE_PREV_CLAUSE))
        assertEquals("NEXT_CLAUSE", KeyConfig.codeToString(KeyConfig.CODE_NEXT_CLAUSE))
        assertEquals("PREV_CANDIDATE", KeyConfig.codeToString(KeyConfig.CODE_PREV_CANDIDATE))
        assertEquals("NEXT_CANDIDATE", KeyConfig.codeToString(KeyConfig.CODE_NEXT_CANDIDATE))
        assertEquals("COMMIT_CANDIDATE", KeyConfig.codeToString(KeyConfig.CODE_COMMIT_CANDIDATE))
    }

    @Test
    fun builtinLayout_parsesSingleRowWithS0AndS1() {
        val jsonString = """
            {
              "name": "Builtin",
              "rows": [
                [
                  { "s0": "esc", "s0Type": "ESC", "s1": "tab", "s1Type": "TAB" },
                  { "s0": "~", "s1": "`" }
                ]
              ]
            }
        """.trimIndent()

        val layout = KeyboardLayoutParser.parse(jsonString = jsonString)
        assertEquals(1, layout.size)
        val row = layout[0]
        assertEquals(2, row.size)

        val escTabKey = row[0]
        assertEquals("esc", escTabKey.getText(0))
        assertEquals(KeyType.ESC, escTabKey.getType(0))
        assertEquals("tab", escTabKey.getText(1))
        assertEquals(KeyType.TAB, escTabKey.getType(1))

        val tildeTildeKey = row[1]
        assertEquals("~", tildeTildeKey.getText(0))
        assertEquals("`", tildeTildeKey.getText(1))
    }
}

