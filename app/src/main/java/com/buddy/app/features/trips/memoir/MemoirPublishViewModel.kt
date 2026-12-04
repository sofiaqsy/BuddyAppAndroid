package com.buddy.app.features.trips.memoir

import android.util.Log
import androidx.lifecycle.ViewModel
import com.buddy.app.core.data.model.ApiJourney
import com.buddy.app.features.home.data.HomeApi
import com.buddy.app.features.home.data.PublishBody
import dagger.hilt.android.lifecycle.HiltViewModel
import com.buddy.app.core.designsystem.components.UploadStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import javax.inject.Inject

/**
 * Publicación del Trip Book — espejo de publishJourney (APIClient.swift):
 * sube las portadas como multipart y marca journey (y trip padre) como
 * completed + is_public.
 */
@HiltViewModel
class MemoirPublishViewModel @Inject constructor(
    private val api: HomeApi,
) : ViewModel() {

    /**
     * Una foto por envío, hasta 3 intentos (iOS uploadAndSavePages, Keyla 25 Nov 2026): el
     * servidor guarda por client_page_id, así que reintentar nunca duplica una foto. El aviso
     * de arriba cuenta el avance; si falla, «Reintentar» vuelve a llamar esto mismo.
     */
    suspend fun publish(journey: ApiJourney, pages: List<CollagePage>, persistence: MemoirPersistence): Boolean {
        val ok = withContext(Dispatchers.IO) {
            try {
                val parts = pages.mapIndexedNotNull { index, page ->
                    val filename = page.thumbnailFileName ?: return@mapIndexedNotNull null
                    val file = persistence.thumbnailFile(filename, journey.id)
                    if (!file.exists()) return@mapIndexedNotNull null
                    listOf(
                        MultipartBody.Part.createFormData(
                            "page_$index", "page_$index.jpg",
                            file.asRequestBody("image/jpeg".toMediaType()),
                        ),
                        // El id de la página viaja junto a su archivo (espejo de iOS):
                        // buddy-core actualiza esa fila en su sitio. Sin él responde 400.
                        MultipartBody.Part.createFormData("client_page_id_$index", page.id),
                    )
                }
                if (parts.isNotEmpty()) withContext(Dispatchers.Main) { UploadStatus.start(parts.size) }
                parts.forEachIndexed { n, part ->
                    withContext(Dispatchers.Main) { UploadStatus.progress(n + 1) }
                    var attempt = 0
                    while (true) {
                        attempt++
                        val sent = runCatching { api.uploadJourneyPages(journey.id, part) }
                        if (sent.isSuccess) break
                        Log.w(TAG, "page ${n + 1} intento $attempt falló", sent.exceptionOrNull())
                        if (attempt >= 3) throw sent.exceptionOrNull()!!
                        delay(2_000L * attempt)
                    }
                }
                Log.d(TAG, "uploaded ${parts.size} page(s) for ${journey.id.take(8)}")
                api.publishJourney(journey.id, PublishBody(status = "completed", isPublic = true))
                // El trip padre también debe ser público para aparecer en el feed (iOS).
                journey.tripId?.let { api.publishTrip(it, PublishBody(status = "completed", isPublic = true)) }
                Log.d(TAG, "journey ${journey.id.take(8)} published")
                true
            } catch (e: Exception) {
                Log.e(TAG, "publish failed", e)
                false
            }
        }
        withContext(Dispatchers.Main) {
            if (ok) UploadStatus.published()
            else UploadStatus.failed { publish(journey, pages, persistence) }
        }
        return ok
    }

    companion object { private const val TAG = "MemoirPublish" }
}
