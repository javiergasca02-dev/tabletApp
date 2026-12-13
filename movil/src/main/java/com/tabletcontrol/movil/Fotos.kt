package com.tabletcontrol.movil

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import com.tabletcontrol.comun.Http
import org.json.JSONObject
import java.io.ByteArrayOutputStream

/** v3 · Fotos para el marco de la tablet: se reducen en el móvil (máx. 1600 px) y van por la wifi. */
object Fotos {
    fun preparar(context: Context, uri: Uri, maxLado: Int = 1600): String? = runCatching {
        val cr = context.contentResolver
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
        var s = 1
        while (maxOf(o.outWidth, o.outHeight) / (s * 2) >= maxLado) s *= 2
        var b = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s }) } ?: return null
        // Girar según la orientación de la cámara
        val giro = cr.openInputStream(uri)?.use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
        val escala = minOf(1f, maxLado.toFloat() / maxOf(b.width, b.height))
        if (giro != 0f || escala < 1f) {
            val m = Matrix().apply { postScale(escala, escala); postRotate(giro) }
            b = Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true)
        }
        val out = ByteArrayOutputStream()
        b.compress(Bitmap.CompressFormat.JPEG, 82, out)
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }.getOrNull()

    /** Envía a las tablets v3 de la wifi. Devuelve a cuántas llegó. */
    fun enviar(context: Context, jpgBase64: String): Int =
        Conexion.alcanzables(context).count { t ->
            runCatching { Http.post("${t.url}/foto", JSONObject().put("jpg", jpgBase64).toString(), 30_000) }.isSuccess
        }
}
