package com.buddy.app.features.trips.memoir

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Build
import androidx.compose.ui.graphics.toArgb
import com.buddy.app.core.designsystem.BuddyColor
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Sticker de texto de Buddy (iOS BuddyTextSticker, tablero «CrearEditor», 1 Dic 2026):
 * píldora blanca de 40 de alto con el pin terracota y el texto en verde, girada -6°.
 * Se dibuja como imagen para ponerla en la página como un sticker más.
 */
object TextSticker {
    /** Los del panel «Stickers», más la fecha de hoy (iOS stickerTexts + todayText). */
    val texts = listOf("VILLA RICA", "CAFÉ DE ALTURA", "PASCO · PERÚ", "MI TRIP")

    fun today(date: LocalDate = LocalDate.now()): String =
        DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("es-PE"))
            .format(date).replace(".", "").uppercase(Locale.forLanguageTag("es-PE"))

    /** [k] píxeles por punto: 3, como el ImageRenderer de iOS. */
    fun render(text: String, k: Float = 3f): Bitmap {
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 16f * k
            typeface = if (Build.VERSION.SDK_INT >= 28) Typeface.create(Typeface.DEFAULT, 900, false) else Typeface.DEFAULT_BOLD
            letterSpacing = 0.5f / 16f
            color = BuddyColor.Verde900.toArgb()
        }
        val pinH = 16f * k
        val pinW = pinH * 11f / 14f
        val pad = 16f * k
        val gap = 6f * k
        val h = 40f * k
        val textW = textPaint.measureText(text)
        val w = pad + pinW + gap + textW + pad

        // Caja girada -6° más 8 de margen, como el .padding(8) de iOS.
        val rad = Math.toRadians(6.0)
        val bw = (w * cos(rad) + h * abs(sin(rad))).toFloat() + 16f * k
        val bh = (w * abs(sin(rad)) + h * cos(rad)).toFloat() + 16f * k
        val bmp = Bitmap.createBitmap(bw.toInt().coerceAtLeast(1), bh.toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.translate(bw / 2, bh / 2)
        c.rotate(-6f)
        c.translate(-w / 2, -h / 2)

        val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
        c.drawRoundRect(RectF(0f, 0f, w, h), h / 2, h / 2, white)

        // El pin de la app (LocationPin): gota con hueco, terracota.
        val px = pad; val py = (h - pinH) / 2
        val r = pinW / 2; val cy = py + r
        val pin = Path().apply {
            fillType = Path.FillType.EVEN_ODD
            moveTo(px + pinW / 2, py + pinH)
            cubicTo(px + pinW / 2 - pinW * 0.18f, py + pinH - pinH * 0.2f, px, cy + r * 0.75f, px, cy)
            arcTo(RectF(px, cy - r, px + pinW, cy + r), 180f, 180f, false)
            cubicTo(px + pinW, cy + r * 0.75f, px + pinW / 2 + pinW * 0.18f, py + pinH - pinH * 0.2f, px + pinW / 2, py + pinH)
            close()
            addCircle(px + pinW / 2, cy, r * 0.42f, Path.Direction.CW)
        }
        c.drawPath(pin, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BuddyColor.Terracotta.toArgb() })

        val fm = textPaint.fontMetrics
        val baseline = h / 2 - (fm.ascent + fm.descent) / 2
        c.drawText(text, pad + pinW + gap, baseline, textPaint)
        return bmp
    }
}
