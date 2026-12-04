package com.buddy.app.features.profile

import com.buddy.app.core.data.model.ApiJourney
import com.buddy.app.core.data.model.ApiPlaceCard
import com.buddy.app.features.profile.data.ApiUser
import kotlinx.coroutines.runBlocking
import okhttp3.Dns
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.http.GET
import java.net.InetAddress
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Yo sin señal: abre con lo guardado y nunca se queda cargando sin fin. */
class YoCacheTest {
    private val snap = YoSnapshot(
        travelerId = "t-1",
        user = ApiUser(id = "t-1", fullName = "Keyla", bio = "Cafetera", avatarUrl = "https://x/a.jpg"),
        journeys = listOf(ApiJourney(id = "j-1", status = "published", pageThumbs = listOf("https://x/p1.jpg"))),
        shares = listOf(ApiPlaceCard(id = "s-1", name = "Mirador", category = "Miradores")),
    )

    @Test fun savedCopy_roundTrip() {
        val back = YoCache.decode(YoCache.encode(snap), "t-1")
        assertEquals(snap, back)
    }

    @Test fun savedCopy_ofAnotherPerson_isIgnored() {
        assertNull(YoCache.decode(YoCache.encode(snap), "t-2"))
    }

    @Test fun savedCopy_broken_isIgnored() {
        assertNull(YoCache.decode("{\"travelerId\":\"t-1\",\"user\":", "t-1"))
        assertNull(YoCache.decode("", "t-1"))
    }

    @Test fun withinLimit_returnsTheAnswer_andNullOnError() = runBlocking {
        assertEquals(7, YoCache.withinLimit(1_000) { 7 })
        var logged: Throwable? = null
        assertNull(YoCache.withinLimit<Int>(1_000, { logged = it }) { error("sin señal") })
        assertTrue(logged is IllegalStateException)
    }

    private interface Api { @GET("users/me") suspend fun me(): okhttp3.ResponseBody }

    /**
     * El caso del emulador (3 Dic 2026): la búsqueda de DNS no responde nunca. OkHttp no
     * puede cortarla, así que sin tope Yo esperaba sin fin. Con el tope vuelve a tiempo.
     */
    @Test fun withinLimit_cutsACallStuckInDns() = runBlocking {
        val release = CountDownLatch(1)
        val stuckDns = object : Dns {
            override fun lookup(hostname: String): List<InetAddress> {
                release.await(30, TimeUnit.SECONDS)
                throw java.net.UnknownHostException(hostname)
            }
        }
        val api = Retrofit.Builder()
            .baseUrl("https://buddy.invalid/")
            .client(OkHttpClient.Builder().dns(stuckDns).build())
            .build().create(Api::class.java)

        val start = System.nanoTime()
        val r = YoCache.withinLimit(300) { api.me() }
        val ms = (System.nanoTime() - start) / 1_000_000
        release.countDown()
        assertNull(r)
        assertTrue("tardó $ms ms", ms < 2_000)
    }
}
