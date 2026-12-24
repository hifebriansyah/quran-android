package id.situs.quran

import java.text.Normalizer
import java.util.Locale
import org.json.JSONObject

enum class Lang(val code: String) {
    ID("id"), EN("en");

    val locale: Locale get() = Locale.forLanguageTag(code)
}

data class Surah(
    val no: Int,
    val slug: String,
    val name: String,
    val arabic: String,
    val meaningId: String,
    val meaningEn: String,
    val meccan: Boolean,
    val ayat: Int,
    /** the order of revelation */
    val order: Int,
    /** the juz it starts in */
    val juz: Int,
) {
    fun meaning(lang: Lang) = if (lang == Lang.ID) meaningId else meaningEn
}

data class Verse(val n: Int, val arabic: String, val latin: String, val text: String)

data class SurahText(val bismillah: String?, val verses: List<Verse>)

data class VerseRef(val surah: Surah, val n: Int)

fun parseSurahs(json: String): List<Surah> {
    val list = JSONObject(json).getJSONArray("surahs")
    return List(list.length()) { i ->
        val s = list.getJSONObject(i)
        val meaning = s.getJSONObject("meaning")
        Surah(
            s.getInt("no"), s.getString("slug"), s.getString("name"), s.getString("arabic"), meaning.getString("id"), meaning.getString("en"),
            s.getString("type") == "meccan", s.getInt("ayat"), s.getInt("order"), s.getInt("juz"),
        )
    }
}

/** A data file has one line per verse, "<surah>:<verse> <text>"; every other line (the title, the copyright) is skipped. Index 0 is surah 1. */
fun parseVerses(lines: Sequence<String>): List<List<String>> {
    val surahs = ArrayList<ArrayList<String>>(114)
    for (line in lines) {
        if (line.isEmpty() || line[0] !in '0'..'9') continue
        val colon = line.indexOf(':')
        val space = line.indexOf(' ')
        if (colon < 1 || space < colon) continue
        val surah = line.substring(0, colon).toIntOrNull() ?: continue
        val verse = line.substring(colon + 1, space).toIntOrNull() ?: continue
        while (surahs.size < surah) surahs += ArrayList<String>()
        check(surahs[surah - 1].size == verse - 1) { "verse $surah:$verse is out of order" }
        surahs[surah - 1] += line.substring(space + 1)
    }
    return surahs
}

private val MARKS = Regex("""\p{M}""")
private fun letters(words: List<String>) = words.joinToString(" ") { it.replace(MARKS, "") }

/**
 * Tanzil's Arabic file puts the bismillah in front of verse 1 of every surah except 1 (where it is verse 1) and 9 (which has none).
 * The app shows it once, above the verses, so the first four words are split off here. Words are compared without marks: in surahs 95
 * and 97 Tanzil's copy has an extra shadda on the first word.
 */
fun surahText(no: Int, arabic: List<List<String>>, latin: List<List<String>>, text: List<List<String>>): SurahText {
    val bismillah = arabic[0][0]
    val split = no != 1 && no != 9
    val verses = arabic[no - 1].mapIndexed { i, line ->
        val shown = if (i == 0 && split) {
            val words = line.split(" ")
            check(letters(words.take(4)) == letters(bismillah.split(" "))) { "surah $no does not start with the bismillah" }
            words.drop(4).joinToString(" ")
        } else line
        Verse(i + 1, shown, latin[no - 1][i], text[no - 1][i])
    }
    return SurahText(if (split) bismillah else null, verses)
}

/** The verse before (-1) or after (1) this one, going on into the next surah and back into the previous one. */
fun List<Surah>.neighbour(ref: VerseRef, step: Int): VerseRef? {
    val n = ref.n + step
    if (n in 1..ref.surah.ayat) return VerseRef(ref.surah, n)
    val other = getOrNull(ref.surah.no - 1 + step) ?: return null
    return VerseRef(other, if (step > 0) 1 else other.ayat)
}

private val REF = Regex("""([0-9]{1,3})\s*[:\s.]\s*([0-9]{1,3})""")
private val OTHER = Regex("[^a-z0-9]")

/** "2:124" or "2 124": a surah and a verse that exists. */
fun List<Surah>.parseRef(query: String): VerseRef? {
    val (no, n) = REF.matchEntire(query.trim())?.destructured ?: return null
    val surah = getOrNull(no.toInt() - 1) ?: return null
    return if (n.toInt() in 1..surah.ayat) VerseRef(surah, n.toInt()) else null
}

/** "Al-Ma'idah", "al-maidah", "Al Maidah" and "almaidah" all look the same to the search. */
private fun plain(s: String) = Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFKD).replace(OTHER, "")

/** Surahs matching what was typed: a number (36), or part of the name or the meaning. */
fun List<Surah>.search(query: String, lang: Lang): List<Surah> {
    val q = query.trim()
    if (q.isEmpty()) return this
    if (q.all { it in '0'..'9' }) return filter { it.no.toString() == q }
    val needle = plain(q)
    if (needle.isEmpty()) return this
    return filter { s -> listOf(s.name, s.slug, s.meaning(lang), s.meaningEn).any { needle in plain(it) } }
}

/** The verse number in the "end of ayah" sign: the Quran font draws the Arabic-Indic digits after U+06DD inside the circle. */
fun endOfAyah(n: Int) = "\u06DD" + n.toString().map { '\u0660' + (it - '0') }.joinToString("")
