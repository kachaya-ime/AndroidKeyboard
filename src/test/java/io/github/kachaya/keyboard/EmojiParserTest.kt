package io.github.kachaya.keyboard

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmojiParserTest {

    @Test
    fun testFallbackEmojis() {
        val emojis = EmojiParser.parse(null as android.content.Context?)

        assertNotNull(emojis)
        assertTrue(emojis.isNotEmpty())
        assertTrue(emojis.containsKey("Smileys & Emotion"))
    }
}
