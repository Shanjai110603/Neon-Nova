package org.nextgen.launcher.features.search

import org.junit.Assert.assertTrue
import org.junit.Test

class TamilTransliterationTest {

    @Test
    fun testLatinToTamilCommonDictionary() {
        val cameraVariants = TamilTransliteration.getTransliteratedVariants("camera")
        assertTrue("Variants for 'camera' should include 'கேமரா'", cameraVariants.contains("கேமரா"))

        val settingsVariants = TamilTransliteration.getTransliteratedVariants("settings")
        assertTrue("Variants for 'settings' should include 'அமைப்புகள்'", settingsVariants.contains("அமைப்புகள்"))

        val phoneVariants = TamilTransliteration.getTransliteratedVariants("phone")
        assertTrue("Variants for 'phone' should include 'தொலைபேசி'", phoneVariants.contains("தொலைபேசி"))

        val browserVariants = TamilTransliteration.getTransliteratedVariants("browser")
        assertTrue("Variants for 'browser' should include 'உலாவி'", browserVariants.contains("உலாவி"))
    }

    @Test
    fun testTamilToLatinTransliteration() {
        val variants = TamilTransliteration.getTransliteratedVariants("படம்")
        // 'ப' -> pa, 'ட' -> ta, 'ம்' -> m
        assertTrue("Variants should not be empty", variants.isNotEmpty())
        assertTrue("Original query must be preserved", variants.contains("படம்"))
    }

    @Test
    fun testPreservesOriginalQuery() {
        val variants = TamilTransliteration.getTransliteratedVariants("arbitraryQuery")
        assertTrue("Original query should always be in variants", variants.contains("arbitraryquery"))
    }

    @Test
    fun wholeTamilWordsAreRomanised() {
        assertTrue(TamilTransliteration.getTransliteratedVariants("படம்").contains("padam"))
        assertTrue(TamilTransliteration.getTransliteratedVariants("வணக்கம்").contains("vanakkam"))
        assertTrue(TamilTransliteration.getTransliteratedVariants("கேமரா").contains("camera"))
        for (variant in TamilTransliteration.getTransliteratedVariants("தமிழ்").drop(1)) {
            assertTrue("$variant still mixes scripts", !TamilTransliteration.containsTamil(variant))
        }
    }
}
