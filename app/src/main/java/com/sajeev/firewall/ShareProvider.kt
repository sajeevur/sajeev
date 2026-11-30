package com.sajeev.firewall

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File

/** Serves files from cache/share/ (read-only) so other apps can receive a shared screenshot. */
class ShareProvider : ContentProvider() {
    companion object {
        const val AUTH = "com.sajeev.firewall.share"
        fun dir(c: android.content.Context) = File(c.cacheDir, "share").apply { mkdirs() }
        fun uri(name: String): Uri = Uri.parse("content://$AUTH/$name")
    }
    private fun file(u: Uri) = File(dir(context!!), File(u.lastPathSegment ?: "").name)
    override fun onCreate() = true
    override fun getType(u: Uri) = if (u.toString().endsWith(".png")) "image/png" else "text/plain"
    override fun openFile(u: Uri, mode: String): ParcelFileDescriptor =
        ParcelFileDescriptor.open(file(u), ParcelFileDescriptor.MODE_READ_ONLY)
    override fun query(u: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor {
        val f = file(u)
        return MatrixCursor(arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)).apply { addRow(arrayOf(f.name, f.length())) }
    }
    override fun insert(u: Uri, v: ContentValues?): Uri? = null
    override fun delete(u: Uri, s: String?, a: Array<out String>?) = 0
    override fun update(u: Uri, v: ContentValues?, s: String?, a: Array<out String>?) = 0
}
