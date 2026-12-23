package io.github.kachaya.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyPresentationResolverTest {

    @Test
    fun resolve_characterKey_resolvesNormalPresentation() {
        val spec = KeySpec(
            normalText = "a",
            normalType = KeyType.CHARACTER
        )
        val model = KeyPresentationResolver.resolve(spec, layerIndex = 0)

        assertEquals("a", model.label)
        assertEquals("a", model.rawText)
        assertEquals(0, model.iconResId)
        assertEquals(KeyBackgroundType.NORMAL, model.backgroundType)
        assertFalse(model.isFunctional)
        assertFalse(model.isGap)
        assertEquals(1.0f, model.weight)
    }

    @Test
    fun resolve_functionalKeyWithKnownCode_resolvesIconAndActionBackground() {
        val spec = KeySpec(
            normalText = "",
            normalType = KeyType.BACKSPACE
        )
        val model = KeyPresentationResolver.resolve(spec, layerIndex = 0)

        assertEquals("", model.label)
        assertEquals("", model.rawText)
        assertEquals(R.drawable.kb_backspace_24px, model.iconResId)
        assertEquals(KeyBackgroundType.ACTION, model.backgroundType)
        assertTrue(model.isFunctional)
        assertFalse(model.isGap)
    }

    @Test
    fun resolve_gapKey_resolvesGapPresentation() {
        val spec = KeySpec.gap(weight = 0.5f)
        val model = KeyPresentationResolver.resolve(spec, layerIndex = 0)

        assertTrue(model.isGap)
        assertEquals("", model.label)
        assertEquals(0, model.iconResId)
        assertEquals(0.5f, model.weight)
        assertEquals(KeyConfig.CODE_GAP, model.code)
    }

    @Test
    fun resolve_layerTransitionKeyWithCustomIcon_resolvesIconAndActionBackground() {
        val spec = KeySpec(
            normalText = "",
            normalType = KeyType.TO_L1,
            modesIcon = mapOf(0 to R.drawable.kb_cycle_24px)
        )
        val model = KeyPresentationResolver.resolve(spec, layerIndex = 0)

        assertEquals("", model.label)
        assertEquals(R.drawable.kb_cycle_24px, model.iconResId)
        assertEquals(KeyBackgroundType.ACTION, model.backgroundType)
        assertTrue(model.isFunctional)
        assertEquals(KeyConfig.CODE_MODE_1, model.code)
    }

    @Test
    fun resolve_layerTransitionKeyWithCustomIconByName_resolvesIconStatically() {
        val spec = KeySpec(
            normalText = "",
            normalType = KeyType.TO_L1,
            modesIconName = mapOf(0 to "kb_cycle_24px")
        )
        val model = KeyPresentationResolver.resolve(spec, layerIndex = 0)

        assertEquals("", model.label)
        assertEquals(R.drawable.kb_cycle_24px, model.iconResId)
        assertEquals(KeyBackgroundType.ACTION, model.backgroundType)
        assertTrue(model.isFunctional)
        assertEquals(KeyConfig.CODE_MODE_1, model.code)
    }

    @Test
    fun resolve_emojiKey_resolvesMoodIcon() {
        val spec = KeySpec(
            normalText = "",
            normalType = KeyType.EMOJI
        )
        val model = KeyPresentationResolver.resolve(spec, layerIndex = 0)

        assertEquals("", model.label)
        assertEquals(R.drawable.kb_mood_24px, model.iconResId)
        assertEquals(KeyBackgroundType.ACTION, model.backgroundType)
        assertTrue(model.isFunctional)
    }

    @Test
    fun resolve_config_resolvesPresentationModel() {
        val config = KeyConfig(label = "Space", weight = 2.0f, code = KeyConfig.CODE_SPACE)
        val model = KeyPresentationResolver.resolve(config)

        assertEquals("", model.label)
        assertEquals("Space", model.rawText)
        assertEquals(R.drawable.kb_space_bar_24px, model.iconResId)
        assertEquals(KeyBackgroundType.ACTION, model.backgroundType)
        assertTrue(model.isFunctional)
        assertEquals(2.0f, model.weight)
    }

    @Test
    fun resolve_dpadRight_resolvesArrowRightIconForTypeAndCode() {
        val spec = KeySpec(normalText = "", normalType = KeyType.DPAD_RIGHT)
        val modelFromSpec = KeyPresentationResolver.resolve(spec, layerIndex = 0)
        assertEquals("", modelFromSpec.label)
        assertEquals(R.drawable.kb_arrow_right_24px, modelFromSpec.iconResId)
        assertTrue(modelFromSpec.isFunctional)

        val config = KeyConfig(label = "→", code = KeyConfig.CODE_RIGHT)
        val modelFromConfig = KeyPresentationResolver.resolve(config)
        assertEquals("", modelFromConfig.label)
        assertEquals(R.drawable.kb_arrow_right_24px, modelFromConfig.iconResId)
        assertTrue(modelFromConfig.isFunctional)
    }

    @Test
    fun resolve_definedText_overridesAutoIcon() {
        // 文字列 "Ctrl" が定義されていれば文字列を表示
        val specWithText = KeySpec(normalText = "Ctrl", normalType = KeyType.CTRL)
        val modelWithText = KeyPresentationResolver.resolve(specWithText, layerIndex = 0)
        assertEquals("Ctrl", modelWithText.label)
        assertEquals("Ctrl", modelWithText.rawText)
        assertEquals(0, modelWithText.iconResId)
        assertTrue(modelWithText.isFunctional)

        // 文字列が空の場合はアイコンを表示
        val specWithoutText = KeySpec(normalText = "", normalType = KeyType.CTRL)
        val modelWithoutText = KeyPresentationResolver.resolve(specWithoutText, layerIndex = 0)
        assertEquals("", modelWithoutText.label)
        assertEquals(R.drawable.kb_keyboard_control_key_24px, modelWithoutText.iconResId)
        assertTrue(modelWithoutText.isFunctional)

        // 明示的にアイコン名が指定されている場合は文字列があってもアイコンを表示
        val specWithExplicitIcon = KeySpec(
            normalText = "Ctrl",
            normalType = KeyType.CTRL,
            modesIconName = mapOf(0 to "kb_keyboard_control_key_24px")
        )
        val modelWithExplicitIcon = KeyPresentationResolver.resolve(specWithExplicitIcon, layerIndex = 0)
        assertEquals("", modelWithExplicitIcon.label)
        assertEquals(R.drawable.kb_keyboard_control_key_24px, modelWithExplicitIcon.iconResId)
        assertTrue(modelWithExplicitIcon.isFunctional)
    }

    @Test
    fun canvasKey_fromAndApplyPresentation_worksCorrectly() {
        val model = KeyPresentationModel(
            label = "OK",
            iconResId = 0,
            backgroundType = KeyBackgroundType.ACTION,
            isFunctional = true,
            isGap = false,
            weight = 1.5f,
            code = KeyConfig.CODE_NONE,
            rawText = "OK"
        )
        val key = CanvasKey.from(model, tag = "test_tag")

        assertEquals("OK", key.label)
        assertEquals(1.5f, key.weight)
        assertEquals(KeyBackgroundType.ACTION, key.backgroundType)
        assertEquals("test_tag", key.tag)

        val updatedModel = model.copy(
            label = "",
            iconResId = R.drawable.kb_settings_24px
        )
        key.applyPresentation(updatedModel)

        assertEquals("", key.label)
        assertEquals(R.drawable.kb_settings_24px, key.iconResId)
    }

    @Test
    fun resolve_shiftKeyWithoutText_resolvesShiftIcon() {
        val spec = KeySpec(
            normalText = "",
            normalType = KeyType.SHIFT
        )
        val model = KeyPresentationResolver.resolve(spec, layerIndex = 0)

        assertEquals("", model.label)
        assertEquals(R.drawable.kb_shift_24px, model.iconResId)
        assertEquals(KeyBackgroundType.ACTION, model.backgroundType)
        assertTrue(model.isFunctional)
        assertEquals(KeyConfig.CODE_SHIFT, model.code)
    }

    @Test
    fun resolve_shiftKeyWithText_prefersShiftIconOverText() {
        val spec = KeySpec(
            normalText = "⇧",
            normalType = KeyType.SHIFT
        )
        val model = KeyPresentationResolver.resolve(spec, layerIndex = 0)

        assertEquals("", model.label)
        assertEquals(R.drawable.kb_shift_24px, model.iconResId)
        assertEquals(KeyBackgroundType.ACTION, model.backgroundType)
        assertTrue(model.isFunctional)
        assertEquals(KeyConfig.CODE_SHIFT, model.code)
    }

    @Test
    fun resolve_shiftKey_whenShiftLocked_resolvesShiftLockIcon() {
        val spec = KeySpec(
            normalText = "",
            normalType = KeyType.SHIFT
        )
        val lockedModel = KeyPresentationResolver.resolve(spec, layerIndex = 0, isShiftLocked = true)

        assertEquals("", lockedModel.label)
        assertEquals(R.drawable.kb_shift_lock_24px, lockedModel.iconResId)
        assertEquals(KeyBackgroundType.ACTION, lockedModel.backgroundType)
        assertTrue(lockedModel.isFunctional)
        assertEquals(KeyConfig.CODE_SHIFT, lockedModel.code)

        val unlockedModel = KeyPresentationResolver.resolve(spec, layerIndex = 0, isShiftLocked = false)
        assertEquals(R.drawable.kb_shift_24px, unlockedModel.iconResId)
    }

    @Test
    fun resolve_shiftConfig_whenShiftLocked_resolvesShiftLockIcon() {
        val config = KeyConfig(KeyConfig.CODE_SHIFT)
        val lockedModel = KeyPresentationResolver.resolve(config, isShiftLocked = true)

        assertEquals("", lockedModel.label)
        assertEquals(R.drawable.kb_shift_lock_24px, lockedModel.iconResId)

        val unlockedModel = KeyPresentationResolver.resolve(config, isShiftLocked = false)
        assertEquals(R.drawable.kb_shift_24px, unlockedModel.iconResId)
    }

    @Test
    fun resolve_langKey_whenJapaneseMode_resolvesLangJaIcon() {
        val spec = KeySpec(
            normalText = "あa",
            normalType = KeyType.LANG
        )
        val jaModel = KeyPresentationResolver.resolve(spec, layerIndex = 0, isEnglishMode = false)

        assertEquals("", jaModel.label)
        assertEquals(R.drawable.kb_lang_ja_24px, jaModel.iconResId)
        assertEquals(KeyBackgroundType.ACTION, jaModel.backgroundType)
        assertTrue(jaModel.isFunctional)
        assertEquals(KeyConfig.CODE_LANG, jaModel.code)
    }

    @Test
    fun resolve_langKey_whenEnglishMode_resolvesLangEnIcon() {
        val spec = KeySpec(
            normalText = "",
            normalType = KeyType.LANG
        )
        val enModel = KeyPresentationResolver.resolve(spec, layerIndex = 0, isEnglishMode = true)

        assertEquals("", enModel.label)
        assertEquals(R.drawable.kb_lang_en_24px, enModel.iconResId)
        assertEquals(KeyBackgroundType.ACTION, enModel.backgroundType)
        assertTrue(enModel.isFunctional)
        assertEquals(KeyConfig.CODE_LANG, enModel.code)
    }

    @Test
    fun resolve_langConfig_switchesIconBasedOnEnglishMode() {
        val config = KeyConfig(KeyConfig.CODE_LANG)
        val jaModel = KeyPresentationResolver.resolve(config, isEnglishMode = false)
        assertEquals(R.drawable.kb_lang_ja_24px, jaModel.iconResId)

        val enModel = KeyPresentationResolver.resolve(config, isEnglishMode = true)
        assertEquals(R.drawable.kb_lang_en_24px, enModel.iconResId)
    }

    @Test
    fun resolve_nikoLangKey_switchesIconBasedOnNumericMode() {
        val spec = KeySpec(
            normalText = "あ1",
            normalType = KeyType.NIKO_LANG
        )
        val kanaModel = KeyPresentationResolver.resolve(spec, layerIndex = 0, isNumericMode = false)
        assertEquals("", kanaModel.label)
        assertEquals(R.drawable.kb_niko_kana_24px, kanaModel.iconResId)

        val numModel = KeyPresentationResolver.resolve(spec, layerIndex = 0, isNumericMode = true)
        assertEquals("", numModel.label)
        assertEquals(R.drawable.kb_niko_num_24px, numModel.iconResId)
    }
}
