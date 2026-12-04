package com.buddy.app.features.trips.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.material.icons.outlined.AccountBalance

/**
 * Pin de un lugar en el mapa — la gota de Buddy del rediseño (iOS BuddyDropPin,
 * Keyla, 1 Dic 2026): gota verde con el ícono de la categoría en blanco y su
 * semilla terracota. El elegido es una gota terracota más grande con su nombre
 * encima. La PUNTA de la gota marca el lugar.
 *
 * El nombre solo aparece en el elegido (Keyla, 2 Dic 2026): con todos los
 * nombres puestos el mapa se tapaba.
 *
 * Se dibuja a Canvas porque osmdroid pide un Drawable; las medidas son las de
 * [com.buddy.app.core.designsystem.components.BuddyDropPin].
 */
fun pinDeLugar(
    contexto: Context,
    nombre: String,
    seleccionado: Boolean,
    /** Por defecto solo el elegido lleva su nombre. */
    conNombre: Boolean = seleccionado,
    /** Categoría del lugar: su ícono de Buddy (o el de Material si aún no tiene). */
    categoria: String? = null,
    /** Sin categoría: este ícono en vez del edificio (Mi negocio · Ubicación: la tienda, iOS «storefront.fill»). */
    iconoSinCategoria: androidx.compose.ui.graphics.vector.ImageVector? = null,
): Drawable {
    val m = MedidasPin(contexto, seleccionado, conNombre && nombre.isNotEmpty())
    val texto = if (m.conEtiqueta) recortar(nombre, m.letra, m.px(170f) - m.padH * 2) else null
    val anchoCaja = texto?.let { m.letra.measureText(it) + m.padH * 2 } ?: 0f
    // Ancho justo (no 170 dp siempre): un lienzo de más taparía los toques a los pines vecinos.
    val ancho = maxOf(m.anchoGota, anchoCaja) + m.margen * 2
    val bitmap = Bitmap.createBitmap(ancho.toInt(), m.alto.toInt(), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val cx = ancho / 2f
    val tinta = Paint(Paint.ANTI_ALIAS_FLAG)

    // Nombre arriba, en una cápsula blanca.
    if (texto != null) {
        val caja = RectF(cx - anchoCaja / 2f, m.margen, cx + anchoCaja / 2f, m.margen + m.altoCaja)
        tinta.color = BLANCO
        tinta.setShadowLayer(m.px(5f), 0f, m.px(1f), 0x241F3A2E)
        canvas.drawRoundRect(caja, m.radioCaja, m.radioCaja, tinta)
        tinta.clearShadowLayer()
        m.letra.textAlign = Paint.Align.CENTER
        val base = caja.centerY() - (m.letra.descent() + m.letra.ascent()) / 2f
        canvas.drawText(texto, cx, base, m.letra)
    }

    // La gota (retícula 48 × 56 del diseño).
    val arriba = m.arribaGota
    val izq = cx - m.anchoGota / 2f
    val e = m.anchoGota / 48f
    val gota = android.graphics.Path().apply {
        moveTo(izq + 24 * e, arriba + 54 * e)
        cubicTo(izq + 24 * e, arriba + 54 * e, izq + 42 * e, arriba + 38.5f * e, izq + 42 * e, arriba + 24 * e)
        arcTo(RectF(izq + 6 * e, arriba + 6 * e, izq + 42 * e, arriba + 42 * e), 0f, -180f, false)
        cubicTo(izq + 6 * e, arriba + 38.5f * e, izq + 24 * e, arriba + 54 * e, izq + 24 * e, arriba + 54 * e)
        close()
    }
    tinta.color = if (seleccionado) TERRACOTA else BOSQUE
    tinta.setShadowLayer(m.px(3f), 0f, m.px(1.5f), 0x4012241B)
    canvas.drawPath(gota, tinta)
    tinta.clearShadowLayer()

    // Ícono en blanco, sin el relleno al 16 %; la semilla en terracota (verde en el elegido).
    val lado = m.anchoGota * 0.5f
    val top = arriba + m.anchoGota * 0.25f
    val icono = categoria?.let { com.buddy.app.core.designsystem.CategoryIcons.buddyIcon(it) }
    if (icono != null) {
        fun capa(id: Int?, color: Int) {
            val d = id?.let { androidx.core.content.ContextCompat.getDrawable(contexto, it)?.mutate() } ?: return
            d.setTint(color)
            d.setBounds((cx - lado / 2f).toInt(), top.toInt(), (cx + lado / 2f).toInt(), (top + lado).toInt())
            d.draw(canvas)
        }
        capa(icono.line, BLANCO)
        capa(icono.seed, if (seleccionado) BOSQUE else TERRACOTA_CLARO)
    } else {
        // Sin dibujo propio: el de Material; sin categoría, el edificio (iOS building.columns).
        val material = categoria?.let { com.buddy.app.core.designsystem.CategoryIcons.material(it) }
            ?: iconoSinCategoria ?: androidx.compose.material.icons.Icons.Outlined.AccountBalance
        dibujarIcono(canvas, material, cx, top + lado / 2f, m.anchoGota * 0.4f, BLANCO)
    }

    return BitmapDrawable(contexto.resources, bitmap)
}

/** Dónde cae el lugar dentro del bitmap: la punta de la gota (iOS anchor .bottom). */
fun anclaVerticalDelPin(contexto: Context, seleccionado: Boolean, conNombre: Boolean = seleccionado): Float {
    val m = MedidasPin(contexto, seleccionado, conNombre)
    return (m.arribaGota + 54f * m.anchoGota / 48f) / m.alto
}

/** Medidas compartidas por el dibujo y el ancla, para que la punta caiga en su punto. */
private class MedidasPin(contexto: Context, seleccionado: Boolean, val conEtiqueta: Boolean) {
    private val d = contexto.resources.displayMetrics.density
    fun px(dp: Float) = dp * d
    val letra = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = (if (seleccionado) 13f else 11f) * d * contexto.resources.configuration.fontScale
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        color = BOSQUE
    }
    val padH = px(if (seleccionado) 12f else 8f)
    private val padV = px(if (seleccionado) 7f else 4f)
    val radioCaja = px(if (seleccionado) 12f else 9f)
    val altoCaja = if (conEtiqueta) letra.fontMetrics.let { it.descent - it.ascent } + padV * 2 else 0f
    val anchoGota = px(if (seleccionado) 54f else 40f)
    /** Aire para la sombra alrededor del dibujo. */
    val margen = px(6f)
    val arribaGota = margen + altoCaja + if (conEtiqueta) px(6f) else 0f
    val alto = arribaGota + anchoGota * 56f / 48f + margen
}

private fun recortar(texto: String, pintura: Paint, maxAncho: Float): String {
    if (pintura.measureText(texto) <= maxAncho) return texto
    var corte = texto.length
    while (corte > 1 && pintura.measureText(texto.take(corte) + "…") > maxAncho) corte--
    return texto.take(corte) + "…"
}

private const val BLANCO = 0xFFFFFFFF.toInt()
private const val TERRACOTA = 0xFFC4683F.toInt()      // BuddyColor.Terracotta
private const val TERRACOTA_CLARO = 0xFFE08A62.toInt() // BuddyColor.Terracota300
private const val BOSQUE = 0xFF1F3A2E.toInt()          // BuddyColor.Verde900
private const val BORDE_TENUE = 0x22000000
private const val TINTA = 0xFF2B1C18.toInt()
private const val ACENTO = 0xFF6F9885.toInt()
private const val ACENTO_TENUE = 0x4D6F9885

/** Pinta un icono de Material (ImageVector) en un Canvas de Android. */
private fun dibujarIcono(canvas: Canvas, icono: androidx.compose.ui.graphics.vector.ImageVector,
                         cx: Float, cy: Float, lado: Float, color: Int) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; style = Paint.Style.FILL }
    val escala = lado / icono.viewportWidth
    canvas.save()
    canvas.translate(cx - lado / 2f, cy - lado / 2f)
    canvas.scale(escala, escala)
    fun recorrer(g: androidx.compose.ui.graphics.vector.VectorGroup) {
        for (n in g) when (n) {
            is androidx.compose.ui.graphics.vector.VectorPath -> {
                val path = androidx.compose.ui.graphics.vector.PathParser().addPathNodes(n.pathData).toPath()
                    .let { (it as androidx.compose.ui.graphics.AndroidPath).internalPath }
                path.fillType = if (n.pathFillType == androidx.compose.ui.graphics.PathFillType.EvenOdd)
                    android.graphics.Path.FillType.EVEN_ODD else android.graphics.Path.FillType.WINDING
                canvas.drawPath(path, paint)
            }
            is androidx.compose.ui.graphics.vector.VectorGroup -> recorrer(n)
        }
    }
    recorrer(icono.root)
    canvas.restore()
}

/** Tonos suaves y cálidos del mapa de Buddy, más cerca del de iOS (Keyla, 24 Nov 2026). */
fun org.osmdroid.views.MapView.usarTonosBuddy() {
    overlayManager.tilesOverlay.setColorFilter(android.graphics.ColorMatrixColorFilter(
        android.graphics.ColorMatrix().apply {
            setSaturation(0.45f)
            postConcat(android.graphics.ColorMatrix(floatArrayOf(
                0.92f, 0f, 0f, 0f, 22f,
                0f, 0.92f, 0f, 0f, 20f,
                0f, 0f, 0.90f, 0f, 12f,
                0f, 0f, 0f, 1f, 0f)))
        }))
}
