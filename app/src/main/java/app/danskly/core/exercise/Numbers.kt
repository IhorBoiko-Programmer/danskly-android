package app.danskly.core.exercise

import kotlin.random.Random

/** Danish numbers in words: the counting by twenties (halvtreds = 50) that makes them hard to hear. */
object DanishNumbers {
    private val small = listOf(
        "nul", "en", "to", "tre", "fire", "fem", "seks", "syv", "otte", "ni", "ti",
        "elleve", "tolv", "tretten", "fjorten", "femten", "seksten", "sytten", "atten", "nitten",
    )
    private val tens = mapOf(2 to "tyve", 3 to "tredive", 4 to "fyrre", 5 to "halvtreds", 6 to "tres", 7 to "halvfjerds", 8 to "firs", 9 to "halvfems")

    /** 0–99999 in words: 47 → syvogfyrre, 127 → et hundrede og syvogtyve, 1005 → et tusind og fem. */
    fun words(n: Int): String {
        require(n in 0..MAX) { "out of range: $n" }
        if (n < 100) return belowHundred(n)
        val parts = mutableListOf<String>()
        val thousands = n / 1000
        val hundreds = n / 100 % 10
        val rest = n % 100
        if (thousands > 0) parts += "${if (thousands == 1) "et" else belowHundred(thousands)} tusind"
        if (hundreds > 0) parts += "${if (hundreds == 1) "et" else small[hundreds]} hundrede"
        if (rest > 0) parts += "og ${belowHundred(rest)}"
        return parts.joinToString(" ")
    }

    private fun belowHundred(n: Int): String = when {
        n < 20 -> small[n]
        n % 10 == 0 -> tens.getValue(n / 10)
        else -> "${small[n % 10]}og${tens.getValue(n / 10)}"
    }

    /** A year as Danes say it: 1995 → nitten hundrede og femoghalvfems, 2026 → to tusind og seksogtyve. */
    fun year(y: Int): String =
        if (y in 1100..1999) "${belowHundred(y / 100)} hundrede${if (y % 100 > 0) " og ${belowHundred(y % 100)}" else ""}" else words(y)

    private val ordinals = listOf(
        "første", "anden", "tredje", "fjerde", "femte", "sjette", "syvende", "ottende", "niende", "tiende",
        "ellevte", "tolvte", "trettende", "fjortende", "femtende", "sekstende", "syttende", "attende", "nittende", "tyvende",
    )

    /** 1–31 as an ordinal: 1 → første, 23 → treogtyvende, 31 → enogtredivte. */
    fun ordinal(n: Int): String = when {
        n in 1..20 -> ordinals[n - 1]
        n == 30 -> "tredivte"
        n in 21..29 -> "${small[n % 10]}ogtyvende"
        n == 31 -> "enogtredivte"
        else -> throw IllegalArgumentException("out of range: $n")
    }

    val months = listOf("januar", "februar", "marts", "april", "maj", "juni", "juli", "august", "september", "oktober", "november", "december")

    private fun hour(h: Int): String = if (h == 1) "et" else small[h]

    /** A clock time the everyday way: 8:15 → kvart over otte, 2:30 → halv tre, 4:50 → ti minutter i fem. */
    fun time(h: Int, m: Int): String {
        val next = h % 12 + 1
        return when (m) {
            0 -> "klokken ${hour(h)}"
            15 -> "kvart over ${hour(h)}"
            30 -> "halv ${hour(next)}"
            45 -> "kvart i ${hour(next)}"
            25 -> "fem minutter i halv ${hour(next)}"
            35 -> "fem minutter over halv ${hour(next)}"
            in 1..29 -> "${small.getOrElse(m) { belowHundred(m) }} minutter over ${hour(h)}"
            else -> "${belowHundred(60 - m)} minutter i ${hour(next)}"
        }
    }

    const val MAX = 99_999
}

/** What the learner hears in the numbers game. */
enum class NumberKind(val title: String, val hint: String) {
    NUMBER("Числа", "Напиши число цифрами, наприклад 57"),
    PRICE("Ціни", "Напиши ціну, наприклад 49,95"),
    TIME("Час", "Напиши час, наприклад 8.15"),
    DATE("Дати", "Напиши дату: день і місяць, наприклад 23.3"),
    PHONE("Телефон", "Напиши номер цифрами"),
    YEAR("Роки", "Напиши рік, наприклад 1995"),
}

/** One item: what is spoken (in words), how it is written and the numbers the answer must contain. */
data class NumberItem(val kind: NumberKind, val spoken: String, val written: String, val numbers: List<Int>)

/** Makes numbers to listen to and checks what the learner typed. */
class NumberDrill(private val random: Random) {

    fun next(kind: NumberKind? = null): NumberItem = when (kind ?: NumberKind.entries.random(random)) {
        NumberKind.NUMBER -> number()
        NumberKind.PRICE -> price()
        NumberKind.TIME -> time()
        NumberKind.DATE -> date()
        NumberKind.PHONE -> phone()
        NumberKind.YEAR -> year()
    }

    private fun number(): NumberItem {
        // Mostly the tricky 20–99, sometimes hundreds and thousands.
        val n = when (random.nextInt(10)) {
            in 0..5 -> random.nextInt(21, 100)
            in 6..7 -> random.nextInt(100, 1000)
            else -> random.nextInt(1000, 10_000)
        }
        return NumberItem(NumberKind.NUMBER, DanishNumbers.words(n), "$n", listOf(n))
    }

    private fun price(): NumberItem {
        val kroner = random.nextInt(5, 500)
        return if (random.nextBoolean()) {
            NumberItem(NumberKind.PRICE, "${DanishNumbers.words(kroner)} kroner", "$kroner kr.", listOf(kroner))
        } else {
            val ore = listOf(25, 50, 75, 95).random(random)
            NumberItem(NumberKind.PRICE, "${DanishNumbers.words(kroner)} kroner og ${DanishNumbers.words(ore)} øre", "$kroner,$ore kr.", listOf(kroner, ore))
        }
    }

    private fun time(): NumberItem {
        val h = random.nextInt(1, 13)
        val m = random.nextInt(12) * 5
        return NumberItem(NumberKind.TIME, DanishNumbers.time(h, m), "$h.${m.toString().padStart(2, '0')}", listOf(h, m))
    }

    private fun date(): NumberItem {
        val month = random.nextInt(1, 13)
        val day = random.nextInt(1, if (month == 2) 29 else 31)
        return NumberItem(NumberKind.DATE, "den ${DanishNumbers.ordinal(day)} ${DanishNumbers.months[month - 1]}", "$day.$month", listOf(day, month))
    }

    private fun phone(): NumberItem {
        // Danish numbers are read in pairs: 20 45 67 89 → tyve, femogfyrre, syvogtres, niogfirs.
        val pairs = List(PHONE_PAIRS) { random.nextInt(10, 100) }
        return NumberItem(NumberKind.PHONE, pairs.joinToString(", ") { DanishNumbers.words(it) }, pairs.joinToString(" "), pairs)
    }

    private fun year(): NumberItem {
        val y = if (random.nextBoolean()) random.nextInt(1950, 2000) else random.nextInt(2000, 2031)
        return NumberItem(NumberKind.YEAR, DanishNumbers.year(y), "$y", listOf(y))
    }

    companion object {
        private const val PHONE_PAIRS = 4

        /**
         * Whether [typed] is [item]. Any separators are fine (8.15, 8:15, 8 15); a time may be on the
         * 24-hour clock (20.15 for kvart over otte), a price may leave out ",00", a phone number may be typed
         * without spaces and a date may have a year or leading zeros.
         */
        fun isRight(item: NumberItem, typed: String): Boolean {
            val parts = Regex("\\d+").findAll(typed).map { it.value }.toList()
            // A run of digits too long for a number (a phone number typed with a slip) is just a wrong number.
            val numbers = parts.map { it.toIntOrNull() ?: -1 }
            return when (item.kind) {
                NumberKind.NUMBER, NumberKind.YEAR -> numbers == item.numbers
                NumberKind.PRICE -> numbers == item.numbers || (item.numbers.size == 1 && numbers == item.numbers + 0)
                NumberKind.TIME -> {
                    val (h, m) = item.numbers
                    val hm = if (parts.size == 1 && parts[0].length in 3..4) listOf(parts[0].dropLast(2).toInt(), parts[0].takeLast(2).toInt()) else numbers
                    hm.size == 2 && hm[0] % 12 == h % 12 && hm[1] == m
                }
                NumberKind.DATE -> numbers.size >= 2 && numbers.take(2) == item.numbers
                NumberKind.PHONE -> parts.joinToString("") == item.numbers.joinToString("")
            }
        }
    }
}
