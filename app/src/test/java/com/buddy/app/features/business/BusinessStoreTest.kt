package com.buddy.app.features.business

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

/** «Quitar negocio» (iOS, Keyla 4 Dic 2026): lo quitado no vuelve con la sincronización. */
class BusinessStoreTest {
    private fun biz(farm: String?, name: String) = FincasAuth.Business("b-$name", farm, name, "owner")

    @Test fun visible_dropsRemovedAndThoseWithoutFarm() {
        val list = listOf(biz("f1", "Mashin"), biz("f2", "Lunayesitos"), biz(null, "Sin finca"))
        assertEquals(listOf("Lunayesitos"), BusinessStore.visible(list, setOf("f1")).map { it.name })
        assertEquals(listOf("Mashin", "Lunayesitos"), BusinessStore.visible(list, emptySet()).map { it.name })
    }

    // Volver a agregarlo con el enlace de invitación: solo el negocio de ese nombre, y solo si estaba quitado.
    @Test fun removedNamed_onlyTheRemovedBusinessWithThatName() {
        val list = listOf(biz("f1", "Mashin"), biz("f2", "Lunayesitos"), biz(null, "Mashin"))
        assertEquals(listOf("f1"), BusinessStore.removedNamed(list, "mashin", setOf("f1", "f2")))
        assertEquals(emptyList<String>(), BusinessStore.removedNamed(list, "Mashin", setOf("f2")))
        assertEquals(emptyList<String>(), BusinessStore.removedNamed(list, "Otro", setOf("f1", "f2")))
    }

    // La sincronización no manda restoreFarmIds; volver a agregar sí.
    @Test fun linkBody_sendsRestoreFarmIdsOnlyWhenGiven() {
        val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }
        assertEquals("""{"firebaseToken":"t"}""", json.encodeToString(LinkBody("t")))
        assertEquals("""{"firebaseToken":"t","restoreFarmIds":["f1"]}""", json.encodeToString(LinkBody("t", listOf("f1"))))
    }
}
