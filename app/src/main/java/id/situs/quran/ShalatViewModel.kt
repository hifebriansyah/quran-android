package id.situs.quran

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class ShalatViewModel(app: Application) : AndroidViewModel(app) {
    private val settings = Settings(app)
    private val store = ShalatStore(app)

    var provinces by mutableStateOf<List<Province>>(emptyList())
        private set
    var place by mutableStateOf(settings.place ?: JAKARTA)
        private set
    var month by mutableStateOf(YearMonth.now().let { it.withYear(it.year.coerceIn(SHALAT_YEARS)) })
        private set

    /** every day that is loaded: this year's and the shown year's */
    var days by mutableStateOf<Map<LocalDate, Day>>(emptyMap())
        private set
    var loading by mutableStateOf(true)
        private set
    var failed by mutableStateOf(false)
        private set
    var locating by mutableStateOf(false)
        private set

    private var job: Job? = null

    init {
        load()
    }

    val cities: List<City> get() = provinces.find { it.name == place.province }?.cities.orEmpty()

    fun choose(province: Province) {
        if (province.name != place.province) go(Place(province.name, province.cities.find { it.name == JAKARTA.city }?.name ?: province.cities.first().name))
    }

    fun choose(city: City) = go(place.copy(city = city.name))

    fun choose(month: YearMonth) {
        this.month = month
        load()
    }

    private fun go(next: Place) {
        place = next
        settings.place = next
        days = emptyMap()
        load()
    }

    /** [fresh] downloads again what is already on the phone. */
    fun load(fresh: Boolean = false) {
        job?.cancel()
        loading = true
        failed = false
        job = viewModelScope.launch {
            try {
                if (provinces.isEmpty() || fresh) provinces = store.provinces(fresh)
                val province = provinces.find { it.name == place.province }
                val city = province?.cities?.find { it.name == place.city } ?: throw IOException("unknown place")
                val today = LocalDate.now()
                // tomorrow too: on 31 December the count is to a time of the next year
                val years = setOf(month.year, today.year, today.plusDays(1).year).filter { it in SHALAT_YEARS }
                days = years.map { store.year(province, city, it, fresh) }.reduce { a, b -> a + b }
            } catch (_: IOException) {
                failed = true
            }
            loading = false
        }
    }

    /** Asks the phone where it is; [notFound] when that gives no city. */
    fun locate(notFound: () -> Unit) {
        if (locating) return
        locating = true
        viewModelScope.launch {
            val found = try {
                if (provinces.isEmpty()) provinces = store.provinces()
                store.locate(provinces)
            } catch (_: IOException) {
                null
            }
            locating = false
            if (found == null) notFound() else go(found)
        }
    }
}
