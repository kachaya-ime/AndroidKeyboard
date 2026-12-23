package io.github.kachaya.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardLayoutParserTest {

    @Test
    fun parse_omittedL0StringWithL0Type_setsEmptyStringInModesTextMap() {
        val jsonString = """
            {
              "name": "TestLayout",
              "rows": [
                [
                  { "l0Type": "BACKSPACE", "repeatable": true },
                  { "l0": "あ", "l0Type": "CHARACTER" }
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
    fun toJson_omitsEmptyL0TextWhenL0TypeIsPresent() {
        val jsonString = """
            {
              "name": "TestLayout",
              "rows": [
                [
                  { "l0": "", "l0Type": "ENTER", "weight": 1.5 }
                ]
              ]
            }
        """.trimIndent()

        val layout = KeyboardLayoutParser.parse(jsonString = jsonString)
        val jsonOutput = KeyboardLayoutParser.toJson("TestLayout", layout)

        assertTrue(jsonOutput.contains("\"l0Type\": \"ENTER\""))
        assertFalse(jsonOutput.contains("\"l0\": \"\""))
    }

    @Test
    fun parse_lModeTypes_correctlyMapsToLKeyTypes() {
        val jsonString = """
            {
              "name": "NikoTestLayout",
              "rows": [
                [
                  { "l0": "あ", "l0Type": "L1", "l1": "あ", "l1Type": "L0" },
                  { "l0": "か", "l0Type": "L2" },
                  { "l0": "わ", "l0Type": "L10" }
                ]
              ]
            }
        """.trimIndent()

        val layout = KeyboardLayoutParser.parse(jsonString = jsonString)

        assertEquals(1, layout.size)
        val row = layout[0]

        val aKey = row[0]
        assertEquals(KeyType.TO_L1, aKey.getType(0))
        assertEquals(KeyType.TO_L0, aKey.getType(1))

        val kaKey = row[1]
        assertEquals(KeyType.TO_L2, kaKey.getType(0))

        val waKey = row[2]
        assertEquals(KeyType.TO_L10, waKey.getType(0))
    }

    @Test
    fun parse_l11Mode_correctlyParsesL11TextAndType() {
        val jsonString = """
            {
              "name": "NikoTestLayout",
              "rows": [
                [
                  { "l0": "あ", "l0Type": "L1", "l11": "1", "l11Type": "CHARACTER" }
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
    fun parse_lModeIcons_correctlyParsesIconNameAndSerializesToJson() {
        val jsonString = """
            {
              "name": "IconTestLayout",
              "rows": [
                [
                  { "l0Icon": "kb_ic_emoji_emotions_24", "l0Type": "EMOJI", "l1Icon": "kb_backspace_24px" }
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
        assertTrue(jsonOutput.contains("\"l0Icon\": \"kb_ic_emoji_emotions_24\""))
        assertTrue(jsonOutput.contains("\"l1Icon\": \"kb_backspace_24px\""))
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

    @Test
    fun builtinLayout_parsesL0AndL1Icons() {
        val jsonString = """
            {
              "name": "Builtin",
              "layers": ["通常", "拡張"],
              "rows": [
                [
                  {
                    "l0Type": "L1",
                    "l0Icon": "kb_cycle_24px",
                    "l1Type": "L0",
                    "l1Icon": "kb_cycle_24px"
                  }
                ]
              ]
            }
        """.trimIndent()

        val layout = KeyboardLayoutParser.parse(jsonString = jsonString)
        val cycleKey = layout[0][0]
        assertEquals(KeyType.TO_L1, cycleKey.getType(0))
        assertEquals("kb_cycle_24px", cycleKey.getIconName(0))
        assertEquals(KeyType.TO_L0, cycleKey.getType(1))
        assertEquals("kb_cycle_24px", cycleKey.getIconName(1))

        val code0 = KeyConfigActionMapper.mapKeyTypeToCode(cycleKey.getType(0))
        val resolvedResId = KeyIconResolver.getDrawableResId(code = code0, defaultResId = 12345)
        assertEquals(12345, resolvedResId)
    }

    @Test
    fun parseLayerNames_and_toJson_roundTrip() {
        val jsonString = """
            {
              "name": "Tablet",
              "layers": ["通常", "Shift"],
              "rows": [
                [
                  { "l0": "a", "l1": "A" }
                ]
              ]
            }
        """.trimIndent()

        val layers = KeyboardLayoutParser.parseLayerNames(jsonString)
        assertEquals(listOf("通常", "Shift"), layers)

        val layout = KeyboardLayoutParser.parse(jsonString = jsonString)
        val outputJson = KeyboardLayoutParser.toJson("Tablet", layout, layers)
        assertTrue(outputJson.contains("\"layers\": [\n    \"通常\",\n    \"Shift\"\n  ]"))

        val layersFromOutput = KeyboardLayoutParser.parseLayerNames(outputJson)
        assertEquals(listOf("通常", "Shift"), layersFromOutput)
    }

    @Test
    fun parse_ctrlKeyWithL0Type_correctlySetsNormalAndCtrlTypes() {
        val jsonString = """
            {
              "name": "QwertyTest",
              "rows": [
                [
                  { "l0": "ctrl", "l0Type": "CTRL" },
                  { "l0": "Ctrl", "l0Type": "CTRL" }
                ]
              ]
            }
        """.trimIndent()

        val layout = KeyboardLayoutParser.parse(jsonString = jsonString)
        val row = layout[0]
        val ctrlKey1 = row[0]
        val ctrlKey2 = row[1]

        assertEquals(KeyType.CTRL, ctrlKey1.normalType)
        assertEquals(KeyType.CTRL, ctrlKey1.ctrlType)
        assertEquals(KeyType.CTRL, ctrlKey1.getType(0))
        assertEquals(KeyType.CTRL, ctrlKey1.getType(3))
        assertEquals("ctrl", ctrlKey1.getText(0))
        assertEquals("ctrl", ctrlKey1.getText(3))

        assertEquals(KeyType.CTRL, ctrlKey2.normalType)
        assertEquals(KeyType.CTRL, ctrlKey2.ctrlType)
        assertEquals(KeyType.CTRL, ctrlKey2.getType(0))
        assertEquals(KeyType.CTRL, ctrlKey2.getType(3))
        assertEquals("Ctrl", ctrlKey2.getText(0))
        assertEquals("Ctrl", ctrlKey2.getText(3))
    }

    @Test
    fun parse_shiftKeyWithL0Type_correctlySetsShiftTypes() {
        val jsonString = """
            {
              "name": "QwertyTest",
              "rows": [
                [
                  { "l0": "⇧", "l0Type": "SHIFT", "l1": "⇧", "l1Type": "SHIFT" }
                ]
              ]
            }
        """.trimIndent()

        val layout = KeyboardLayoutParser.parse(jsonString = jsonString)
        val shiftKey = layout[0][0]

        assertEquals(KeyType.SHIFT, shiftKey.normalType)
        assertEquals(KeyType.SHIFT, shiftKey.shiftType)
        assertEquals(KeyType.SHIFT, shiftKey.getType(0))
        assertEquals(KeyType.SHIFT, shiftKey.getType(1))
        assertEquals("⇧", shiftKey.getText(0))
        assertEquals("⇧", shiftKey.getText(1))
    }
}


