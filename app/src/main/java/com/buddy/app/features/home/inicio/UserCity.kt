package com.buddy.app.features.home.inicio

import android.content.Context
import android.location.Geocoder
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.buddy.app.core.location.DistanceResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

/** Destino elegido en Inicio: Villa Rica por defecto, o la ciudad donde está el usuario (iOS HomeOriginChoice). */
object HomeOriginChoice {
    var useMyCity by mutableStateOf(false)
}

/**
 * «Estás en Lima»: la ciudad donde está el usuario (iOS UserCityResolver). Una consulta al
 * geocodificador y otra solo si se movió más de 2 km. Sin señal se queda «Tu ubicación».
 */
object UserCityResolver {
    var city by mutableStateOf<String?>(null)
        private set
    private var resolvedFor: Pair<Double, Double>? = null

    suspend fun resolve(ctx: Context, lat: Double, lng: Double) {
        resolvedFor?.let { (a, b) -> if (DistanceResolver.meters(a, b, lat, lng) < 2_000) return }
        resolvedFor = lat to lng
        cityAt(ctx, lat, lng)?.let { city = it }
    }

    private suspend fun cityAt(ctx: Context, lat: Double, lng: Double): String? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(ctx, Locale("es", "PE"))
        val pick: (android.location.Address?) -> String? = { a -> a?.locality ?: a?.subAdminArea }
        return withTimeoutOrNull(6_000) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    runCatching {
                        geocoder.getFromLocation(lat, lng, 1, object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<android.location.Address>) {
                                if (cont.isActive) cont.resume(pick(addresses.firstOrNull()))
                            }
                            override fun onError(errorMessage: String?) { if (cont.isActive) cont.resume(null) }
                        })
                    }.onFailure { if (cont.isActive) cont.resume(null) }
                }
            } else withContext(Dispatchers.IO) {
                @Suppress("DEPRECATION")
                runCatching { pick(geocoder.getFromLocation(lat, lng, 1)?.firstOrNull()) }.getOrNull()
            }
        }
    }
}
