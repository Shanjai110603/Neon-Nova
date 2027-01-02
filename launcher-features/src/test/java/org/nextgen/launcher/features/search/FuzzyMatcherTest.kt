package org.nextgen.launcher.features.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FuzzyMatcherTest {

    @Test
    fun testExactMatch() {
        val score = FuzzyMatcher.score("Calculator", "Calculator")
        assertEquals(100.0f, score, 0.01f)
    }

    @Test
    fun testCaseInsensitiveExactMatch() {
        val score = FuzzyMatcher.score("settings", "SETTINGS")
        assertEquals(100.0f, score, 0.01f)
    }

    @Test
    fun testPrefixMatchScoresHigherThanSubstring() {
        val prefixScore = FuzzyMatcher.score("Camera", "cam")
        val substringScore = FuzzyMatcher.score("Instagram", "gra")

        assertTrue("Prefix match score should be > 80f", prefixScore >= 80.0f)
        assertTrue("Prefix score should exceed substring score", prefixScore > substringScore)
    }

    @Test
    fun testWordBoundaryMatch() {
        val score = FuzzyMatcher.score("Google Chrome", "chr")
        assertTrue("Word boundary match score should be >= 70f", score >= 70.0f)
    }

    @Test
    fun testAcronymMatch() {
        val scoreYtm = FuzzyMatcher.score("YouTube Music", "ytm")
        assertTrue("Acronym 'ytm' should match 'YouTube Music'", scoreYtm >= 65.0f)

        val scoreGps = FuzzyMatcher.score("Google Play Store", "gps")
        assertTrue("Acronym 'gps' should match 'Google Play Store'", scoreGps >= 65.0f)
    }

    @Test
    fun testTypoTolerance() {
        val typoScore = FuzzyMatcher.score("Settings", "sttings")
        assertTrue("Typo 'sttings' should match 'Settings' via Levenshtein", typoScore >= 30.0f)

        val typoScore2 = FuzzyMatcher.score("Calculator", "calcultor")
        assertTrue("Typo 'calcultor' should match 'Calculator'", typoScore2 >= 30.0f)
    }

    @Test
    fun testEmptyQueryReturnsOne() {
        val score = FuzzyMatcher.score("Anything", "")
        assertEquals(1.0f, score, 0.01f)
    }

    @Test
    fun testCompletelyUnrelatedReturnsZero() {
        val score = FuzzyMatcher.score("Calculator", "xyz987")
        assertEquals(0.0f, score, 0.01f)
    }

    @Test
    fun testTyposMatchWordsInsideLabels() {
        assertTrue(FuzzyMatcher.score("Google Chrome", "chorme") > 0f)
        assertTrue(FuzzyMatcher.score("Instagram", "instq") > 0f)
        assertTrue(FuzzyMatcher.score("WhatsApp", "watsapp") > 0f)
        assertEquals(0f, FuzzyMatcher.score("Maps", "mail"), 0f)
    }
}
