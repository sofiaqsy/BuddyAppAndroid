package com.buddy.app.core.designsystem

import androidx.annotation.DrawableRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bed
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Hiking
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Museum
import androidx.compose.material.icons.outlined.Park
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.ui.graphics.vector.ImageVector
import com.buddy.app.R
import java.text.Normalizer
import java.util.Locale

/**
 * Los íconos propios de Buddy (iOS BuddyIconName, Keyla, 1 Dic 2026).
 *
 * Del diseño «Buddy — Rediseño de interfaz» (Iconografía v2): retícula de 24 px,
 * trazo de 2 px, duotono (relleno verde al 16 %) y una «semilla» terracota en cada
 * ícono de categoría. Los íconos de interfaz nunca la llevan. Cada ícono son hasta
 * tres capas: res/drawable/bi_<nombre>_line, _fill y _seed, convertidas de los SVG
 * de iOS (Assets.xcassets/BuddyIcons). Se dibujan con [com.buddy.app.core.designsystem.components.BuddyIcon].
 * Regla de la app: primero un ícono de aquí; Material solo si no hay equivalente.
 */
enum class BuddyIconName(
    @DrawableRes val line: Int,
    @DrawableRes val fill: Int? = null,
    @DrawableRes val seed: Int? = null,
    val isCategory: Boolean = false,
) {
    // Categorías de lugares (duotono + semilla)
    Miradores(R.drawable.bi_miradores_line, R.drawable.bi_miradores_fill, R.drawable.bi_miradores_seed, true),
    Naturaleza(R.drawable.bi_naturaleza_line, R.drawable.bi_naturaleza_fill, R.drawable.bi_naturaleza_seed, true),
    Fincas(R.drawable.bi_fincas_line, R.drawable.bi_fincas_fill, R.drawable.bi_fincas_seed, true),
    Tostadurias(R.drawable.bi_tostadurias_line, R.drawable.bi_tostadurias_fill, R.drawable.bi_tostadurias_seed, true),
    Productos(R.drawable.bi_productos_line, R.drawable.bi_productos_fill, R.drawable.bi_productos_seed, true),
    Transporte(R.drawable.bi_transporte_line, R.drawable.bi_transporte_fill, R.drawable.bi_transporte_seed, true),
    Cataratas(R.drawable.bi_cataratas_line, R.drawable.bi_cataratas_fill, R.drawable.bi_cataratas_seed, true),
    Cafeterias(R.drawable.bi_cafeterias_line, R.drawable.bi_cafeterias_fill, R.drawable.bi_cafeterias_seed, true),
    Hospedaje(R.drawable.bi_hospedaje_line, R.drawable.bi_hospedaje_fill, R.drawable.bi_hospedaje_seed, true),
    Restaurantes(R.drawable.bi_restaurantes_line, R.drawable.bi_restaurantes_fill, R.drawable.bi_restaurantes_seed, true),
    Artesania(R.drawable.bi_artesania_line, R.drawable.bi_artesania_fill, R.drawable.bi_artesania_seed, true),
    Eventos(R.drawable.bi_eventos_line, R.drawable.bi_eventos_fill, R.drawable.bi_eventos_seed, true),

    // Interfaz (solo trazo)
    Buscar(R.drawable.bi_buscar_line),
    Distancia(R.drawable.bi_distancia_line),
    ComoLlegar(R.drawable.bi_como_llegar_line),
    MiUbicacion(R.drawable.bi_mi_ubicacion_line),
    Atras(R.drawable.bi_atras_line),
    Mas(R.drawable.bi_mas_line),
    Guardar(R.drawable.bi_guardar_line),
    Compartir(R.drawable.bi_compartir_line),
    Fotos(R.drawable.bi_fotos_line),
    Filtros(R.drawable.bi_filtros_line),
    Horario(R.drawable.bi_horario_line),
    Llamar(R.drawable.bi_llamar_line),
    Consultar(R.drawable.bi_consultar_line),
    Resenas(R.drawable.bi_resenas_line),
    Listo(R.drawable.bi_listo_line),
    Cerrar(R.drawable.bi_cerrar_line),

    // Barra inferior (contorno inactivo; relleno el activo)
    Explorar(R.drawable.bi_explorar_line),
    ExplorarActivo(R.drawable.bi_explorar_activo_line, R.drawable.bi_explorar_activo_fill, R.drawable.bi_explorar_activo_seed),
    Comunidad(R.drawable.bi_comunidad_line),
    ComunidadActivo(R.drawable.bi_comunidad_activo_line, R.drawable.bi_comunidad_activo_fill),
    Conexiones(R.drawable.bi_conexiones_line),
    ConexionesActivo(R.drawable.bi_conexiones_activo_line, R.drawable.bi_conexiones_activo_fill),
    Yo(R.drawable.bi_yo_line),
    YoActivo(R.drawable.bi_yo_activo_line, R.drawable.bi_yo_activo_fill);

    /** Relleno de categoría al 16 % (duotono); el de la barra activa, sólido. */
    val fillAlpha: Float get() = if (isCategory) 0.16f else 1f
}

/**
 * Qué ícono lleva una categoría de lugar. Un solo lugar para estas reglas en Android
 * (iOS CategoryIcon). Sin acentos ni mayúsculas: «Tostadurías» = «tostadurias».
 */
object CategoryIcons {
    fun fold(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase(Locale.ROOT)

    /** El ícono propio de Buddy (iOS CategoryIcon.buddyIcon(for:)); null si aún no tiene dibujo. */
    fun buddyIcon(category: String): BuddyIconName? {
        val n = fold(category)
        val rules = listOf(
            listOf("finca") to BuddyIconName.Fincas,
            listOf("tostad") to BuddyIconName.Tostadurias,
            listOf("cafe") to BuddyIconName.Cafeterias,
            listOf("restaur", "comida") to BuddyIconName.Restaurantes,
            listOf("hosped", "aloja", "hotel", "hostal") to BuddyIconName.Hospedaje,
            listOf("tienda", "producto") to BuddyIconName.Productos,
            listOf("transport", "taxi", "vehicul") to BuddyIconName.Transporte,
            listOf("catarat") to BuddyIconName.Cataratas,
            listOf("mirador") to BuddyIconName.Miradores,
            listOf("natur", "lago", "laguna", "sendero") to BuddyIconName.Naturaleza,
            listOf("evento", "festiv") to BuddyIconName.Eventos,
            listOf("artesan") to BuddyIconName.Artesania,
        )
        return rules.firstOrNull { (keys, _) -> keys.any { it in n } }?.second
    }

    /**
     * Clave del ícono Material de respaldo (equivale al SF Symbol de iOS). El orden
     * importa: la primera regla que coincide gana.
     */
    fun key(category: String): String {
        val n = fold(category)
        val rules = listOf(
            listOf("finca") to "tree", listOf("tostad") to "flame", listOf("cafe") to "cup",
            listOf("restaur", "comida") to "fork", listOf("hosped", "aloja", "hotel", "hostal") to "bed",
            listOf("tienda", "producto") to "bag", listOf("transport", "taxi", "alquiler", "vehicul") to "car",
            listOf("actividad", "guia", "tour", "aventura") to "hiking",
            listOf("natur", "lago", "laguna", "catarat", "mirador", "sendero") to "leaf",
            listOf("recreat", "jardin", "parque") to "sun", listOf("industria", "maquin") to "gear",
            listOf("evento", "festiv") to "calendar",
            listOf("cultur", "artes", "plaza", "comunidad", "museo") to "museum",
        )
        return rules.firstOrNull { (keys, _) -> keys.any { it in n } }?.second ?: "more"
    }

    /** El ícono propio para una clave ya resuelta (iOS buddyIcon(forSymbol:)): pines que guardan solo la clave. */
    fun buddyIconForKey(key: String): BuddyIconName? = when (key) {
        "tree" -> BuddyIconName.Fincas
        "flame" -> BuddyIconName.Tostadurias
        "cup" -> BuddyIconName.Cafeterias
        "fork" -> BuddyIconName.Restaurantes
        "bed" -> BuddyIconName.Hospedaje
        "bag" -> BuddyIconName.Productos
        "car" -> BuddyIconName.Transporte
        "leaf" -> BuddyIconName.Naturaleza
        "calendar" -> BuddyIconName.Eventos
        else -> null
    }

    /** Ícono Material de respaldo cuando la categoría aún no tiene dibujo propio. */
    fun material(category: String): ImageVector = materialForKey(key(category))

    fun materialForKey(key: String): ImageVector = when (key) {
        "tree" -> Icons.Outlined.Park
        "flame" -> Icons.Outlined.LocalFireDepartment
        "cup" -> Icons.Outlined.Coffee
        "fork" -> Icons.Outlined.Restaurant
        "bed" -> Icons.Outlined.Bed
        "bag" -> Icons.Outlined.ShoppingBag
        "car" -> Icons.Outlined.DirectionsCar
        "hiking" -> Icons.Outlined.Hiking
        "leaf" -> Icons.Outlined.Eco
        "sun" -> Icons.Outlined.WbSunny
        "gear" -> Icons.Outlined.Settings
        "calendar" -> Icons.Outlined.CalendarMonth
        "museum" -> Icons.Outlined.Museum
        else -> Icons.Outlined.MoreHoriz
    }
}
