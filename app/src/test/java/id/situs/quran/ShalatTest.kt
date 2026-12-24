package id.situs.quran

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShalatTest {
    private fun row(n: Int, imsak: String) =
        """{"tanggal":$n,"tanggal_lengkap":"2026-01-0$n","hari":"Kamis","imsak":"$imsak","subuh":"05:21","terbit":"06:39","dhuha":"07:08","dzuhur":"12:42","ashar":"16:05","maghrib":"18:39","isya":"19:53"}"""

    private val year = parseYear("""{"1":[${row(1, "05:11")},${row(2, "05:12")}],"2":[${row(1, "05:20")}]}""", 2026)
    private val today = year.getValue(LocalDate.of(2026, 1, 1))
    private val tomorrow = year.getValue(LocalDate.of(2026, 1, 2))
    private fun at(h: Int, m: Int, s: Int = 0) = nextPrayer(LocalDateTime.of(2026, 1, 1, h, m, s), today, tomorrow)

    @Test fun `reads a year`() {
        assertEquals(2, year.month(YearMonth.of(2026, 1)).size)
        assertEquals(LocalTime.of(12, 42), today.times[Prayer.DZUHUR])
    }

    @Test fun `next prayer and countdown`() {
        at(4, 0).let { assertEquals(Prayer.IMSAK to null, it.prayer to it.current) }
        at(12, 41, 30).let {
            assertEquals(Prayer.DZUHUR to Prayer.DHUHA, it.prayer to it.current)
            assertEquals("00:00:30", countdown(it.left))
        }
        assertEquals(Prayer.ASHAR, at(12, 42).prayer) // at the minute itself, it has begun
        at(20, 0).let {
            assertEquals(Prayer.IMSAK to Prayer.ISYA, it.prayer to it.current)
            assertEquals(true, it.tomorrow)
            assertEquals("09:12:00", countdown(it.left)) // tomorrow's own time
        }
    }

    private fun province(name: String, vararg cities: String) = Province(name, name, cities.map { City(it, it) })
    private val provinces = listOf(
        province("DI Yogyakarta", "Kab. Bantul", "Kota Yogyakarta"),
        province("DKI Jakarta", "Kab. Kepulauan Seribu", "Kota Jakarta"),
        province("Jawa Barat", "Kab. Bandung", "Kab. Bandung Barat", "Kab. Bogor", "Kota Bandung", "Kota Bogor"),
        province("Papua", "Kota Jayapura"),
        province("Papua Barat", "Kab. Manokwari"),
    )

    private fun city(lat: Double, lon: Double, province: String?, vararg cities: String) = provinces.placeAt(lat, lon, listOfNotNull(province), cities.toList())?.city

    @Test fun `a position becomes a city of the list`() {
        assertEquals("Kota Bogor", city(-6.6, 106.8, "Jawa Barat", "Kota Bogor"))
        assertEquals("Kab. Bogor", city(-6.5, 106.9, "Jawa Barat", "Kabupaten Bogor"))
        assertEquals("Kab. Bandung Barat", city(-6.8, 107.4, "West Java", "West Bandung Regency", "Kabupaten Bandung Barat"))
        assertEquals("Kota Bandung", city(-6.9, 107.6, "Jawa Barat", "Bandung City"))
        assertEquals("Kota Jakarta", city(-6.26, 106.8, "Daerah Khusus Ibukota Jakarta", "Kota Jakarta Selatan"))
        assertEquals("Kab. Kepulauan Seribu", city(-5.8, 106.5, "DKI Jakarta", "Kabupaten Administrasi Kepulauan Seribu"))
        assertEquals("Kab. Bantul", city(-7.88, 110.3, "Daerah Istimewa Yogyakarta", "Kabupaten Bantul"))
        assertEquals("Kota Jayapura", city(-2.5, 140.7, "Papua", "Kota Jayapura"))
    }

    @Test fun `without a geocoder the nearest city is taken, and nothing outside Indonesia`() {
        assertEquals("Kota Bandung", city(-6.92, 107.61, null))
        assertNull(city(1.35, 103.8 + 40, null))
        assertNull(city(51.5, 0.0, "England", "London"))
    }
}
