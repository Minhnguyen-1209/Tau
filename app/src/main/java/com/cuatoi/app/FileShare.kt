package com.cuatoi.app

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import java.io.File
import java.io.FileNotFoundException

/** Cho app khác (xem ảnh, đọc PDF, cài APK...) đọc file trong thư mục Tải xuống mà không cần thư viện androidx. */
class FileShare : ContentProvider() {
    companion object {
        const val AUTH = "com.cuatoi.app.files"
        fun uriFor(f: File): Uri = Uri.parse("content://$AUTH/dl/" + Uri.encode(f.name))
        fun mime(f: File): String {
            val ext = f.extension.lowercase()
            return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
                ?: if (ext == "apk") "application/vnd.android.package-archive" else "*/*"
        }
    }

    private fun resolve(uri: Uri): File {
        val segs = uri.pathSegments
        if (segs.size >= 2 && segs[0] == "st") {
            val sf = File(File(context!!.filesDir, "stickers"), segs[1])
            if (segs[1].contains("/") || !sf.isFile) throw FileNotFoundException(segs[1])
            return sf
        }
        val name = uri.lastPathSegment ?: throw FileNotFoundException()
        val dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val f = File(dir, name)
        if (name.contains("/") || !f.isFile) throw FileNotFoundException(name)
        return f
    }

    override fun onCreate() = true
    override fun getType(uri: Uri): String? = try { mime(resolve(uri)) } catch (e: Exception) { null }
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor =
        ParcelFileDescriptor.open(resolve(uri), ParcelFileDescriptor.MODE_READ_ONLY)

    override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? {
        val f = try { resolve(uri) } catch (e: Exception) { return null }
        val c = MatrixCursor(arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE))
        c.addRow(arrayOf(f.name, f.length()))
        return c
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<out String>?) = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
}
