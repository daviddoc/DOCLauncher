package com.github.gezimos.inkos.helper

import com.github.gezimos.inkos.data.FolderSortOrder
import org.junit.Assert.assertEquals
import org.junit.Test

class FolderWidgetHelperTest {

    private val sampleEntries = listOf(
        FolderEntryItem(
            documentId = "1",
            uriString = "content://doc/1",
            name = "zebra.pdf",
            mimeType = "application/pdf",
            isDirectory = false,
            sizeBytes = 2048,
            lastModifiedMillis = 3000L
        ),
        FolderEntryItem(
            documentId = "2",
            uriString = "content://doc/2",
            name = "Books",
            mimeType = "vnd.android.document/directory",
            isDirectory = true,
            sizeBytes = 0,
            lastModifiedMillis = 1000L
        ),
        FolderEntryItem(
            documentId = "3",
            uriString = "content://doc/3",
            name = ".hidden",
            mimeType = "text/plain",
            isDirectory = false,
            sizeBytes = 10,
            lastModifiedMillis = 5000L
        ),
        FolderEntryItem(
            documentId = "4",
            uriString = "content://doc/4",
            name = "alpha.epub",
            mimeType = "application/epub+zip",
            isDirectory = false,
            sizeBytes = 5000,
            lastModifiedMillis = 2000L
        )
    )

    @Test
    fun `filterAndSortEntries hides dotfiles by default and places folders first`() {
        val sorted = FolderWidgetHelper.filterAndSortEntries(
            items = sampleEntries,
            sortOrder = FolderSortOrder.NAME,
            showHiddenFiles = false,
            showFoldersFirst = true
        )
        assertEquals(listOf("Books", "alpha.epub", "zebra.pdf"), sorted.map { it.name })
    }

    @Test
    fun `filterAndSortEntries sorts by recent modified descending and respects showHidden`() {
        val sorted = FolderWidgetHelper.filterAndSortEntries(
            items = sampleEntries,
            sortOrder = FolderSortOrder.MODIFIED_DESC,
            showHiddenFiles = true,
            showFoldersFirst = false
        )
        assertEquals(listOf(".hidden", "zebra.pdf", "alpha.epub", "Books"), sorted.map { it.name })
    }

    @Test
    fun `filterAndSortEntries sorts by extension in TYPE mode`() {
        val sorted = FolderWidgetHelper.filterAndSortEntries(
            items = sampleEntries,
            sortOrder = FolderSortOrder.TYPE,
            showHiddenFiles = false,
            showFoldersFirst = true
        )
        assertEquals(listOf("Books", "alpha.epub", "zebra.pdf"), sorted.map { it.name })
    }

    @Test
    fun `fileExtension and formatFileSize format cleanly`() {
        assertEquals("pdf", FolderWidgetHelper.fileExtension("Report.PDF"))
        assertEquals("", FolderWidgetHelper.fileExtension(".gitignore"))
        assertEquals("", FolderWidgetHelper.fileExtension("README"))

        assertEquals("0 B", FolderWidgetHelper.formatFileSize(0))
        assertEquals("512 B", FolderWidgetHelper.formatFileSize(512))
        assertEquals("2 KB", FolderWidgetHelper.formatFileSize(2048))
        assertEquals("1.5 MB", FolderWidgetHelper.formatFileSize(1_572_864))
    }
}
