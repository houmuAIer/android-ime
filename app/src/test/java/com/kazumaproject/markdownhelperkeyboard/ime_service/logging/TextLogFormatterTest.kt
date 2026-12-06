package com.kazumaproject.markdownhelperkeyboard.ime_service.logging

import com.kazumaproject.markdownhelperkeyboard.converter.candidate.CANDIDATE_TYPE_OTP
import com.kazumaproject.markdownhelperkeyboard.converter.candidate.Candidate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextLogFormatterTest {

    private val otp = Candidate(string = "654321", type = CANDIDATE_TYPE_OTP, length = 6u, score = 0)
    private val normal = Candidate(string = "漢字", type = 1, length = 3u, score = 100, yomi = "かんじ")

    @Test
    fun otpIsAlwaysMasked() {
        assertFalse(TextLogFormatter.candidate(otp, verbose = false).contains("654321"))
        assertFalse(TextLogFormatter.candidate(otp, verbose = true).contains("654321"))
    }

    @Test
    fun normalCandidateShowsOnlyTypeAndLengthByDefault() {
        val s = TextLogFormatter.candidate(normal, verbose = false)
        assertEquals("Candidate(type=1, len=2)", s)
        assertFalse(s.contains("漢字"))
        assertFalse(s.contains("かんじ"))
    }

    @Test
    fun normalCandidateShowsFullTextOnlyWhenVerbose() {
        assertTrue(TextLogFormatter.candidate(normal, verbose = true).contains("漢字"))
    }

    @Test
    fun textShowsLengthUnlessVerbose() {
        assertEquals("<len=3>", TextLogFormatter.text("かんじ", verbose = false))
        assertEquals("\"かんじ\"", TextLogFormatter.text("かんじ", verbose = true))
        assertEquals("null", TextLogFormatter.text(null, verbose = false))
    }
}
