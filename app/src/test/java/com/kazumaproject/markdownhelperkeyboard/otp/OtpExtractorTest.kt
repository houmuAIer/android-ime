package com.kazumaproject.markdownhelperkeyboard.otp

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OtpExtractorTest {

    @After
    fun tearDown() {
        OtpStore.clear()
    }

    @Test
    fun extractsSixToEightDigits() {
        assertEquals("123456", OtpExtractor.extract("認証コード: 123456"))
        assertEquals("1234567", OtpExtractor.extract("Your code is 1234567."))
        assertEquals("12345678", OtpExtractor.extract("12345678 is your verification code"))
    }

    @Test
    fun ignoresShorterAndLongerRuns() {
        assertNull(OtpExtractor.extract("12345"))
        assertNull(OtpExtractor.extract("123456789"))
        assertNull(OtpExtractor.extract("電話 00-0000-0000"))
        assertNull(OtpExtractor.extract(null))
    }

    @Test
    fun normalizesFullWidthDigits() {
        assertEquals("123456", OtpExtractor.extract("確認コード：１２３４５６"))
    }

    @Test
    fun prefersRunNearKeyword() {
        val text = "注文番号 98765432 のお知らせ。" + " ".repeat(50) + "ワンタイムパスワードは 246810 です"
        assertEquals("246810", OtpExtractor.extract(text))
    }

    @Test
    fun detectsRedactedBody() {
        assertTrue(OtpExtractor.looksRedacted("Sensitive notification content hidden"))
        assertFalse(OtpExtractor.looksRedacted("Your code is 123456"))
    }

    @Test
    fun storeDropsCodesAfterTenMinutes() {
        OtpStore.add("111111", "pkg", nowElapsed = 1_000L, nowWallClock = 0L)
        assertEquals(listOf("111111"), OtpStore.activeCodes(nowElapsed = 1_000L + OtpStore.TTL_MILLIS - 1).map { it.code })
        assertTrue(OtpStore.activeCodes(nowElapsed = 1_000L + OtpStore.TTL_MILLIS).isEmpty())
    }

    @Test
    fun storeKeepsNewestFirstWithoutDuplicates() {
        OtpStore.add("111111", "pkg", nowElapsed = 0L, nowWallClock = 0L)
        OtpStore.add("222222", "pkg", nowElapsed = 10L, nowWallClock = 10L)
        OtpStore.add("111111", "pkg", nowElapsed = 20L, nowWallClock = 20L)
        assertEquals(listOf("111111", "222222"), OtpStore.activeCodes(nowElapsed = 30L).map { it.code })
    }
}
