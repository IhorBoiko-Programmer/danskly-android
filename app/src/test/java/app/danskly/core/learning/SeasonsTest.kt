package app.danskly.core.learning

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeasonsTest {

    private fun on(date: String) = Seasons.of(LocalDate.parse(date))

    @Test
    fun easterDates() {
        assertEquals(LocalDate.parse("2026-04-05"), Seasons.easter(2026))
        assertEquals(LocalDate.parse("2027-03-28"), Seasons.easter(2027))
        assertEquals(LocalDate.parse("2025-04-20"), Seasons.easter(2025))
        assertEquals(LocalDate.parse("2019-04-21"), Seasons.easter(2019))
    }

    @Test
    fun greetingsThroughTheYear() {
        assertEquals("Snart er det jul.", on("2026-12-02")!!.danish)
        assertTrue(on("2026-12-02")!!.snow)
        assertEquals("Glædelig jul!", on("2026-12-24")!!.danish)
        assertEquals("Glædelig jul!", on("2026-12-26")!!.danish)
        assertEquals("Snart er det nytår.", on("2026-12-27")!!.danish)
        assertEquals("Скоро Новий рік.", on("2026-12-30")!!.ukrainian)
        assertEquals("Snart er det jul.", on("2026-12-23")!!.danish)
        assertEquals("Godt nytår!", on("2026-12-31")!!.danish)
        assertEquals("Godt nytår!", on("2027-01-01")!!.danish)
        assertEquals("Godt nytår, og god vinter!", on("2027-01-06")!!.danish)
        assertNull(on("2027-01-07"))
        // Easter 2027 is 28 March: fastelavn seven weeks before, påske from Palm Sunday to Easter Monday.
        assertEquals("God fastelavn!", on("2027-02-07")!!.danish)
        assertNull(on("2027-03-20"))
        assertEquals("God påske!", on("2027-03-21")!!.danish)
        assertEquals("God påske!", on("2027-03-29")!!.danish)
        assertFalse(on("2027-03-29")!!.snow)
        assertNull(on("2027-03-30"))
        assertEquals("God sankthans!", on("2027-06-23")!!.danish)
        assertNull(on("2027-06-24"))
        assertNull(on("2027-08-15"))
    }
}
