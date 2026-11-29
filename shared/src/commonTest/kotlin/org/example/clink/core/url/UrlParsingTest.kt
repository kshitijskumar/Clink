package org.example.clink.core.url

import kotlin.test.Test
import kotlin.test.assertEquals

class UrlParsingTest {
    @Test
    fun plainUrlIsReturnedUnchanged() = assertEquals("https://a.com/x", firstUrlIn("https://a.com/x"))

    @Test
    fun surroundingTextIsDropped() =
        assertEquals("https://a.com/x", firstUrlIn("Check this out! https://a.com/x nice"))

    @Test
    fun firstOfSeveralUrlsWins() =
        assertEquals("https://a.com/1", firstUrlIn("https://a.com/1 and https://b.com/2"))

    @Test
    fun trailingPunctuationIsTrimmed() {
        assertEquals("https://a.com/x", firstUrlIn("https://a.com/x."))
        assertEquals("https://a.com/x", firstUrlIn("(https://a.com/x)"))
    }

    @Test
    fun upperCaseSchemeMatchesAndIsKept() = assertEquals("HTTPS://A.com/x", firstUrlIn("HTTPS://A.com/x"))

    @Test
    fun candidateWithEmptyHostIsSkipped() =
        assertEquals("https://real.com/x", firstUrlIn("https://?x then https://real.com/x"))

    @Test
    fun noUrlGivesNull() {
        assertEquals(null, firstUrlIn("just text"))
        assertEquals(null, firstUrlIn("ftp://a.com"))
        assertEquals(null, firstUrlIn("www.a.com"))
    }

    @Test
    fun pathQueryAndFragmentAreCut() = assertEquals("example.com", domainOf("https://example.com/a?b#c"))

    @Test
    fun leadingWwwIsDroppedIgnoringCase() {
        assertEquals("example.com", domainOf("https://www.example.com"))
        assertEquals("example.com", domainOf("https://WWW.example.com"))
    }

    @Test
    fun userinfoAndPortAreStripped() = assertEquals("example.com", domainOf("https://user@example.com:8080/x"))

    @Test
    fun emptyHostGivesNull() {
        assertEquals(null, domainOf("https://?x"))
        assertEquals(null, domainOf("https://www./x"))
    }
}
