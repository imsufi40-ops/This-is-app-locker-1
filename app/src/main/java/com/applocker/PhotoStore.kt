package com.applocker

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.os.Environment
import java.io.File

/**
 * Photo file name format:  <time millis>_<RESULT>_<package>.jpg
 * RESULT is OK (correct unlock), WRONG (wrong attempt) or FAKE (fake crash screen closed).
 */
object PhotoStore {

    fun dir(c: Context): File {
        val base = c.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: c.filesDir
        val d = File(base, "intruders")
        d.mkdirs()
        return d
    }

    fun load(f: File, sample: Int): Bitmap? {
        return try {
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = BitmapFactory.decodeFile(f.path, opts) ?: return null
            val deg = when (ExifInterface(f.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
                6 -> 90f
                3 -> 180f
                8 -> 270f
                else -> 0f
            }
            if (deg == 0f) {
                bmp
            } else {
                val m = Matrix().apply { postRotate(deg) }
                Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
            }
        } catch (e: Exception) {
            null
        }
    }
}
