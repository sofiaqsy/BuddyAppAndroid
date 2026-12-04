package com.buddy.app.features.profile

import android.content.Context
import android.util.Log
import com.buddy.app.core.data.model.ApiJourney
import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.features.profile.data.ApiUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/** Lo último que se vio en Yo: perfil, publicaciones y lugares recomendados. */
@Serializable
data class YoSnapshot(
    val travelerId: String,
    val user: ApiUser? = null,
    val journeys: List<ApiJourney> = emptyList(),
    val shares: List<ApiPlaceCard> = emptyList(),
)

/**
 * Yo sin señal (3 Dic 2026): Yo abre con lo último guardado en el teléfono en vez de
 * quedarse en el círculo de carga. Es de una sola persona: solo se usa con el mismo
 * travelerId y se borra al cerrar sesión.
 */
object YoCache {
    private const val FILE = "yo_cache.json"
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    fun encode(s: YoSnapshot): String = json.encodeToString(YoSnapshot.serializer(), s)

    /** null si no hay nada, si está dañado o si es de otra persona. */
    fun decode(text: String, travelerId: String): YoSnapshot? =
        runCatching { json.decodeFromString(YoSnapshot.serializer(), text) }.getOrNull()
            ?.takeIf { it.travelerId == travelerId }

    fun load(ctx: Context, travelerId: String): YoSnapshot? =
        File(ctx.filesDir, FILE).takeIf { it.exists() }
            ?.let { f -> runCatching { decode(f.readText(), travelerId) }.getOrNull() }

    fun save(ctx: Context, s: YoSnapshot) {
        runCatching {
            // Se escribe aparte y se cambia de nombre: cerrar la app a medias no deja un archivo roto.
            val tmp = File(ctx.filesDir, "$FILE.tmp")
            tmp.writeText(encode(s))
            if (!tmp.renameTo(File(ctx.filesDir, FILE))) error("rename failed")
        }.onFailure { Log.e("YoCache", "save failed", it) }
    }

    fun clear(ctx: Context) {
        File(ctx.filesDir, FILE).delete()
    }

    /**
     * Pide algo al servidor con un tope: null si falla o si no responde a tiempo.
     * El tope corta aunque OkHttp siga esperando una búsqueda de DNS que no responde
     * (así se quedaba Yo cargando sin fin, emulador 3 Dic 2026).
     */
    suspend fun <T> withinLimit(ms: Long, onError: (Throwable) -> Unit = {}, block: suspend () -> T): T? =
        withTimeoutOrNull(ms) {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onError(e)
                null
            }
        }
}
