package com.spartan30

import com.spartan30.cues.GoPhrase
import com.spartan30.data.SpartanWisdom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoPhraseAndQuotesTest {
    @Test
    fun recognizesGoSpartanVariants() {
        listOf("Go Spartan", "go spartan!", "GO SPARTANS", "let's go spartan", "go Sparta", "gospartan", "Spartan go").forEach {
            assertTrue(it, GoPhrase.matches(it))
        }
    }

    @Test
    fun ignoresOtherSpeech() {
        listOf("spartan", "go", "I'm going to rest", "good morning", "").forEach {
            assertFalse(it, GoPhrase.matches(it))
        }
    }

    @Test
    fun everyQuoteHasAnAuthorAndSource() {
        assertTrue(SpartanWisdom.quotes.size >= 15)
        SpartanWisdom.quotes.forEach {
            assertTrue(it.text.isNotBlank())
            assertTrue(it.author.isNotBlank())
            assertTrue(it.source.isNotBlank())
        }
        assertTrue(SpartanWisdom.quotes.any { it.author.startsWith("Joe De Sena") })
    }

    @Test
    fun sessionOrderIsAPermutation() {
        val order = SpartanWisdom.sessionOrder(42L)
        assertEquals(SpartanWisdom.quotes.toSet(), order.toSet())
        assertEquals(SpartanWisdom.quotes.size, order.size)
    }
}
