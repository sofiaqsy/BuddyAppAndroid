package com.buddy.app.features.trips

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.buddy.app.core.designsystem.components.UploadStatus
import com.buddy.app.features.home.data.CreateJourneyBody
import com.buddy.app.features.home.data.HomeApi
import com.buddy.app.features.home.data.ProposeSpotBody
import com.buddy.app.features.home.data.PublishBody
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

/** Reglas de «Recomendar un lugar» (iOS RecomendarLugarView), sin pantalla, para probarlas. */
object RecommendText {
    /** Las etiquetas de «¿Qué te gustó?». */
    val tags = listOf("Buena atención", "Limpio", "Buen precio", "Bien ubicado", "Para familias", "Tranquilo")
    const val MAX_PHOTOS = 5
    const val MAX_COMMENT = 280

    /** Lo elegido va al inicio de la descripción y el comentario debajo (iOS recommend()). */
    fun description(picked: List<String>, comment: String): String? =
        listOf(picked.joinToString(" · "), comment.trim()).filter { it.isNotEmpty() }.joinToString("\n").ifEmpty { null }

    /** «Buena atención · Limpio · 2 fotos» del resumen de Listo. */
    fun summary(picked: List<String>, photos: Int): String =
        (picked + "$photos ${if (photos == 1) "foto" else "fotos"}").joinToString(" · ")

    fun thanks(firstName: String?): String = firstName?.takeIf { it.isNotBlank() }?.let { "¡Gracias, $it!" } ?: "¡Gracias!"
}

/**
 * La recomendación se sube en segundo plano (iOS recommend()): la pantalla pasa a «Listo» y el
 * aviso de arriba cuenta el avance. Cada paso se hace una sola vez: si algo falla, «Reintentar»
 * sigue desde donde quedó (el lugar ya propuesto, el mismo journey y el mismo client_page_id de
 * cada foto), así nunca se duplica nada.
 */
object RecommendUpload {
    private const val TAG = "RecommendUpload"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Sube con cada recomendación publicada: Yo vuelve a pedir sus lugares. */
    var publishedVersion by mutableIntStateOf(0); private set

    private class Job(
        val api: HomeApi,
        var spotId: String?,
        val nuevo: NuevoLugar?,
        val description: String?,
        val count: Int,
        val load: suspend () -> List<ByteArray>,
    ) {
        /** Las fotos en JPEG, preparadas una vez (un reintento no las vuelve a leer). */
        var photos: List<ByteArray>? = null
        val pageIds = List(count) { java.util.UUID.randomUUID().toString() }
        val uploaded = BooleanArray(count)
        var journeyId: String? = null
        var tripId: String? = null
    }

    /** [load] lee las fotos ya en segundo plano: salir de la pantalla no corta la subida. */
    fun start(api: HomeApi, spotId: String?, nuevo: NuevoLugar?, description: String?, count: Int, load: suspend () -> List<ByteArray>) {
        if (count <= 0 || (spotId == null && nuevo == null)) return
        val job = Job(api, spotId, nuevo, description, count, load)
        UploadStatus.start(count)
        scope.launch { run(job) }
    }

    private suspend fun run(job: Job) {
        val ok = runCatching {
            val photos = job.photos ?: job.load().also { job.photos = it }
            check(photos.isNotEmpty()) { "ninguna foto se pudo leer" }
            if (job.spotId == null) {
                val n = job.nuevo!!
                job.spotId = job.api.proposeSpot(ProposeSpotBody(name = n.nombre, lat = n.lat, lng = n.lng, categoryId = n.categoriaId)).id
            }
            if (job.journeyId == null) {
                // Sin lat/lng: el lugar ya dice dónde es (iOS).
                val j = job.api.createJourney(CreateJourneyBody(spotId = job.spotId, attachToTrip = false, description = job.description))
                job.journeyId = j.id; job.tripId = j.tripId
            }
            val journeyId = job.journeyId!!
            // Una foto por envío, hasta 3 intentos: el servidor guarda por client_page_id.
            photos.forEachIndexed { i, jpeg ->
                if (job.uploaded[i]) return@forEachIndexed
                withContext(Dispatchers.Main) { UploadStatus.progress(i + 1) }
                val parts = listOf(
                    MultipartBody.Part.createFormData("page_$i", "page_$i.jpg", jpeg.toRequestBody("image/jpeg".toMediaType())),
                    MultipartBody.Part.createFormData("client_page_id_$i", job.pageIds[i]),
                )
                var attempt = 0
                while (true) {
                    attempt++
                    val sent = runCatching { job.api.uploadJourneyPages(journeyId, parts) }
                    if (sent.isSuccess) break
                    if (attempt >= 3) throw sent.exceptionOrNull()!!
                    delay(2_000L * attempt)
                }
                job.uploaded[i] = true
            }
            val done = PublishBody(status = "completed", isPublic = true)
            job.api.publishJourney(journeyId, done)
            job.tripId?.let { job.api.publishTrip(it, done) }
        }.onFailure { Log.e(TAG, "recomendación sin terminar", it) }.isSuccess
        withContext(Dispatchers.Main) {
            if (ok) { UploadStatus.finished(); publishedVersion++ }
            else UploadStatus.failed { scope.launch { run(job) } }
        }
    }
}
