package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class MediaStorageHelper(private val context: Context) {

    private val assetsDir: File by lazy {
        File(context.filesDir, "studio_assets").apply { mkdirs() }
    }

    private val bitmapCache = object : LruCache<String, Bitmap>(24) {}

    fun importUriToInternalPng(uri: Uri, prefix: String): String? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val maxDim = 1920
            var sampleSize = 1
            while (boundsOpts.outWidth / sampleSize > maxDim || boundsOpts.outHeight / sampleSize > maxDim) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val file = File(assetsDir, "${prefix}_${UUID.randomUUID()}.png")
            FileOutputStream(file).use { out ->
                decoded.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            bitmapCache.put(file.absolutePath, decoded)
            file.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun getBitmap(path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        bitmapCache.get(path)?.let { cached ->
            if (!cached.isRecycled) return cached
        }
        val file = File(path)
        if (!file.exists()) return null
        val bmp = BitmapFactory.decodeFile(file.absolutePath) ?: return null
        bitmapCache.put(path, bmp)
        return bmp
    }

    fun encodeFileToBase64(path: String?): String? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return try {
            val bytes = file.readBytes()
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    fun decodeBase64ToFile(base64: String?, prefix: String): String? {
        if (base64.isNullOrBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val file = File(assetsDir, "${prefix}_${UUID.randomUUID()}.png")
            FileOutputStream(file).use { out ->
                val bos = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.PNG, 95, bos)
                out.write(bos.toByteArray())
            }
            bitmapCache.put(file.absolutePath, bmp)
            file.absolutePath
        } catch (_: Exception) {
            null
        }
    }
}
