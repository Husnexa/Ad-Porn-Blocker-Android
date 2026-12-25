package pk.husnexa.removephoneads

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File
import java.io.FileNotFoundException

/** Lets the phone's installer read the downloaded update, and nothing else. */
class UpdateFile : ContentProvider() {
    private fun file(uri: Uri): File {
        val file = Update.apk(context!!)
        if (uri.path != "/$NAME" || !file.exists()) throw FileNotFoundException()
        return file
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw FileNotFoundException()
        return ParcelFileDescriptor.open(file(uri), ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun query(uri: Uri, columns: Array<out String>?, where: String?, args: Array<out String>?, order: String?): Cursor {
        val wanted = columns ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        val size = file(uri).length()
        return MatrixCursor(wanted).apply {
            addRow(wanted.map { if (it == OpenableColumns.DISPLAY_NAME) NAME else if (it == OpenableColumns.SIZE) size else null })
        }
    }

    override fun onCreate() = true
    override fun getType(uri: Uri) = TYPE
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun update(uri: Uri, values: ContentValues?, where: String?, args: Array<out String>?) = 0
    override fun delete(uri: Uri, where: String?, args: Array<out String>?) = 0

    companion object {
        private const val NAME = "AdPornBlocker.apk"
        private const val TYPE = "application/vnd.android.package-archive"

        /** Android's own question "Do you want to update this app?". Android refuses a file that is not signed with this app's key. */
        fun installer(context: Context): Intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(Uri.parse("content://${context.packageName}.update/$NAME"), TYPE)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
