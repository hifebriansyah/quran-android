package id.situs.quran

import java.text.Normalizer
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import org.json.JSONArray
import org.json.JSONObject

// Prayer times of Bimas Islam Kemenag RI (through equran.id), one file per city and year in the site's bucket.

/** The years the source publishes. */
val SHALAT_YEARS = 2026..2028

val JAKARTA = Place("DKI Jakarta", "Kota Jakarta")

enum class Prayer { IMSAK, SUBUH, TERBIT, DHUHA, DZUHUR, ASHAR, MAGHRIB, ISYA }

data class City(val name: String, val slug: String)
data class Province(val name: String, val slug: String, val cities: List<City>)
data class Day(val date: LocalDate, val times: Map<Prayer, LocalTime>)

fun parseProvinces(json: String): List<Province> {
    fun JSONArray.objects() = List(length()) { getJSONObject(it) }
    return JSONArray(json).objects().map { p -> Province(p.getString("name"), p.getString("slug"), p.getJSONArray("kabkota").objects().map { City(it.getString("name"), it.getString("slug")) }) }
}

/** {"1": [{"tanggal": 1, "imsak": "05:11", ...}, ...], "2": ...}: every day of the year, in order. */
fun parseYear(json: String, year: Int): Map<LocalDate, Day> {
    val months = JSONObject(json)
    val days = sortedMapOf<LocalDate, Day>()
    for (month in months.keys()) {
        val list = months.getJSONArray(month)
        for (i in 0 until list.length()) {
            val o = list.getJSONObject(i)
            val date = LocalDate.of(year, month.toInt(), o.getInt("tanggal"))
            days[date] = Day(date, Prayer.entries.associateWith { LocalTime.parse(o.getString(it.name.lowercase(Locale.ROOT))) })
        }
    }
    return days
}

fun Map<LocalDate, Day>.month(month: YearMonth): List<Day> = values.filter { YearMonth.from(it.date) == month }

/** [current] is the time we are in now: null before Imsak. */
data class NextPrayer(val prayer: Prayer, val at: LocalTime, val tomorrow: Boolean, val left: Duration, val current: Prayer?)

/** After Isya the count is to tomorrow's Imsak ([tomorrow] is null at the end of the last year: then today's time is used). */
fun nextPrayer(now: LocalDateTime, today: Day, tomorrow: Day?): NextPrayer {
    val next = Prayer.entries.find { today.times.getValue(it) > now.toLocalTime() }
    val prayer = next ?: Prayer.IMSAK
    val at = (if (next == null) tomorrow ?: today else today).times.getValue(prayer)
    val moment = now.toLocalDate().plusDays(if (next == null) 1 else 0).atTime(at)
    val current = if (next == null) Prayer.ISYA else Prayer.entries.getOrNull(next.ordinal - 1)
    return NextPrayer(prayer, at, next == null, Duration.between(now, moment), current)
}

fun countdown(left: Duration): String = left.seconds.coerceAtLeast(0).let { String.format(Locale.ROOT, "%02d:%02d:%02d", it / 3600, it / 60 % 60, it % 60) }

// From a position to a city of the list. The phone's geocoder names the place; its names ("Kota Bandung", "Bandung City", "Kabupaten Bogor")
// are matched with the list's ("Kota Bandung", "Kab. Bogor"). Without a geocoder the nearest of the cities below is taken.

private val OTHER = Regex("[^a-z0-9]+")
private val PREFIX = Regex("^(provinsi|daerah khusus ibukota|dki|daerah istimewa|di|kabupaten|kab|kota administrasi|kota) ")
private val SUFFIX = Regex(" (city|regency|province)$")

private fun norm(s: String) = Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFKD).replace(OTHER, " ").trim()
private fun core(s: String) = norm(s).replace(PREFIX, "").replace(SUFFIX, "").trim()

private fun <T> List<T>.matching(names: List<String>, name: (T) -> String): T? {
    val wanted = names.map(::norm).filter { it.isNotEmpty() }
    for (w in wanted) {
        val same = filter { core(name(it)) == core(w) }
        // "Kota Bogor" and "Kab. Bogor" differ only in the prefix; without one, a position is most often in the city
        val regency = "kab" in w || "regency" in w
        (same.find { norm(name(it)).startsWith("kab") == regency } ?: same.firstOrNull())?.let { return it }
    }
    // no exact name: one that holds the other
    return wanted.map(::core).filter { it.length >= 4 }.firstNotNullOfOrNull { w -> find { val c = core(name(it)); c.length >= 4 && (w in c || c in w) } }
}

/** The names a geocoder gave, the most precise first; null when the position is outside Indonesia. */
fun List<Province>.placeAt(lat: Double, lon: Double, provinces: List<String>, cities: List<String>): Place? {
    if (lat !in -11.5..6.5 || lon !in 94.5..141.5) return null
    val near = ANCHORS.minBy { a ->
        val x = (lon - a.lon) * cos((lat + a.lat) * PI / 360)
        (lat - a.lat) * (lat - a.lat) + x * x
    }
    val province = matching(provinces) { it.name } ?: matching(listOf(near.province)) { it.name } ?: return null
    // Jakarta is one city in the list, except for its islands
    if ("jakarta" in norm(province.name)) {
        val islands = cities.any { "seribu" in norm(it) || "thousand islands" in norm(it) }
        val city = province.cities.find { ("seribu" in norm(it.name)) == islands } ?: province.cities.first()
        return Place(province.name, city.name)
    }
    val fallback = if (near.province == province.name) listOf(near.city) else emptyList()
    val city = province.cities.matching(cities + fallback) { it.name } ?: province.cities.firstOrNull() ?: return null
    return Place(province.name, city.name)
}

private class Anchor(val lat: Double, val lon: Double, val province: String, val city: String)

private val ANCHORS = listOf(
    Anchor(-6.2088, 106.8456, "DKI Jakarta", "Kota Jakarta"),
    Anchor(-5.7985, 106.5072, "DKI Jakarta", "Kab. Kepulauan Seribu"),
    Anchor(-6.5971, 106.806, "Jawa Barat", "Kota Bogor"),
    Anchor(-6.4025, 106.7942, "Jawa Barat", "Kota Depok"),
    Anchor(-6.2383, 106.9756, "Jawa Barat", "Kota Bekasi"),
    Anchor(-6.9175, 107.6191, "Jawa Barat", "Kota Bandung"),
    Anchor(-6.8722, 107.5425, "Jawa Barat", "Kota Cimahi"),
    Anchor(-6.732, 108.5523, "Jawa Barat", "Kota Cirebon"),
    Anchor(-6.9277, 106.93, "Jawa Barat", "Kota Sukabumi"),
    Anchor(-7.3274, 108.2207, "Jawa Barat", "Kota Tasikmalaya"),
    Anchor(-6.1783, 106.6319, "Banten", "Kota Tangerang"),
    Anchor(-6.2886, 106.7179, "Banten", "Kota Tangerang Selatan"),
    Anchor(-6.1104, 106.163, "Banten", "Kota Serang"),
    Anchor(-6.0025, 106.0111, "Banten", "Kota Cilegon"),
    Anchor(-6.9667, 110.4167, "Jawa Tengah", "Kota Semarang"),
    Anchor(-7.5755, 110.8243, "Jawa Tengah", "Kota Surakarta"),
    Anchor(-7.4797, 110.2177, "Jawa Tengah", "Kota Magelang"),
    Anchor(-6.8898, 109.6746, "Jawa Tengah", "Kota Pekalongan"),
    Anchor(-6.8694, 109.1402, "Jawa Tengah", "Kota Tegal"),
    Anchor(-7.7956, 110.3695, "DI Yogyakarta", "Kota Yogyakarta"),
    Anchor(-7.7156, 110.3556, "DI Yogyakarta", "Kab. Sleman"),
    Anchor(-7.8878, 110.3289, "DI Yogyakarta", "Kab. Bantul"),
    Anchor(-7.2575, 112.7521, "Jawa Timur", "Kota Surabaya"),
    Anchor(-7.9666, 112.6326, "Jawa Timur", "Kota Malang"),
    Anchor(-7.4478, 112.7183, "Jawa Timur", "Kab. Sidoarjo"),
    Anchor(-7.1566, 112.6555, "Jawa Timur", "Kab. Gresik"),
    Anchor(-7.8166, 112.0114, "Jawa Timur", "Kota Kediri"),
    Anchor(5.5483, 95.3238, "Aceh", "Kota Banda Aceh"),
    Anchor(3.5952, 98.6722, "Sumatera Utara", "Kota Medan"),
    Anchor(-0.9471, 100.4172, "Sumatera Barat", "Kota Padang"),
    Anchor(0.5071, 101.4478, "Riau", "Kota Pekanbaru"),
    Anchor(1.0456, 104.0305, "Kepulauan Riau", "Kota Batam"),
    Anchor(0.9186, 104.4581, "Kepulauan Riau", "Kota Tanjungpinang"),
    Anchor(-1.6101, 103.6131, "Jambi", "Kota Jambi"),
    Anchor(-2.9761, 104.7754, "Sumatera Selatan", "Kota Palembang"),
    Anchor(-2.1316, 106.1169, "Kepulauan Bangka Belitung", "Kota Pangkalpinang"),
    Anchor(-3.7928, 102.2608, "Bengkulu", "Kota Bengkulu"),
    Anchor(-5.4292, 105.261, "Lampung", "Kota Bandar Lampung"),
    Anchor(-8.6705, 115.2126, "Bali", "Kota Denpasar"),
    Anchor(-8.5833, 116.1167, "Nusa Tenggara Barat", "Kota Mataram"),
    Anchor(-10.1772, 123.607, "Nusa Tenggara Timur", "Kota Kupang"),
    Anchor(-0.0263, 109.3425, "Kalimantan Barat", "Kota Pontianak"),
    Anchor(-2.2161, 113.9135, "Kalimantan Tengah", "Kota Palangkaraya"),
    Anchor(-3.3194, 114.5908, "Kalimantan Selatan", "Kota Banjarmasin"),
    Anchor(-0.5022, 117.1536, "Kalimantan Timur", "Kota Samarinda"),
    Anchor(-1.2379, 116.8529, "Kalimantan Timur", "Kota Balikpapan"),
    Anchor(3.3333, 117.6, "Kalimantan Utara", "Kota Tarakan"),
    Anchor(1.4748, 124.8421, "Sulawesi Utara", "Kota Manado"),
    Anchor(0.5435, 123.0568, "Gorontalo", "Kota Gorontalo"),
    Anchor(-0.8917, 119.8707, "Sulawesi Tengah", "Kota Palu"),
    Anchor(-2.6747, 118.8885, "Sulawesi Barat", "Kab. Mamuju"),
    Anchor(-5.1477, 119.4327, "Sulawesi Selatan", "Kota Makassar"),
    Anchor(-3.9985, 122.513, "Sulawesi Tenggara", "Kota Kendari"),
    Anchor(-3.6954, 128.1814, "Maluku", "Kota Ambon"),
    Anchor(0.7893, 127.3842, "Maluku Utara", "Kota Ternate"),
    Anchor(-0.8615, 134.062, "Papua Barat", "Kab. Manokwari"),
    Anchor(-0.8762, 131.2558, "Papua Barat Daya", "Kota Sorong"),
    Anchor(-2.5337, 140.7181, "Papua", "Kota Jayapura"),
)
