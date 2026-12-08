package com.github.gezimos.inkos.helper

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import com.github.gezimos.inkos.data.FolderSortOrder
import com.github.gezimos.inkos.data.FolderWidgetConfig
import java.util.Locale

data class FolderEntryItem(
    val documentId: String,
    val uriString: String,
    val name: String,
    val mimeType: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMillis: Long
)

sealed class FolderLoadResult {
    data object NotConfigured : FolderLoadResult()
    data object PermissionRevoked : FolderLoadResult()
    data class Loaded(
        val folderName: String,
        val items: List<FolderEntryItem>
    ) : FolderLoadResult()
    data class Error(val message: String) : FolderLoadResult()
}

/**
 * Play-Policy compliant folder reader powered exclusively by Android's Storage Access Framework
 * (OpenDocumentTree + DocumentsContract). Requires zero broad storage permissions.
 */
object FolderWidgetHelper {

    private val CHILD_PROJECTION = arrayOf(
        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_MIME_TYPE,
        DocumentsContract.Document.COLUMN_SIZE,
        DocumentsContract.Document.COLUMN_LAST_MODIFIED
    )

    private val DIR_NAME_PROJECTION = arrayOf(
        DocumentsContract.Document.COLUMN_DISPLAY_NAME
    )

    fun hasPersistedReadPermission(context: Context, treeUriString: String): Boolean {
        if (treeUriString.isBlank()) return false
        return try {
            val target = Uri.parse(treeUriString)
            context.contentResolver.persistedUriPermissions.any { perm ->
                perm.uri == target && perm.isReadPermission
            }
        } catch (_: Exception) {
            false
        }
    }

    fun resolveTreeDisplayName(context: Context, treeUri: Uri): String {
        try {
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
            context.contentResolver.query(docUri, DIR_NAME_PROJECTION, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val name = if (idx >= 0) cursor.getString(idx) else null
                    if (!name.isNullOrBlank()) return name
                }
            }
        } catch (_: Exception) {
            // Fall back to parsing the document ID path below
        }
        return parseFallbackFolderName(treeUri.toString())
    }

    internal fun parseFallbackFolderName(uriString: String): String {
        val decoded = Uri.decode(uriString)
        val afterColon = decoded.substringAfterLast(':')
        val cleaned = afterColon.trimEnd('/')
        val segment = cleaned.substringAfterLast('/').trim()
        return segment.ifBlank { decoded.substringAfterLast('/').ifBlank { "" } }
    }

    fun loadFolderEntries(
        context: Context,
        config: FolderWidgetConfig,
        currentDocumentId: String? = null
    ): FolderLoadResult {
        val treeUriString = config.treeUri.trim()
        if (treeUriString.isBlank()) return FolderLoadResult.NotConfigured

        val treeUri = try {
            Uri.parse(treeUriString)
        } catch (_: Exception) {
            return FolderLoadResult.NotConfigured
        }

        val targetDocId = try {
            currentDocumentId?.takeIf { it.isNotBlank() }
                ?: DocumentsContract.getTreeDocumentId(treeUri)
        } catch (_: Exception) {
            return FolderLoadResult.PermissionRevoked
        }

        val childrenUri = try {
            DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, targetDocId)
        } catch (_: Exception) {
            return FolderLoadResult.PermissionRevoked
        }

        val folderName = runCatching {
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, targetDocId)
            context.contentResolver.query(docUri, DIR_NAME_PROJECTION, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    if (idx >= 0) c.getString(idx) else null
                } else null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: config.folderDisplayName.ifBlank { parseFallbackFolderName(treeUriString) }

        return try {
            val rawItems = mutableListOf<FolderEntryItem>()
            context.contentResolver.query(childrenUri, CHILD_PROJECTION, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                while (cursor.moveToNext()) {
                    val docId = if (idIdx >= 0) cursor.getString(idIdx) else null
                    val displayName = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                    if (docId.isNullOrBlank() || displayName.isNullOrBlank()) continue

                    val mime = (if (mimeIdx >= 0) cursor.getString(mimeIdx) else null)
                        ?.takeIf { it.isNotBlank() } ?: "application/octet-stream"
                    val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                    val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) cursor.getLong(sizeIdx).coerceAtLeast(0L) else 0L
                    val lastMod = if (modIdx >= 0 && !cursor.isNull(modIdx)) cursor.getLong(modIdx).coerceAtLeast(0L) else 0L
                    val itemUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)

                    rawItems.add(
                        FolderEntryItem(
                            documentId = docId,
                            uriString = itemUri.toString(),
                            name = displayName,
                            mimeType = mime,
                            isDirectory = isDir,
                            sizeBytes = size,
                            lastModifiedMillis = lastMod
                        )
                    )
                }
            } ?: run {
                return if (!hasPersistedReadPermission(context, treeUriString)) {
                    FolderLoadResult.PermissionRevoked
                } else {
                    FolderLoadResult.Loaded(folderName, emptyList())
                }
            }

            val filteredAndSorted = filterAndSortEntries(
                items = rawItems,
                sortOrder = config.resolvedSortOrder(),
                showHiddenFiles = config.showHiddenFiles,
                showFoldersFirst = config.showFoldersFirst
            )
            FolderLoadResult.Loaded(folderName = folderName, items = filteredAndSorted)
        } catch (_: SecurityException) {
            FolderLoadResult.PermissionRevoked
        } catch (e: Exception) {
            if (!hasPersistedReadPermission(context, treeUriString)) {
                FolderLoadResult.PermissionRevoked
            } else {
                FolderLoadResult.Error(e.message ?: "Unable to read folder")
            }
        }
    }

    internal fun filterAndSortEntries(
        items: List<FolderEntryItem>,
        sortOrder: FolderSortOrder,
        showHiddenFiles: Boolean,
        showFoldersFirst: Boolean
    ): List<FolderEntryItem> {
        val visible = if (showHiddenFiles) {
            items
        } else {
            items.filterNot { it.name.startsWith(".") }
        }

        val nameComparator = Comparator<FolderEntryItem> { a, b ->
            a.name.lowercase(Locale.getDefault()).compareTo(b.name.lowercase(Locale.getDefault()))
        }

        val primaryComparator: Comparator<FolderEntryItem> = when (sortOrder) {
            FolderSortOrder.NAME -> nameComparator
            FolderSortOrder.MODIFIED_DESC -> Comparator<FolderEntryItem> { a, b ->
                b.lastModifiedMillis.compareTo(a.lastModifiedMillis)
            }.then(nameComparator)
            FolderSortOrder.TYPE -> Comparator<FolderEntryItem> { a, b ->
                val extA = if (a.isDirectory) "" else fileExtension(a.name)
                val extB = if (b.isDirectory) "" else fileExtension(b.name)
                extA.compareTo(extB)
            }.then(nameComparator)
        }

        val finalComparator = if (showFoldersFirst) {
            Comparator<FolderEntryItem> { a, b ->
                when {
                    a.isDirectory && !b.isDirectory -> -1
                    !a.isDirectory && b.isDirectory -> 1
                    else -> 0
                }
            }.then(primaryComparator)
        } else {
            primaryComparator
        }

        return visible.sortedWith(finalComparator)
    }

    fun openDocument(context: Context, item: FolderEntryItem): Boolean {
        val uri = try {
            Uri.parse(item.uriString)
        } catch (_: Exception) {
            return false
        }
        val resolvedMime = resolveMimeType(item.name, item.mimeType)
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, resolvedMime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (tryStartActivity(context, viewIntent)) return true

        val fallbackIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(fallbackIntent, item.name).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return tryStartActivity(context, chooser)
    }

    fun openFolderInFilesApp(
        context: Context,
        treeUriString: String,
        currentDocumentId: String? = null
    ): Boolean {
        if (treeUriString.isBlank()) return false
        val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return false
        val docUri = runCatching {
            val docId = currentDocumentId?.takeIf { it.isNotBlank() }
                ?: DocumentsContract.getTreeDocumentId(treeUri)
            DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        }.getOrDefault(treeUri)

        val dirIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(docUri, DocumentsContract.Document.MIME_TYPE_DIR)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (tryStartActivity(context, dirIntent)) return true

        val rawIntent = Intent(Intent.ACTION_VIEW, docUri).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return tryStartActivity(context, rawIntent)
    }

    private fun tryStartActivity(context: Context, intent: Intent): Boolean {
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun resolveMimeType(name: String, reportedMime: String): String {
        if (reportedMime.isNotBlank() &&
            reportedMime != "application/octet-stream" &&
            reportedMime != "*/*"
        ) {
            return reportedMime
        }
        val ext = fileExtension(name)
        if (ext.isNotBlank()) {
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)?.let { return it }
        }
        return "*/*"
    }

    fun fileExtension(name: String): String {
        val trimmed = name.trim()
        val dotIdx = trimmed.lastIndexOf('.')
        if (dotIdx <= 0 || dotIdx == trimmed.lastIndex) return ""
        return trimmed.substring(dotIdx + 1).lowercase(Locale.ROOT)
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> "${(bytes / kb).toInt().coerceAtLeast(1)} KB"
            bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / mb)
            else -> String.format(Locale.US, "%.1f GB", bytes / gb)
        }
    }
}
