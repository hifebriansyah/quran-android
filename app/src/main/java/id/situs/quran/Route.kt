package id.situs.quran

const val SITE = "https://quran.situs.id"

/** Where the reader is. Each one is a page of the site, so [path] is also its address there (after the language). */
sealed interface Route {
    val path: String

    data object Home : Route {
        override val path = ""
    }

    data object Shalat : Route {
        override val path = "/shalat"
    }

    data class Read(val surah: Surah, val verse: Int? = null) : Route {
        override val path = "/${surah.slug}" + if (verse == null) "" else "#ayat-$verse"
    }

    /** The picture of one verse. */
    data class Picture(val surah: Surah, val verse: Int) : Route {
        override val path = "/${surah.slug}/$verse"
    }
}

fun Route.url(lang: Lang) = "$SITE/${lang.code}$path"

/** The opposite of [Route.path]: null when there is no such page. */
fun List<Surah>.route(path: String): Route? {
    val (page, hash) = path.split("#", limit = 2).let { it[0] to it.getOrNull(1) }
    val parts = page.split("/").filter { it.isNotEmpty() }
    if (parts.isEmpty()) return Route.Home
    if (parts == listOf("shalat")) return Route.Shalat
    val surah = find { it.slug == parts[0] } ?: return null
    fun verse(s: String?) = s?.toIntOrNull()?.takeIf { it in 1..surah.ayat }
    return when (parts.size) {
        1 -> Route.Read(surah, verse(hash?.removePrefix("ayat-")))
        2 -> verse(parts[1])?.let { Route.Picture(surah, it) }
        else -> null
    }
}

/** An address of the site, e.g. https://quran.situs.id/en/al-alaq/1: the language in it (if any) and the page. */
fun List<Surah>.link(url: String): Pair<Lang?, Route>? {
    val path = url.substringAfter("://").substringAfter('/', "").substringBefore('?')
    val first = path.substringBefore('/').substringBefore('#')
    val lang = Lang.entries.find { it.code == first }
    return route(if (lang == null) path else path.removePrefix(first))?.let { lang to it }
}
