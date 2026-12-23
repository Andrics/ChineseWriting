package io.github.andrics.chinesewriting.platform

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import io.github.andrics.chinesewriting.core.progress.BackupFolder
import java.io.IOException

/** A folder that the user chose in the system's folder picker. */
class DocumentFolder(private val resolver: ContentResolver, private val tree: Uri) : BackupFolder {
    private val folderId get() = DocumentsContract.getTreeDocumentId(tree)

    fun displayName(): String? = access {
        val folder = DocumentsContract.buildDocumentUriUsingTree(tree, folderId)
        resolver.query(folder, arrayOf(Document.COLUMN_DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
    }

    override fun list(): List<String> = access { children().map { it.first } }

    override fun write(name: String, text: String) = access {
        val folder = DocumentsContract.buildDocumentUriUsingTree(tree, folderId)
        val file = DocumentsContract.createDocument(resolver, folder, "application/json", name)
            ?: throw IOException("Could not create $name")
        try {
            val output = resolver.openOutputStream(file) ?: throw IOException("Could not open $name")
            output.use { it.write(text.encodeToByteArray()) }
        } catch (e: Exception) {
            // An incomplete file must not look like a backup.
            DocumentsContract.deleteDocument(resolver, file)
            throw e
        }
    }

    override fun delete(name: String) = access {
        for ((childName, id) in children()) {
            if (childName == name) {
                DocumentsContract.deleteDocument(resolver, DocumentsContract.buildDocumentUriUsingTree(tree, id))
            }
        }
    }

    /** Names and ids of the files in the folder. */
    private fun children(): List<Pair<String, String>> {
        val uri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, folderId)
        val columns = arrayOf(Document.COLUMN_DISPLAY_NAME, Document.COLUMN_DOCUMENT_ID)
        val cursor = resolver.query(uri, columns, null, null, null) ?: throw IOException("Could not list the folder")
        return cursor.use {
            buildList { while (it.moveToNext()) add(it.getString(0).orEmpty() to it.getString(1)) }
        }
    }

    /** Folders can belong to any app, which reports a missing folder or permission in its own way. */
    private fun <T> access(action: () -> T): T = try {
        action()
    } catch (e: RuntimeException) {
        throw IOException("The folder can't be used", e)
    }

    companion object {
        const val PERMISSIONS = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    }
}
