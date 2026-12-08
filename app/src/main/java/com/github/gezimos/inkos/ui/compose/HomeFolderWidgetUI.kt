package com.github.gezimos.inkos.ui.compose

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.github.gezimos.inkos.R
import com.github.gezimos.inkos.data.FolderWidgetConfig
import com.github.gezimos.inkos.data.HomeWidgetEntry
import com.github.gezimos.inkos.helper.FolderEntryItem
import com.github.gezimos.inkos.helper.FolderLoadResult
import com.github.gezimos.inkos.helper.FolderWidgetHelper
import com.github.gezimos.inkos.style.Theme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

private data class FolderNavNode(
    val documentId: String,
    val label: String
)

/**
 * Native monochrome e-ink Folder widget for the Home screen.
 * Browses any user-selected device folder via Android SAF with inline subfolder navigation.
 */
@Composable
fun HomeFolderWidgetBlock(
    entry: HomeWidgetEntry,
    config: FolderWidgetConfig,
    onConfigureClick: () -> Unit,
    isFocused: Boolean = false,
    showEditMode: Boolean = false,
    fontFamily: FontFamily = FontFamily.Default,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val ink = Theme.colors.text
    val bg = Theme.colors.background
    val shape = RoundedCornerShape(10.dp)

    val navStack = remember(entry.id, config.treeUri) { mutableStateListOf<FolderNavNode>() }
    val currentSubfolder = navStack.lastOrNull()
    var refreshNonce by remember(entry.id, config.treeUri) { mutableIntStateOf(0) }
    var loadResult by remember(entry.id, config.treeUri) {
        mutableStateOf<FolderLoadResult?>(null)
    }

    // Automatically refresh folder contents when returning to Home
    DisposableEffect(lifecycleOwner, entry.id, config.treeUri) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && config.treeUri.isNotBlank()) {
                refreshNonce++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(
        entry.id,
        config.treeUri,
        config.sortOrder,
        config.showHiddenFiles,
        config.showFoldersFirst,
        currentSubfolder?.documentId,
        refreshNonce
    ) {
        loadResult = withContext(Dispatchers.IO) {
            FolderWidgetHelper.loadFolderEntries(
                context = context,
                config = config,
                currentDocumentId = currentSubfolder?.documentId
            )
        }
    }

    val defaultTitle = stringResource(R.string.widget_kind_folder)
    val rootTitle = config.resolvedTitle(defaultTitle)
    val headerTitle = currentSubfolder?.label ?: rootTitle
    val itemFontSp = config.fontSizeSp.coerceIn(11, 20)
    val maxListHeight = config.maxHeightDp.coerceIn(140, 480).dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .clip(shape)
            .border(
                width = if (isFocused || showEditMode) 2.dp else 1.dp,
                color = if (isFocused || showEditMode) ink else ink.copy(alpha = 0.42f),
                shape = shape
            )
            .background(bg, shape)
            .testTag("home_folder_widget_${entry.id}")
    ) {
        when (val result = loadResult) {
            null -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 76.dp)
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.folder_widget_loading),
                        style = TextStyle(
                            color = ink.copy(alpha = 0.65f),
                            fontSize = 13.sp,
                            fontFamily = fontFamily
                        )
                    )
                }
            }

            is FolderLoadResult.NotConfigured -> {
                FolderEmptyPrompt(
                    title = rootTitle,
                    subtitle = stringResource(R.string.folder_widget_not_configured_hint),
                    fontFamily = fontFamily,
                    onClick = {
                        GestureHelper.notifyElementClicked()
                        onConfigureClick()
                    }
                )
            }

            is FolderLoadResult.PermissionRevoked -> {
                FolderEmptyPrompt(
                    title = rootTitle,
                    subtitle = stringResource(R.string.folder_widget_permission_revoked_hint),
                    fontFamily = fontFamily,
                    onClick = {
                        GestureHelper.notifyElementClicked()
                        onConfigureClick()
                    }
                )
            }

            is FolderLoadResult.Error -> {
                FolderEmptyPrompt(
                    title = rootTitle,
                    subtitle = stringResource(R.string.folder_widget_error_hint),
                    fontFamily = fontFamily,
                    onClick = {
                        GestureHelper.notifyElementClicked()
                        if (showEditMode) onConfigureClick() else refreshNonce++
                    }
                )
            }

            is FolderLoadResult.Loaded -> {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Header bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 44.dp)
                            .padding(start = if (navStack.isNotEmpty()) 4.dp else 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (navStack.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        GestureHelper.notifyElementClicked()
                                        if (showEditMode) onConfigureClick()
                                        else if (navStack.isNotEmpty()) navStack.removeAt(navStack.lastIndex)
                                    }
                                    .testTag("folder_widget_back_${entry.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.folder_widget_back_cd),
                                    tint = ink,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = ink,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    GestureHelper.notifyElementClicked()
                                    if (showEditMode) {
                                        onConfigureClick()
                                    } else if (navStack.isNotEmpty()) {
                                        navStack.clear()
                                    } else {
                                        FolderWidgetHelper.openFolderInFilesApp(context, config.treeUri)
                                    }
                                }
                        ) {
                            Text(
                                text = headerTitle.uppercase(Locale.getDefault()),
                                style = TextStyle(
                                    color = ink,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.7.sp,
                                    fontFamily = fontFamily
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (navStack.isNotEmpty()) {
                                val breadcrumb = (listOf(rootTitle) + navStack.dropLast(1).map { it.label })
                                    .joinToString(" / ")
                                Text(
                                    text = breadcrumb,
                                    style = TextStyle(
                                        color = ink.copy(alpha = 0.6f),
                                        fontSize = 10.sp,
                                        fontFamily = fontFamily
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Refresh button
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    GestureHelper.notifyElementClicked()
                                    if (showEditMode) onConfigureClick() else refreshNonce++
                                }
                                .testTag("folder_widget_refresh_${entry.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.folder_widget_refresh_cd),
                                tint = ink.copy(alpha = 0.78f),
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        // Open in system Files app
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    GestureHelper.notifyElementClicked()
                                    if (showEditMode) {
                                        onConfigureClick()
                                    } else {
                                        val opened = FolderWidgetHelper.openFolderInFilesApp(
                                            context,
                                            config.treeUri,
                                            currentSubfolder?.documentId
                                        )
                                        if (!opened) {
                                            Toast.makeText(
                                                context,
                                                context.getString(R.string.folder_widget_cannot_open_file),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                }
                                .testTag("folder_widget_open_external_${entry.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = stringResource(R.string.folder_widget_open_external_cd),
                                tint = ink.copy(alpha = 0.78f),
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    HorizontalDivider(thickness = 1.dp, color = ink.copy(alpha = 0.2f))

                    if (result.items.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.folder_widget_empty_folder),
                                style = TextStyle(
                                    color = ink.copy(alpha = 0.62f),
                                    fontSize = 13.sp,
                                    fontFamily = fontFamily,
                                    textAlign = TextAlign.Center
                                )
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp, max = maxListHeight)
                                .testTag("folder_widget_list_${entry.id}")
                        ) {
                            items(
                                items = result.items,
                                key = { item -> item.documentId }
                            ) { item ->
                                FolderEntryRow(
                                    item = item,
                                    showDetails = config.showFileDetails,
                                    fontSizeSp = itemFontSp,
                                    fontFamily = fontFamily,
                                    onClick = {
                                        GestureHelper.notifyElementClicked()
                                        if (showEditMode) {
                                            onConfigureClick()
                                        } else if (item.isDirectory) {
                                            navStack.add(FolderNavNode(item.documentId, item.name))
                                        } else {
                                            val opened = FolderWidgetHelper.openDocument(context, item)
                                            if (!opened) {
                                                Toast.makeText(
                                                    context,
                                                    context.getString(R.string.folder_widget_cannot_open_file),
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showEditMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        GestureHelper.notifyElementClicked()
                        onConfigureClick()
                    }
                    .testTag("folder_widget_edit_button_${entry.id}"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .border(1.5.dp, ink, RoundedCornerShape(8.dp))
                        .background(bg, RoundedCornerShape(8.dp))
                        .padding(6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.home_widgets_configure),
                        tint = ink,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderEmptyPrompt(
    title: String,
    subtitle: String,
    fontFamily: FontFamily,
    onClick: () -> Unit
) {
    val ink = Theme.colors.text
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 68.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.FolderOpen,
            contentDescription = null,
            tint = ink,
            modifier = Modifier.size(28.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = TextStyle(
                    color = ink,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = fontFamily
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = TextStyle(
                    color = ink.copy(alpha = 0.72f),
                    fontSize = 12.sp,
                    fontFamily = fontFamily
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FolderEntryRow(
    item: FolderEntryItem,
    showDetails: Boolean,
    fontSizeSp: Int,
    fontFamily: FontFamily,
    onClick: () -> Unit
) {
    val ink = Theme.colors.text
    val ext = remember(item.name, item.isDirectory) {
        if (item.isDirectory) "" else FolderWidgetHelper.fileExtension(item.name).uppercase(Locale.ROOT)
    }
    val sizeLabel = remember(item.sizeBytes, item.isDirectory) {
        if (item.isDirectory || item.sizeBytes <= 0L) "" else FolderWidgetHelper.formatFileSize(item.sizeBytes)
    }
    val detailText = remember(ext, sizeLabel) {
        listOf(ext, sizeLabel).filter { it.isNotBlank() }.joinToString(" · ")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 44.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = folderItemIcon(item),
            contentDescription = null,
            tint = if (item.isDirectory) ink else ink.copy(alpha = 0.8f),
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = item.name,
            style = TextStyle(
                color = ink,
                fontSize = fontSizeSp.sp,
                fontWeight = if (item.isDirectory) FontWeight.SemiBold else FontWeight.Normal,
                fontFamily = fontFamily
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (item.isDirectory) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = ink.copy(alpha = 0.6f),
                modifier = Modifier.size(18.dp)
            )
        } else if (showDetails && detailText.isNotBlank()) {
            Text(
                text = detailText,
                style = TextStyle(
                    color = ink.copy(alpha = 0.6f),
                    fontSize = (fontSizeSp - 3).coerceAtLeast(10).sp,
                    fontFamily = fontFamily
                ),
                maxLines = 1
            )
        }
    }
}

private fun folderItemIcon(item: FolderEntryItem): ImageVector {
    if (item.isDirectory) return Icons.Rounded.Folder
    val mime = item.mimeType.lowercase(Locale.ROOT)
    val ext = FolderWidgetHelper.fileExtension(item.name)
    return when {
        mime == "application/pdf" || ext == "pdf" -> Icons.Rounded.PictureAsPdf
        ext in setOf("epub", "mobi", "azw3", "fb2", "cbz", "cbr") -> Icons.Rounded.MenuBook
        mime.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "svg") -> Icons.Rounded.Image
        mime.startsWith("audio/") || ext in setOf("mp3", "flac", "wav", "m4a", "ogg", "opus") -> Icons.Rounded.AudioFile
        mime.startsWith("video/") || ext in setOf("mp4", "mkv", "webm", "avi", "mov") -> Icons.Rounded.VideoFile
        ext in setOf("zip", "rar", "7z", "tar", "gz") || mime.contains("zip") -> Icons.Rounded.FolderZip
        ext == "apk" || mime == "application/vnd.android.package-archive" -> Icons.Rounded.Android
        mime.startsWith("text/") || ext in setOf("txt", "md", "doc", "docx", "odt", "rtf", "csv", "xls", "xlsx", "ppt", "pptx") -> Icons.Rounded.Description
        else -> Icons.AutoMirrored.Rounded.InsertDriveFile
    }
}
