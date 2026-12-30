package app.danskly.core.learning

import java.time.LocalDate
import java.time.Month

/** A Danish holiday or season the home screen greets the learner with, in Danish with a translation. */
data class Season(val emoji: String, val danish: String, val ukrainian: String, val snow: Boolean)

/** Which greeting (and whether falling snow) fits a day. Danish holidays, so the learner meets their words too. */
object Seasons {

    fun of(day: LocalDate): Season? {
        val easter = easter(day.year)
        return when {
            day.month == Month.DECEMBER && day.dayOfMonth in 24..26 -> Season("🎄", "Glædelig jul!", "Веселого Різдва!", snow = true)
            day.month == Month.DECEMBER && day.dayOfMonth == 31 || day.month == Month.JANUARY && day.dayOfMonth == 1 ->
                Season("🎆", "Godt nytår!", "З Новим роком!", snow = true)
            day.month == Month.DECEMBER && day.dayOfMonth > CHRISTMAS_LAST -> Season("🎆", "Snart er det nytår.", "Скоро Новий рік.", snow = true)
            day.month == Month.DECEMBER -> Season("🎄", "Snart er det jul.", "Скоро Різдво.", snow = true)
            day.month == Month.JANUARY && day.dayOfMonth <= SNOW_UNTIL -> Season("❄️", "Godt nytår, og god vinter!", "З Новим роком і гарної зими!", snow = true)
            day == easter.minusDays(FASTELAVN_BEFORE_EASTER) -> Season("🎭", "God fastelavn!", "Гарного Фастелавну (данського карнавалу)!", snow = false)
            !day.isBefore(easter.minusDays(PALM_SUNDAY_BEFORE)) && !day.isAfter(easter.plusDays(1)) -> Season("🐣", "God påske!", "Веселого Великодня!", snow = false)
            day.month == Month.JUNE && day.dayOfMonth == MIDSUMMER_EVE -> Season("🔥", "God sankthans!", "Гарного свята Сонцестояння (Sankthans)!", snow = false)
            else -> null
        }
    }

    /** Easter Sunday in the Gregorian calendar (the "anonymous" algorithm), as Denmark celebrates it. */
    fun easter(year: Int): LocalDate {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = (h + l - 7 * m + 114) % 31 + 1
        return LocalDate.of(year, month, day)
    }

    private const val SNOW_UNTIL = 6
    private const val CHRISTMAS_LAST = 26
    private const val FASTELAVN_BEFORE_EASTER = 49L
    private const val PALM_SUNDAY_BEFORE = 7L
    private const val MIDSUMMER_EVE = 23
}
