package id.situs.quran

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** These read the real files of the app. */
class QuranTest {
    private fun file(name: String) = File("src/main/assets/quran/$name").readText()
    private val surahs = parseSurahs(file("surahs.json"))

    @Test fun `every file has every verse`() {
        assertEquals(114, surahs.size)
        assertEquals(6236, surahs.sumOf { it.ayat })
        for (name in listOf("arabic", "indonesia", "english", "latin", "latin-id")) {
            assertEquals(name, surahs.map { it.ayat }, parseVerses(file("$name.md").lineSequence()).map { it.size })
        }
    }

    @Test fun `the bismillah is split off every surah but 1 and 9`() {
        val arabic = parseVerses(file("arabic.md").lineSequence())
        val texts = surahs.map { surahText(it.no, arabic, arabic, arabic) }
        assertEquals(listOf(1, 9), texts.withIndex().filter { it.value.bismillah == null }.map { it.index + 1 })
        assertTrue(texts.all { t -> t.verses.all { it.arabic.isNotBlank() } })
        assertEquals("الٓمٓ", texts[1].verses[0].arabic)
        // nothing else of the text changes
        assertEquals(arabic[1].drop(1), texts[1].verses.drop(1).map { it.arabic })
    }

    @Test fun `search by name, meaning, number and verse`() {
        for (q in listOf("Al-Ma'idah", "al maidah", "ALMAIDAH")) assertEquals(q, listOf(5), surahs.search(q, Lang.ID).map { it.no })
        assertEquals(listOf(36), surahs.search("36", Lang.ID).map { it.no })
        assertEquals(listOf(2), surahs.search("sapi", Lang.ID).map { it.no })
        assertEquals(114, surahs.search("  ", Lang.EN).size)
        assertEquals(2 to 124, surahs.parseRef(" 2:124 ")?.let { it.surah.no to it.n })
        assertEquals(2 to 124, surahs.parseRef("2 124")?.let { it.surah.no to it.n })
        for (q in listOf("2:287", "115:1", "0:1", "2:0", "2", "yasin")) assertNull(q, surahs.parseRef(q))
    }

    @Test fun `neighbours cross into the next surah`() {
        fun near(no: Int, n: Int, step: Int) = surahs.neighbour(VerseRef(surahs[no - 1], n), step)?.let { it.surah.no to it.n }
        assertEquals(1 to 2, near(1, 1, 1))
        assertEquals(2 to 1, near(1, 7, 1))
        assertEquals(1 to 7, near(2, 1, -1))
        assertNull(near(1, 1, -1))
        assertNull(near(114, 6, 1))
    }

    @Test fun `addresses go both ways`() {
        for (r in listOf(Route.Home, Route.Shalat, Route.Read(surahs[95]), Route.Read(surahs[95], 5), Route.Picture(surahs[95], 1))) assertEquals(r, surahs.route(r.path))
        assertEquals("https://quran.situs.id/id/al-alaq/1", Route.Picture(surahs[95], 1).url(Lang.ID))
        assertEquals(Lang.EN to Route.Read(surahs[95], 5), surahs.link("https://quran.situs.id/en/al-alaq#ayat-5"))
        assertEquals(Lang.ID to Route.Picture(surahs[95], 1), surahs.link("https://quran.situs.id/id/al-alaq/1?x=1"))
        assertEquals(null to Route.Home, surahs.link("https://quran.situs.id"))
        assertEquals(Lang.ID to Route.Home, surahs.link("https://quran.situs.id/id/"))
        assertNull(surahs.link("https://quran.situs.id/id/al-alaq/20"))
        assertNull(surahs.link("https://quran.situs.id/id/nope"))
    }

    @Test fun `names of the audio files and the verse sign`() {
        assertEquals("https://quran-img.situs.id/voices_tanzil_net/002255.m4a", recitationUrl(2, 255))
        assertEquals("۝٢٥٥", endOfAyah(255))
    }
}
