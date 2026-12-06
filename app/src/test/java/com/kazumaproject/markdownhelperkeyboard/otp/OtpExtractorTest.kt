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
        // ハイフン区切りの電話番号の各部分（4桁以下）を拾わないこと。番号は実在しないダミー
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
    fun extractsFourToFiveDigitsRightAfterKeyword() {
        assertEquals("4821", OtpExtractor.extract("認証コード：4821"))
        assertEquals("48213", OtpExtractor.extract("確認コードは 48213 です"))
        assertEquals("4821", OtpExtractor.extract("Your verification code is 4821."))
        assertEquals("9034", OtpExtractor.extract("Code: 9034"))
        assertEquals("4821", OtpExtractor.extract("認証コード：４８２１"))
    }

    @Test
    fun extractsFourToFiveDigitsRightBeforeKeyword() {
        assertEquals("7310", OtpExtractor.extract("7310 is your verification code"))
        assertEquals("55102", OtpExtractor.extract("55102 が確認コードです"))
    }

    @Test
    fun ignoresFourToFiveDigitsWithoutKeyword() {
        assertNull(OtpExtractor.extract("会議は 1530 から"))
        assertNull(OtpExtractor.extract("Order 48213 has shipped"))
        assertNull(OtpExtractor.extract("encode 4821"))
    }

    @Test
    fun ignoresFourToFiveDigitsFarFromKeyword() {
        assertNull(OtpExtractor.extract("認証コードの送信について。お問い合わせ番号は以下のとおりです 4821"))
    }

    @Test
    fun ignoresAmountsAndYearsNearKeyword() {
        assertNull(OtpExtractor.extract("クーポンコード ¥5000 OFF"))
        assertNull(OtpExtractor.extract("コード 2026年版"))
    }

    @Test
    fun keywordSixDigitBeatsKeywordShortAndShortBeatsBareSixDigit() {
        assertEquals("246810", OtpExtractor.extract("認証コード：246810（予備 4821）"))
        assertEquals("4821", OtpExtractor.extract("注文 98765432 のお知らせ。" + " ".repeat(50) + "認証コード：4821"))
    }

    /**
     * カード会社のネットショッピング認証メール（本人認証サービス）の本文形式。
     * 数字はすべてダミー。カード番号の下4桁（キーワード「コード」が近くにない4桁）を拾わず、
     * 認証コードの6桁を返すこと。
     */
    @Test
    fun cardNetShoppingAuthMailPicksAuthCodeNotCardLastFour() {
        val body = listOf(
            "◇カード番号下四桁：1234",
            "◇ご利用店名：テストショップ",
            "◇利用金額：JPY 12,345",
            "◇ReferenceCode：ABC",
            "◇認証コード：654321",
        ).joinToString("\n")
        assertEquals("654321", OtpExtractor.extract(body))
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
    fun nextBoundaryHitsThreeMinutesThenTen() {
        OtpStore.add("333333", "pkg", nowElapsed = 0L, nowWallClock = 0L)
        val windows = listOf(OtpStore.TEXT_FIELD_WINDOW_MILLIS, OtpStore.TTL_MILLIS)
        assertEquals(OtpStore.TEXT_FIELD_WINDOW_MILLIS, OtpStore.millisUntilNextBoundary(windows, nowElapsed = 0L))
        assertEquals(
            OtpStore.TTL_MILLIS - OtpStore.TEXT_FIELD_WINDOW_MILLIS - 1,
            OtpStore.millisUntilNextBoundary(windows, nowElapsed = OtpStore.TEXT_FIELD_WINDOW_MILLIS + 1)
        )
        assertNull(OtpStore.millisUntilNextBoundary(windows, nowElapsed = OtpStore.TTL_MILLIS))
    }

    @Test
    fun storeKeepsNewestFirstWithoutDuplicates() {
        OtpStore.add("111111", "pkg", nowElapsed = 0L, nowWallClock = 0L)
        OtpStore.add("222222", "pkg", nowElapsed = 10L, nowWallClock = 10L)
        OtpStore.add("111111", "pkg", nowElapsed = 20L, nowWallClock = 20L)
        assertEquals(listOf("111111", "222222"), OtpStore.activeCodes(nowElapsed = 30L).map { it.code })
    }
}
