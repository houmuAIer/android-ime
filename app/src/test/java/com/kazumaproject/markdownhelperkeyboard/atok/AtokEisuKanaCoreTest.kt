package com.kazumaproject.markdownhelperkeyboard.atok

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AtokEisuKanaCoreTest {

    @Test
    fun twoDigitsGiveDateAndTime() {
        assertEquals(listOf("1月8日", "1/8"), AtokEisuKanaCore.dateCandidates("18"))
        assertEquals(listOf("1時8分"), AtokEisuKanaCore.timeCandidates("18"))
    }

    @Test
    fun threeDigitsGiveEverySplit() {
        val dates = AtokEisuKanaCore.dateCandidates("118")
        assertTrue(dates.containsAll(listOf("1月18日", "11月8日")))
        val times = AtokEisuKanaCore.timeCandidates("118")
        assertTrue(times.containsAll(listOf("1時18分", "11時8分", "1:18")))
    }

    @Test
    fun invalidSplitsAreSkipped() {
        assertEquals(emptyList<String>(), AtokEisuKanaCore.dateCandidates("10"))
        assertEquals(emptyList<String>(), AtokEisuKanaCore.dateCandidates("1"))
        assertEquals(emptyList<String>(), AtokEisuKanaCore.timeCandidates("1"))
        assertEquals(listOf("12月14日", "12/14"), AtokEisuKanaCore.dateCandidates("1214"))
    }
}
