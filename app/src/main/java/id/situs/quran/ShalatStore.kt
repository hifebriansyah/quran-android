package id.situs.quran

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONException

private const val BASE = "https://quran-img.situs.id/shalat_schedule"

/** Reads the prayer times and keeps the files on the phone, so a city that was opened once works without a connection. */
class ShalatStore(private val context: Context) {
    private val folder = File(context.filesDir, "shalat")

    suspend fun provinces(fresh: Boolean = false): List<Province> = read("wilayah.json", fresh, ::parseProvinces)

    suspend fun year(province: Province, city: City, year: Int, fresh: Boolean = false): Map<LocalDate, Day> =
        read("${province.slug}/${city.slug}/$year.json", fresh) { parseYear(it, year) }

    /** The saved file, or the bucket's when there is none or a [fresh] one is wanted. A file is only saved once it could be read. */
    private suspend fun <T> read(path: String, fresh: Boolean, parse: (String) -> T): T = withContext(Dispatchers.IO) {
        val file = File(folder, path)
        if (!fresh && file.exists()) runCatching { parse(file.readText()) }.onSuccess { return@withContext it }
        val text = download("$BASE/$path")
        val result = try {
            parse(text)
        } catch (e: JSONException) {
            throw IOException("unreadable: $path", e)
        }
        file.parentFile?.mkdirs()
        val part = File(file.path + ".part")
        part.writeText(text)
        part.renameTo(file)
        result
    }

    private fun download(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            if (conn.responseCode != 200) throw IOException("HTTP ${conn.responseCode}")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    /** Where the phone is (only roughly), as a city of the list; null when that is unknown or outside Indonesia. The permission must be there. */
    suspend fun locate(provinces: List<Province>): Place? {
        val here = position() ?: return null
        val address = withContext(Dispatchers.IO) {
            withTimeoutOrNull(6_000) {
                @Suppress("DEPRECATION") // the replacement needs Android 13
                runCatching { if (Geocoder.isPresent()) Geocoder(context, Lang.ID.locale).getFromLocation(here.latitude, here.longitude, 1)?.firstOrNull() else null }.getOrNull()
            }
        }
        return provinces.placeAt(here.latitude, here.longitude, listOfNotNull(address?.adminArea), listOfNotNull(address?.subAdminArea, address?.locality))
    }

    @SuppressLint("MissingPermission")
    private suspend fun position(): Location? {
        val manager = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = listOfNotNull(if (Build.VERSION.SDK_INT >= 31) LocationManager.FUSED_PROVIDER else null, LocationManager.NETWORK_PROVIDER)
            .filter { it in manager.allProviders && manager.isProviderEnabled(it) }
        val fresh = providers.firstOrNull()?.let { provider ->
            withTimeoutOrNull(8_000) {
                suspendCancellableCoroutine { done ->
                    val cancel = CancellationSignal()
                    done.invokeOnCancellation { cancel.cancel() }
                    LocationManagerCompat.getCurrentLocation(manager, provider, cancel, ContextCompat.getMainExecutor(context)) { if (done.isActive) done.resume(it) }
                }
            }
        }
        return fresh ?: providers.firstNotNullOfOrNull { manager.getLastKnownLocation(it) }
    }
}
