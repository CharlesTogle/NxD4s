package com.nxd4s.app.scan

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.IOException
import kotlin.math.min

/** A decoded photo: upright and uncropped, plus the original photo's size. */
class DecodedPhoto(val photo: Bitmap, val originalWidth: Int, val originalHeight: Int)

/** Loads a photo upright and downsampled. The whole photo is kept: the method stretches it, not crops it. */
object PhotoDecoder {
    /** Decoding stops halving above this short side; 4x the 256 px working size is plenty. */
    private const val TARGET_SHORT_SIDE = 1024

    fun decode(resolver: ContentResolver, uri: Uri): DecodedPhoto {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val shortSide = min(bounds.outWidth, bounds.outHeight)
        if (shortSide <= 0) throw IOException("Not an image")

        var sampleSize = 1
        while (shortSide / (sampleSize * 2) >= TARGET_SHORT_SIDE) sampleSize *= 2
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw IOException("Could not decode image")
        val upright = rotateUpright(decoded, readOrientation(resolver, uri))
        val scale = bounds.outWidth.toDouble() / decoded.width
        return DecodedPhoto(
            photo = upright,
            originalWidth = (upright.width * scale).toInt(),
            originalHeight = (upright.height * scale).toInt(),
        )
    }

    private fun readOrientation(resolver: ContentResolver, uri: Uri): Int =
        resolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL

    private fun rotateUpright(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
