package com.github.gezimos.inkos.ui.compose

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.gezimos.inkos.R
import com.github.gezimos.inkos.data.FolderSortOrder
import com.github.gezimos.inkos.data.FolderWidgetConfig
import com.github.gezimos.inkos.style.SettingsTheme
import com.github.gezimos.inkos.style.Theme

@Composable
fun FolderWidgetConfigContent(
    config: FolderWidgetConfig,
    onConfigChange: (FolderWidgetConfig) -> Unit,
    onPickFolderClick: () -> Unit,
    onRemove: () -> Unit
) {
    val textColor = Theme.colors.text
    val bgColor = Theme.colors.background
    val cardShape = RoundedCornerShape(12.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Folder selector card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 60.dp)
                .clip(cardShape)
                .border(1.5.dp, textColor, cardShape)
                .clickable { onPickFolderClick() }
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .testTag("folder_widget_pick_button"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.FolderOpen,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(
                        if (config.treeUri.isBlank()) R.string.folder_widget_choose_folder
                        else R.string.folder_widget_change_folder
                    ),
                    color = textColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = config.folderDisplayName.ifBlank {
                        stringResource(R.string.folder_widget_none_selected)
                    },
                    color = textColor.copy(alpha = 0.68f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Custom title
        OutlinedTextField(
            value = config.title,
            onValueChange = { onConfigChange(config.copy(title = it)) },
            label = { Text(stringResource(R.string.folder_widget_title_label)) },
            placeholder = {
                Text(
                    config.folderDisplayName.ifBlank {
                        stringResource(R.string.folder_widget_title_placeholder)
                    }
                )
            },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = textColor,
                unfocusedTextColor = textColor,
                focusedBorderColor = textColor,
                unfocusedBorderColor = textColor.copy(alpha = 0.4f),
                focusedLabelColor = textColor,
                unfocusedLabelColor = textColor.copy(alpha = 0.65f),
                cursorColor = textColor
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("folder_widget_title_input")
        )

        // Sort order pills
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .border(1.dp, textColor.copy(alpha = 0.25f), cardShape)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.folder_widget_sort_title).uppercase(),
                style = SettingsTheme.typography.title,
                color = textColor.copy(alpha = 0.72f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            val sortOptions = listOf(
                FolderSortOrder.NAME to R.string.folder_widget_sort_name,
                FolderSortOrder.MODIFIED_DESC to R.string.folder_widget_sort_recent,
                FolderSortOrder.TYPE to R.string.folder_widget_sort_type
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val activeSort = config.resolvedSortOrder()
                sortOptions.forEach { (order, labelRes) ->
                    val selected = activeSort == order
                    val pillShape = RoundedCornerShape(8.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(pillShape)
                            .background(if (selected) textColor else bgColor)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) textColor else textColor.copy(alpha = 0.35f),
                                shape = pillShape
                            )
                            .clickable { onConfigChange(config.copy(sortOrder = order)) }
                            .padding(horizontal = 6.dp, vertical = 8.dp)
                            .testTag("folder_widget_sort_${order.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(labelRes),
                            color = if (selected) bgColor else textColor,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Toggles
        FolderConfigSwitchRow(
            title = stringResource(R.string.folder_widget_folders_first),
            checked = config.showFoldersFirst,
            testTagName = "folder_widget_folders_first_toggle",
            onCheckedChange = { onConfigChange(config.copy(showFoldersFirst = it)) }
        )

        FolderConfigSwitchRow(
            title = stringResource(R.string.folder_widget_show_details),
            checked = config.showFileDetails,
            testTagName = "folder_widget_show_details_toggle",
            onCheckedChange = { onConfigChange(config.copy(showFileDetails = it)) }
        )

        FolderConfigSwitchRow(
            title = stringResource(R.string.folder_widget_show_hidden),
            checked = config.showHiddenFiles,
            testTagName = "folder_widget_show_hidden_toggle",
            onCheckedChange = { onConfigChange(config.copy(showHiddenFiles = it)) }
        )

        // Sliders
        WidgetSliderRow(
            label = stringResource(R.string.shortcut_space_font_size),
            valueText = "${config.fontSizeSp} sp",
            value = config.fontSizeSp.toFloat(),
            valueRange = 11f..20f,
            onValueChange = { onConfigChange(config.copy(fontSizeSp = it.toInt())) }
        )

        WidgetSliderRow(
            label = stringResource(R.string.folder_widget_max_height),
            valueText = "${config.maxHeightDp} dp",
            value = config.maxHeightDp.toFloat(),
            valueRange = 160f..460f,
            onValueChange = { onConfigChange(config.copy(maxHeightDp = it.toInt())) }
        )

        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clip(cardShape)
                .border(1.dp, textColor.copy(alpha = 0.5f), cardShape)
                .clickable { onRemove() }
                .padding(vertical = 12.dp)
                .testTag("folder_widget_remove_button"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.home_widgets_delete),
                color = textColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun FolderConfigSwitchRow(
    title: String,
    checked: Boolean,
    testTagName: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val textColor = Theme.colors.text
    val bgColor = Theme.colors.background
    val cardShape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clip(cardShape)
            .border(1.dp, textColor.copy(alpha = 0.25f), cardShape)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag(testTagName),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = textColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = bgColor,
                checkedTrackColor = textColor,
                uncheckedThumbColor = textColor,
                uncheckedTrackColor = bgColor,
                uncheckedBorderColor = textColor.copy(alpha = 0.5f)
            )
        )
    }
}
