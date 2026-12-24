package id.situs.quran

import android.content.Context
import androidx.core.content.edit
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The text of the Quran, from the app's own files (assets/quran, copied by tools/sync_data.sh). */
class QuranStore(private val context: Context) {
    val surahs: List<Surah> by lazy { parseSurahs(context.assets.open("quran/surahs.json").bufferedReader().use { it.readText() }) }

    private val files = HashMap<String, List<List<String>>>()
    private val lock = Mutex()

    private fun load(name: String) = files.getOrPut(name) { context.assets.open("quran/$name.md").bufferedReader().useLines { parseVerses(it) } }

    suspend fun read(surah: Surah, lang: Lang): SurahText = withContext(Dispatchers.IO) {
        lock.withLock {
            // the Latin line follows the language too: Indonesian style (Kemenag) or English style (Tanzil)
            if (lang == Lang.ID) surahText(surah.no, load("arabic"), load("latin-id"), load("indonesia"))
            else surahText(surah.no, load("arabic"), load("latin"), load("english"))
        }
    }
}

data class Place(val province: String, val city: String)

/** The reader's choices. Light unless they chose dark, like the site; Indonesian when the phone is, else English. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("quran", Context.MODE_PRIVATE)

    var dark: Boolean
        get() = prefs.getBoolean("dark", false)
        set(value) = prefs.edit { putBoolean("dark", value) }

    var lang: Lang
        get() = Lang.entries.find { it.code == prefs.getString("lang", null) } ?: if (Locale.getDefault().language in setOf("id", "in")) Lang.ID else Lang.EN
        set(value) = prefs.edit { putString("lang", value.code) }

    /** The city of the prayer times. */
    var place: Place?
        get() {
            return Place(prefs.getString("province", null) ?: return null, prefs.getString("city", null) ?: return null)
        }
        set(value) = prefs.edit {
            putString("province", value?.province)
            putString("city", value?.city)
        }
}
