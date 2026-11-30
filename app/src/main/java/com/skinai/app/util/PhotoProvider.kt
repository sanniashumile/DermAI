package com.skinai.app.util

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

/**
 * Serves the app's saved scan photos, which are stored encrypted on disk.
 *
 * Photos are saved as `files/scans/<name>.enc` and referred to by
 * `content://<package>.photos/<name>.enc`. Opening that URI decrypts the photo in memory and
 * streams it through a pipe, so the plain image is never written to disk. Image loading (Coil),
 * the PDF report and the heatmap all read photos through this URI and need no changes.
 *
 * Not exported: only DermAI itself can open these URIs.
 */
class PhotoProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun getType(uri: Uri): String = "image/jpeg"

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw SecurityException("Photos are read-only")
        val ctx = context ?: throw FileNotFoundException("No context")
        val file = fileFor(ctx, uri) ?: throw FileNotFoundException(uri.toString())
        val plain = try {
            Crypto.decrypt(file.readBytes())
        } catch (e: Exception) {
            throw FileNotFoundException("Photo can't be read: ${e.message}")
        }
        val (read, write) = ParcelFileDescriptor.createReliablePipe()
        Thread {
            try {
                ParcelFileDescriptor.AutoCloseOutputStream(write).use { it.write(plain) }
            } catch (e: IOException) {
                // the reader closed early (for example only the image size was needed)
                runCatching { write.closeWithError(e.message) }
            }
        }.start()
        return read
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    companion object {
        private const val DIR = "scans"

        fun authority(context: Context) = "${context.packageName}.photos"

        fun photoDir(context: Context) = File(context.filesDir, DIR).apply { mkdirs() }

        /** Encrypts [jpeg] into the photo folder and returns the URI to store with the scan. */
        fun save(context: Context, name: String, jpeg: ByteArray): Uri {
            val fileName = "$name.enc"
            File(photoDir(context), fileName).writeBytes(Crypto.encrypt(jpeg))
            return Uri.Builder().scheme("content").authority(authority(context)).appendPath(fileName).build()
        }

        /** The encrypted file behind [uri], or null if it isn't one of ours. Blocks path tricks. */
        private fun fileFor(context: Context, uri: Uri): File? {
            if (uri.authority != authority(context)) return null
            val name = uri.lastPathSegment ?: return null
            if (name.contains('/') || name.contains("..") || !name.endsWith(".enc")) return null
            return File(photoDir(context), name).takeIf { it.isFile }
        }
    }
}
