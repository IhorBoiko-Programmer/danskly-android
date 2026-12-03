package app.danskly.core.exercise

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class NumbersTest {

    @Test
    fun numbersInWords() {
        val expected = mapOf(
            0 to "nul", 1 to "en", 7 to "syv", 13 to "tretten", 20 to "tyve", 21 to "enogtyve", 30 to "tredive",
            47 to "syvogfyrre", 50 to "halvtreds", 55 to "femoghalvtreds", 60 to "tres", 68 to "otteogtres",
            70 to "halvfjerds", 73 to "treoghalvfjerds", 80 to "firs", 84 to "fireogfirs", 90 to "halvfems", 99 to "nioghalvfems",
            100 to "et hundrede", 127 to "et hundrede og syvogtyve", 250 to "to hundrede og halvtreds", 300 to "tre hundrede",
            1000 to "et tusind", 1005 to "et tusind og fem", 1200 to "et tusind to hundrede",
            2345 to "to tusind tre hundrede og femogfyrre", 10_000 to "ti tusind", 99_999 to "nioghalvfems tusind ni hundrede og nioghalvfems",
        )
        expected.forEach { (n, w) -> assertEquals("$n", w, DanishNumbers.words(n)) }
        assertThrows(IllegalArgumentException::class.java) { DanishNumbers.words(-1) }
        assertThrows(IllegalArgumentException::class.java) { DanishNumbers.words(100_000) }
    }

    @Test
    fun yearsAsDanesSayThem() {
        assertEquals("nitten hundrede og femoghalvfems", DanishNumbers.year(1995))
        assertEquals("nitten hundrede", DanishNumbers.year(1900))
        assertEquals("to tusind", DanishNumbers.year(2000))
        assertEquals("to tusind og seksogtyve", DanishNumbers.year(2026))
    }

    @Test
    fun ordinalsForDates() {
        assertEquals("første", DanishNumbers.ordinal(1))
        assertEquals("anden", DanishNumbers.ordinal(2))
        assertEquals("tyvende", DanishNumbers.ordinal(20))
        assertEquals("treogtyvende", DanishNumbers.ordinal(23))
        assertEquals("tredivte", DanishNumbers.ordinal(30))
        assertEquals("enogtredivte", DanishNumbers.ordinal(31))
        assertThrows(IllegalArgumentException::class.java) { DanishNumbers.ordinal(32) }
        assertThrows(IllegalArgumentException::class.java) { DanishNumbers.ordinal(0) }
    }

    @Test
    fun clockTimesTheEverydayWay() {
        assertEquals("klokken et", DanishNumbers.time(1, 0))
        assertEquals("klokken syv", DanishNumbers.time(7, 0))
        assertEquals("fem minutter over tre", DanishNumbers.time(3, 5))
        assertEquals("tyve minutter over tre", DanishNumbers.time(3, 20))
        assertEquals("kvart over otte", DanishNumbers.time(8, 15))
        assertEquals("fem minutter i halv tre", DanishNumbers.time(2, 25))
        assertEquals("halv tre", DanishNumbers.time(2, 30))
        assertEquals("fem minutter over halv tre", DanishNumbers.time(2, 35))
        assertEquals("tyve minutter i fem", DanishNumbers.time(4, 40))
        assertEquals("kvart i ni", DanishNumbers.time(8, 45))
        assertEquals("ti minutter i fem", DanishNumbers.time(4, 50))
        // After twelve comes one.
        assertEquals("halv et", DanishNumbers.time(12, 30))
    }

    @Test
    fun everyKindMakesConsistentItems() {
        val drill = NumberDrill(Random(3))
        repeat(300) {
            val item = drill.next()
            assertTrue(item.toString(), NumberDrill.isRight(item, item.written))
            assertFalse(item.toString(), NumberDrill.isRight(item, "1"))
        }
        for (kind in NumberKind.entries) repeat(50) { assertEquals(kind, drill.next(kind).kind) }
    }

    @Test
    fun typedAnswersAreReadGenerously() {
        val time = NumberItem(NumberKind.TIME, "kvart over otte", "8.15", listOf(8, 15))
        for (typed in listOf("8.15", "8:15", "08.15", "815", "0815", "20.15", "20:15", "kl. 8.15")) assertTrue(typed, NumberDrill.isRight(time, typed))
        for (typed in listOf("8.45", "7.15", "8", "", "9.15")) assertFalse(typed, NumberDrill.isRight(time, typed))
        val noon = NumberItem(NumberKind.TIME, "halv et", "12.30", listOf(12, 30))
        assertTrue(NumberDrill.isRight(noon, "0.30"))
        assertTrue(NumberDrill.isRight(noon, "1230"))

        val price = NumberItem(NumberKind.PRICE, "niogfyrre kroner og femoghalvfems øre", "49,95 kr.", listOf(49, 95))
        assertTrue(NumberDrill.isRight(price, "49,95"))
        assertTrue(NumberDrill.isRight(price, "49.95 kr"))
        assertFalse(NumberDrill.isRight(price, "49"))
        val whole = NumberItem(NumberKind.PRICE, "niogfyrre kroner", "49 kr.", listOf(49))
        assertTrue(NumberDrill.isRight(whole, "49"))
        assertTrue(NumberDrill.isRight(whole, "49,00"))
        assertFalse(NumberDrill.isRight(whole, "94"))

        val date = NumberItem(NumberKind.DATE, "den treogtyvende marts", "23.3", listOf(23, 3))
        for (typed in listOf("23.3", "23/3", "23.03", "23.03.2026", "23 3")) assertTrue(typed, NumberDrill.isRight(date, typed))
        assertFalse(NumberDrill.isRight(date, "3.23"))
        assertFalse(NumberDrill.isRight(date, "23"))

        val phone = NumberItem(NumberKind.PHONE, "tyve, femogfyrre, syvogtres, niogfirs", "20 45 67 89", listOf(20, 45, 67, 89))
        assertTrue(NumberDrill.isRight(phone, "20456789"))
        assertTrue(NumberDrill.isRight(phone, "20 45 67 89"))
        assertFalse(NumberDrill.isRight(phone, "20456798"))

        val number = NumberItem(NumberKind.NUMBER, "syvogfyrre", "47", listOf(47))
        assertTrue(NumberDrill.isRight(number, " 47 "))
        assertFalse(NumberDrill.isRight(number, "74"))
        val year = NumberItem(NumberKind.YEAR, "nitten hundrede og femoghalvfems", "1995", listOf(1995))
        assertTrue(NumberDrill.isRight(year, "1995"))
        assertFalse(NumberDrill.isRight(year, "95"))
    }

    @Test
    fun aVeryLongRunOfDigitsIsJustWrong() {
        // Typed without spaces and with a slip: longer than any number, so it must not crash the check.
        NumberKind.entries.forEach { kind ->
            val item = NumberDrill(kotlin.random.Random(1)).next(kind)
            assertFalse(item.toString(), NumberDrill.isRight(item, "123456789012345"))
        }
    }
}
