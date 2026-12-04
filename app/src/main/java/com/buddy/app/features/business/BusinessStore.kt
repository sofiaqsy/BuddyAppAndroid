package com.buddy.app.features.business

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Negocios de Apartalo vinculados en este teléfono y cuál está activo
 * (iOS AccountStore). Activo = la pestaña "Yo" pasa a ser "Negocio".
 */
object BusinessStore {
    private const val PREFS = "business_store"
    private val _businesses = MutableStateFlow<List<FincasAuth.Business>>(emptyList())
    val businesses: StateFlow<List<FincasAuth.Business>> = _businesses
    private val _activeFarmId = MutableStateFlow<String?>(null)
    val activeFarmId: StateFlow<String?> = _activeFarmId
    private var loaded = false

    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _businesses.value = runCatching {
            val arr = JSONArray(p.getString("list", "[]"))
            (0 until arr.length()).map { i -> arr.getJSONObject(i).let {
                FincasAuth.Business(it.optString("businessId").ifEmpty { null }, it.optString("farmId").ifEmpty { null },
                    it.optString("name"), it.optString("role").ifEmpty { null })
            } }
        }.getOrDefault(emptyList())
        _activeFarmId.value = p.getString("active", null)
    }

    private fun save(ctx: Context) {
        val arr = JSONArray()
        _businesses.value.forEach { b ->
            arr.put(JSONObject().put("businessId", b.businessId ?: "").put("farmId", b.farmId ?: "")
                .put("name", b.name).put("role", b.role ?: ""))
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("list", arr.toString()).putString("active", _activeFarmId.value).apply()
    }

    /** Negocios que la persona quitó de su cuenta: la sincronización no los vuelve a agregar (iOS removedIds). */
    private fun removedIds(ctx: Context): Set<String> =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getStringSet("removed", emptySet()).orEmpty()

    /** Lo que Apartalo devuelve, sin los negocios que la persona quitó. */
    fun visible(list: List<FincasAuth.Business>, removed: Set<String>) =
        list.filter { it.farmId != null && it.farmId !in removed }

    /**
     * «Quitar negocio» (iOS AccountStore.removeBusiness, Keyla 4 Dic 2026): [unlink] borra el
     * vínculo en el servidor y luego sale del teléfono. Si [unlink] falla no se quita nada.
     * El negocio sigue en Apartalo.
     */
    suspend fun remove(ctx: Context, farmId: String, unlink: suspend (String) -> Unit) {
        load(ctx)
        unlink(farmId)
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putStringSet("removed", removedIds(ctx) + farmId).apply()
        _businesses.value = _businesses.value.filterNot { it.farmId == farmId }
        if (_activeFarmId.value == farmId) _activeFarmId.value = null
        save(ctx)
    }

    /** Los negocios llamados [name] (sin importar mayúsculas) que la persona había quitado. */
    fun removedNamed(list: List<FincasAuth.Business>, name: String, removed: Set<String>): List<String> =
        list.filter { it.name.equals(name, ignoreCase = true) }.mapNotNull { it.farmId }.filter { it in removed }.distinct()

    /**
     * Volver a agregar a propósito un negocio quitado (Keyla, 4 Dic 2026): [link] lo vincula en el
     * servidor pidiéndolo en restoreFarmIds, y solo si responde deja de estar quitado en el teléfono.
     * Si [link] falla, el negocio sigue quitado y se puede reintentar.
     */
    suspend fun restoreByName(ctx: Context, name: String, link: suspend (List<String>) -> Unit) {
        load(ctx)
        val ids = removedNamed(FincasAuth.businesses(ctx), name, removedIds(ctx))
        if (ids.isEmpty()) return
        link(ids)
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putStringSet("removed", removedIds(ctx) - ids.toSet()).apply()
    }

    /** Trae del servidor los negocios aprobados de esta persona. */
    suspend fun sync(ctx: Context) {
        load(ctx)
        val list = visible(FincasAuth.businesses(ctx), removedIds(ctx))
        _businesses.value = list
        if (_activeFarmId.value != null && list.none { it.farmId == _activeFarmId.value }) _activeFarmId.value = null
        save(ctx)
    }

    fun activate(ctx: Context, farmId: String?) { load(ctx); _activeFarmId.value = farmId; save(ctx) }

    /** Descripción y contacto: como en iOS, por ahora se guardan en este teléfono. */
    fun about(ctx: Context, farmId: String) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("about_$farmId", "").orEmpty()
    fun contact(ctx: Context, farmId: String) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("contact_$farmId", "").orEmpty()
    fun saveProfile(ctx: Context, farmId: String, about: String, contact: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("about_$farmId", about).putString("contact_$farmId", contact).apply()
    }

    /** La sede principal va primero (iOS "Hacer principal"), guardado en el teléfono. */
    fun mainSpot(ctx: Context, farmId: String) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("main_$farmId", null)
    fun setMainSpot(ctx: Context, farmId: String, spotId: String) =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("main_$farmId", spotId).apply()

    fun clear(ctx: Context) { _businesses.value = emptyList(); _activeFarmId.value = null; save(ctx) }

    fun activateByName(ctx: Context, name: String) {
        _businesses.value.firstOrNull { it.name.equals(name, ignoreCase = true) }?.farmId?.let { activate(ctx, it) }
    }
}

/**
 * Fotos del negocio guardadas en el teléfono mientras no tiene ubicación (iOS PendingOwnerPhotos,
 * carpeta pending-owner-photos/<negocio>). El nombre ordena: la primera es la portada.
 */
object PhonePhotos {
    private fun dir(ctx: android.content.Context, farmId: String) =
        java.io.File(ctx.filesDir, "pending-owner-photos/$farmId").apply { mkdirs() }

    private fun order(f: java.io.File) = f.nameWithoutExtension.toLongOrNull() ?: Long.MAX_VALUE

    fun list(ctx: android.content.Context, farmId: String): List<java.io.File> =
        dir(ctx, farmId).listFiles { f -> f.extension == "jpg" }.orEmpty().sortedBy(::order)

    fun add(ctx: android.content.Context, farmId: String, jpeg: ByteArray, front: Boolean = false) {
        val files = list(ctx, farmId)
        val n = if (front) (files.firstOrNull()?.let(::order) ?: System.currentTimeMillis()) - 1
                else maxOf(System.currentTimeMillis(), (files.lastOrNull()?.let(::order) ?: 0L) + 1)
        java.io.File(dir(ctx, farmId), "$n.jpg").writeBytes(jpeg)
    }

    fun toFront(ctx: android.content.Context, farmId: String, f: java.io.File) {
        val first = list(ctx, farmId).firstOrNull() ?: return
        if (first == f) return
        f.renameTo(java.io.File(f.parentFile, "${order(first) - 1}.jpg"))
    }
}
