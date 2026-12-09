package com.kazumaproject.markdownhelperkeyboard.atok

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AtokEisuKanaCoreSuggestionFilterTest {

    // テンキーの英字対応の一部（ら=W, か=A, さ=D）
    private val english: (String) -> String = { input ->
        input.map { mapOf('ら' to 'W', 'か' to 'A', 'さ' to 'D')[it] ?: '?' }.joinToString("")
    }

    private fun candidates(input: String, committed: Set<String>): List<String> =
        AtokEisuKanaCore.candidateStrings(
            input = input,
            english = english,
            katakana = { "K:$it" },
            halfKatakana = { "k:$it" },
            allowEisu = { AtokEisuKanaCore.isAllowedInSuggestion(it, committed::contains) },
        )

    @Test
    fun two_letter_eisu_is_hidden_even_if_committed_before() {
        val result = candidates("らか", committed = setOf("WA", "wa", "91"))
        assertEquals(listOf("K:らか", "k:らか"), result)
    }

    @Test
    fun eisu_never_committed_is_hidden() {
        val result = candidates("らかさ", committed = emptySet())
        assertEquals(listOf("K:らかさ", "k:らかさ"), result)
    }

    @Test
    fun only_the_exact_committed_eisu_of_three_or_more_letters_is_shown() {
        val result = candidates("らかさ", committed = setOf("WAD"))
        assertTrue("WAD" in result)
        assertFalse("wad" in result)
        assertFalse("ＷＡＤ" in result)
        assertFalse("923" in result)
    }

    @Test
    fun committed_digits_and_time_are_shown() {
        val result = candidates("らかさ", committed = setOf("923", "9:23"))
        assertTrue("923" in result)
        assertTrue("9:23" in result)
    }

    @Test
    fun default_allow_keeps_previous_behavior() {
        val result = AtokEisuKanaCore.candidateStrings(
            input = "らか",
            english = english,
            katakana = { "K:$it" },
            halfKatakana = { "k:$it" },
        )
        assertTrue("WA" in result)
        assertTrue("92" in result)
    }
}
