package app.danskly.core.photo

import app.danskly.core.TestContent
import app.danskly.core.ai.AiTasks
import app.danskly.core.learning.WordFormsBuilder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoTextTest {

    private val content = TestContent.content
    private val photo = PhotoText(content.words, WordFormsBuilder(content))

    @Test
    fun splitKeepsReadingOrderAndDropsNumbersAndRepeats() {
        assertEquals(
            listOf("på", "mandag", "bliver", "vandet", "lukket", "fra", "kl", "til", "vand"),
            PhotoText.split("På mandag bliver vandet lukket fra kl. 8 til 12. Vand, VAND! i"),
        )
    }

    @Test
    fun splitJoinsWordsBrokenAtTheEndOfALine() {
        assertEquals(listOf("ulejligheden", "e-mail"), PhotoText.split("ulejlig-\n heden  e-mail -"))
    }

    @Test
    fun splitStopsAtALimit() {
        val text = (1..400).joinToString(" ") { "ord" + "a".repeat(it % 26 + 1) + it.toString().map { d -> 'a' + (d - '0') }.joinToString("") }
        assertEquals(PhotoText.MAX_WORDS, PhotoText.split(text).size)
    }

    @Test
    fun findsDictionaryWordsAlsoInOtherForms() {
        val found = photo.find("Kære beboere! Bøgerne er på biblioteket på mandag.").associate { it.text to it.known?.danish }
        assertEquals("bog", found["bøgerne"])
        assertEquals("mandag", found["mandag"])
        assertNull(found["beboere"])
        assertTrue("kære" in found)
    }

    @Test
    fun findsVerbsByTheirForms() {
        val found = photo.find("Hun gik hjem").associate { it.text to it.known?.danish }
        assertEquals("at gå", found["gik"])
    }

    @Test
    fun theDefaultReaderReadsNothing() {
        val error = runCatching { runBlocking { TextReader.NONE.read("content://x") } }.exceptionOrNull()
        assertTrue(error is UnsupportedOperationException)
    }

    @Test
    fun promptListsThePickedWordsAndTheText() {
        val prompt = AiTasks.photoWordsPrompt(listOf("beboere", "ulejligheden"), "Kære beboere! " + "x".repeat(3000))
        assertTrue(prompt.contains("beboere, ulejligheden"))
        assertTrue(prompt.contains("Kære beboere!"))
        assertTrue(prompt.length < 3000)
        val words = AiTasks.parseNewWords("""["en beboer|мешканець","at beklage|шкодувати"]""", "Мої слова")
        assertEquals(listOf("beboer", "at beklage"), words.map { it.danish })
    }
}
