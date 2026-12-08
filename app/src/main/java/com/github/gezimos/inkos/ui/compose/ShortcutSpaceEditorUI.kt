package com.github.gezimos.inkos.ui.compose

import android.graphics.Bitmap
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.gezimos.inkos.R
import com.github.gezimos.inkos.data.HomeWidgetEntry
import com.github.gezimos.inkos.data.ShortcutSpaceConfig
import com.github.gezimos.inkos.data.ShortcutSpaceItem
import com.github.gezimos.inkos.data.ShortcutSpaceItemKind
import com.github.gezimos.inkos.helper.IconPackUtility
import com.github.gezimos.inkos.helper.ShortcutSpaceHelper
import com.github.gezimos.inkos.style.Theme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ShortcutSpaceEditorContent(
    entry: HomeWidgetEntry,
    config: ShortcutSpaceConfig,
    onConfigChange: (ShortcutSpaceConfig) -> Unit,
    onPickIconPackClick: () -> Unit,
    onAddAppClick: () -> Unit,
    onAddAppShortcutClick: () -> Unit,
    onAddCustomShortcutClick: () -> Unit,
    onEditItemClick: (ShortcutSpaceItem) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (ShortcutSpaceItem) -> Unit,
    onRemoveWidget: () -> Unit
) {
    val context = LocalContext.current
    val textColor = Theme.colors.text
    val bgColor = Theme.colors.background
    val cardShape = RoundedCornerShape(12.dp)

    var installedPacks by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    LaunchedEffect(Unit) {
        installedPacks = withContext(Dispatchers.IO) {
            try {
                IconPackUtility.getInstalledIconPacks(context)
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
    val selectedPackLabel = remember(config.iconPackPackage, installedPacks) {
        if (config.iconPackPackage.isBlank()) {
            context.getString(R.string.shortcut_space_icon_pack_default)
        } else {
            installedPacks.firstOrNull { it.first == config.iconPackPackage }?.second
                ?: config.iconPackPackage
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Live Preview
        Text(
            text = stringResource(R.string.shortcut_space_preview).uppercase(),
            color = textColor.copy(alpha = 0.65f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .border(1.dp, textColor.copy(alpha = 0.25f), cardShape)
                .padding(12.dp)
        ) {
            ShortcutSpaceWidget(
                entry = entry,
                config = config,
                textColor = textColor,
                backgroundColor = bgColor,
                isEditMode = false,
                scrollable = false,
                onItemClick = {},
                onEditClick = {}
            )
        }

        // Editable top label
        OutlinedTextField(
            value = config.title,
            onValueChange = { onConfigChange(config.copy(title = it)) },
            label = { Text(stringResource(R.string.shortcut_space_title_label)) },
            placeholder = { Text(stringResource(R.string.shortcut_space_title_placeholder)) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = textColor,
                unfocusedTextColor = textColor,
                focusedBorderColor = textColor,
                unfocusedBorderColor = textColor.copy(alpha = 0.4f),
                focusedLabelColor = textColor,
                unfocusedLabelColor = textColor.copy(alpha = 0.7f),
                cursorColor = textColor
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("space_title_input")
        )

        // Layout & Appearance section
        Text(
            text = stringResource(R.string.shortcut_space_layout_section).uppercase(),
            color = textColor.copy(alpha = 0.65f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )

        // Columns 1..5 selector
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.shortcut_space_columns),
                color = textColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                (1..5).forEach { col ->
                    val selected = config.columns == col
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) textColor else bgColor)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) textColor else textColor.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onConfigChange(config.copy(columns = col)) }
                            .testTag("space_columns_$col"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = col.toString(),
                            color = if (selected) bgColor else textColor,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Show icons switch
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.shortcut_space_show_icons),
                color = textColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Switch(
                checked = config.showIcons,
                onCheckedChange = { checked ->
                    onConfigChange(
                        config.copy(
                            showIcons = checked,
                            showLabels = if (!checked) true else config.showLabels
                        )
                    )
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = bgColor,
                    checkedTrackColor = textColor,
                    uncheckedThumbColor = textColor,
                    uncheckedTrackColor = bgColor,
                    uncheckedBorderColor = textColor.copy(alpha = 0.5f)
                ),
                modifier = Modifier.testTag("space_show_icons_switch")
            )
        }

        // Show labels switch (only toggleable when icons are visible)
        if (config.showIcons) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.shortcut_space_show_labels),
                    color = textColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Switch(
                    checked = config.showLabels,
                    onCheckedChange = { onConfigChange(config.copy(showLabels = it)) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = bgColor,
                        checkedTrackColor = textColor,
                        uncheckedThumbColor = textColor,
                        uncheckedTrackColor = bgColor,
                        uncheckedBorderColor = textColor.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.testTag("space_show_labels_switch")
                )
            }
        }

        // Alignment selectors: Icons & Labels
        if (config.showIcons) {
            SpaceAlignmentSelector(
                title = stringResource(R.string.shortcut_space_icon_alignment),
                selectedAlignment = config.resolvedIconAlignment(),
                testTagPrefix = "space_icon_align",
                onSelect = { align -> onConfigChange(config.copy(iconAlignment = align)) }
            )
        }

        SpaceAlignmentSelector(
            title = stringResource(R.string.shortcut_space_label_alignment),
            selectedAlignment = config.resolvedLabelAlignment(),
            testTagPrefix = "space_label_align",
            onSelect = { align -> onConfigChange(config.copy(labelAlignment = align)) }
        )

        // Sliders: Font size, item spacing, icon size
        WidgetSliderRow(
            label = stringResource(R.string.shortcut_space_font_size),
            valueText = "${config.fontSizeSp} sp",
            value = config.fontSizeSp.toFloat(),
            valueRange = 8f..28f,
            onValueChange = { onConfigChange(config.copy(fontSizeSp = it.toInt())) }
        )

        WidgetSliderRow(
            label = stringResource(R.string.shortcut_space_item_spacing),
            valueText = "${config.itemSpacingDp} dp",
            value = config.itemSpacingDp.toFloat(),
            valueRange = 0f..28f,
            onValueChange = { onConfigChange(config.copy(itemSpacingDp = it.toInt())) }
        )

        if (config.showIcons) {
            WidgetSliderRow(
                label = stringResource(R.string.shortcut_space_icon_size),
                valueText = "${config.iconSizeDp} dp",
                value = config.iconSizeDp.toFloat(),
                valueRange = 20f..64f,
                onValueChange = { onConfigChange(config.copy(iconSizeDp = it.toInt())) }
            )

            // Icon theme selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
                    .clip(cardShape)
                    .border(1.dp, textColor.copy(alpha = 0.35f), cardShape)
                    .clickable { onPickIconPackClick() }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag("space_icon_pack_button"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Palette,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.shortcut_space_icon_pack),
                        color = textColor,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = selectedPackLabel,
                        color = textColor.copy(alpha = 0.65f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Items section
        Text(
            text = "${stringResource(R.string.shortcut_space_items_section).uppercase()} (${config.items.size})",
            color = textColor.copy(alpha = 0.65f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )

        // Add buttons row: App, App Shortcut, App Created Shortcut
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SpaceAddChip(
                text = stringResource(R.string.shortcut_space_add_app),
                testTagName = "space_add_app_button",
                onClick = onAddAppClick,
                modifier = Modifier.weight(1f)
            )
            SpaceAddChip(
                text = stringResource(R.string.shortcut_space_add_app_shortcut),
                testTagName = "space_add_shortcut_button",
                onClick = onAddAppShortcutClick,
                modifier = Modifier.weight(1f)
            )
            SpaceAddChip(
                text = stringResource(R.string.shortcut_space_add_create_shortcut),
                testTagName = "space_add_creator_button",
                onClick = onAddCustomShortcutClick,
                modifier = Modifier.weight(1f)
            )
        }

        if (config.items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .border(1.dp, textColor.copy(alpha = 0.2f), cardShape)
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.shortcut_space_items_empty),
                    color = textColor.copy(alpha = 0.6f),
                    fontSize = 13.sp
                )
            }
        } else {
            config.items.forEachIndexed { index, item ->
                SpaceItemEditorRow(
                    item = item,
                    config = config,
                    canMoveUp = index > 0,
                    canMoveDown = index < config.items.lastIndex,
                    onMoveUp = { onMoveItem(index, index - 1) },
                    onMoveDown = { onMoveItem(index, index + 1) },
                    onEdit = { onEditItemClick(item) },
                    onDelete = { onRemoveItem(item) }
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Delete widget button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clip(cardShape)
                .border(1.dp, textColor.copy(alpha = 0.5f), cardShape)
                .clickable { onRemoveWidget() }
                .padding(vertical = 12.dp)
                .testTag("space_remove_widget_button"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.home_widgets_delete),
                color = textColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun SpaceAlignmentSelector(
    title: String,
    selectedAlignment: Int,
    testTagPrefix: String,
    onSelect: (Int) -> Unit
) {
    val textColor = Theme.colors.text
    val bgColor = Theme.colors.background
    val options = listOf(
        0 to stringResource(R.string.left),
        1 to stringResource(R.string.center),
        2 to stringResource(R.string.right)
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            color = textColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { (value, label) ->
                val selected = selectedAlignment == value
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) textColor else bgColor)
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) textColor else textColor.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { onSelect(value) }
                        .testTag("${testTagPrefix}_$value"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (selected) bgColor else textColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SpaceAddChip(
    text: String,
    testTagName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val textColor = Theme.colors.text
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .border(1.5.dp, textColor, shape)
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 8.dp)
            .testTag(testTagName),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = null,
            tint = textColor,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = text,
            color = textColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SpaceItemEditorRow(
    item: ShortcutSpaceItem,
    config: ShortcutSpaceConfig,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val textColor = Theme.colors.text
    val shape = RoundedCornerShape(10.dp)
    val initialThumb = remember(
        item.id,
        item.customImagePath,
        item.customIconPackPackage,
        item.customIconDrawableName,
        config.iconPackPackage
    ) { ShortcutSpaceHelper.getCachedItemIconBitmap(item, config, 96) }
    var thumbBitmap by remember(
        item.id,
        item.customImagePath,
        item.customIconPackPackage,
        item.customIconDrawableName,
        config.iconPackPackage
    ) { mutableStateOf(initialThumb) }

    if (thumbBitmap == null) {
        LaunchedEffect(
            item.id,
            item.customImagePath,
            item.customIconPackPackage,
            item.customIconDrawableName,
            config.iconPackPackage
        ) {
            thumbBitmap = withContext(Dispatchers.IO) {
                ShortcutSpaceHelper.loadItemIconBitmap(context, item, config, 96)
            }
        }
    }

    val kindLabel = when (item.kind) {
        ShortcutSpaceItemKind.APP -> stringResource(R.string.shortcut_space_add_app)
        ShortcutSpaceItemKind.APP_SHORTCUT -> stringResource(R.string.shortcut_space_add_app_shortcut)
        ShortcutSpaceItemKind.PINNED_SHORTCUT,
        ShortcutSpaceItemKind.CUSTOM_INTENT_SHORTCUT -> stringResource(R.string.shortcut_space_add_create_shortcut)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, textColor.copy(alpha = 0.25f), shape)
            .clickable { onEdit() }
            .padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp)
            .testTag("space_editor_item_${item.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val bmp = thumbBitmap
        if (bmp != null && !bmp.isRecycled) {
            val imageBitmap = remember(bmp) { bmp.asImageBitmap() }
            Image(
                bitmap = imageBitmap,
                contentDescription = item.label,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(6.dp))
            )
        } else {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .border(1.dp, textColor.copy(alpha = 0.25f), RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Apps,
                    contentDescription = null,
                    tint = textColor.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.label.ifBlank { item.packageName },
                color = textColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = kindLabel,
                color = textColor.copy(alpha = 0.55f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(
            onClick = onMoveUp,
            enabled = canMoveUp,
            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowUp,
                contentDescription = stringResource(R.string.home_widgets_move_up),
                tint = textColor.copy(alpha = if (canMoveUp) 0.9f else 0.25f)
            )
        }
        IconButton(
            onClick = onMoveDown,
            enabled = canMoveDown,
            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = stringResource(R.string.home_widgets_move_down),
                tint = textColor.copy(alpha = if (canMoveDown) 0.9f else 0.25f)
            )
        }
        IconButton(
            onClick = onEdit,
            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Edit,
                contentDescription = stringResource(R.string.shortcut_space_item_edit_title),
                tint = textColor
            )
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = stringResource(R.string.home_widgets_delete),
                tint = textColor.copy(alpha = 0.75f)
            )
        }
    }
}
