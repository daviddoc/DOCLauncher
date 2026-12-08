package com.github.gezimos.inkos.ui.compose

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.gezimos.inkos.R
import com.github.gezimos.inkos.data.HomeWidgetEntry
import com.github.gezimos.inkos.data.ShortcutSpaceConfig
import com.github.gezimos.inkos.data.ShortcutSpaceItem
import com.github.gezimos.inkos.helper.ShapeHelper
import com.github.gezimos.inkos.helper.ShortcutSpaceHelper
import com.github.gezimos.inkos.style.Theme
import com.github.gezimos.inkos.style.rememberScreenScale
import com.github.gezimos.inkos.style.scaled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ShortcutSpaceWidget(
    entry: HomeWidgetEntry,
    config: ShortcutSpaceConfig,
    textColor: Color = Theme.colors.text,
    backgroundColor: Color = Theme.colors.background,
    labelFontFamily: FontFamily? = null,
    isEditMode: Boolean = false,
    scrollable: Boolean = true,
    onItemClick: (ShortcutSpaceItem) -> Unit,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val screenScale = rememberScreenScale()
    val containerShape = ShapeHelper.getRoundedCornerShape(
        textIslandsShape = 0,
        pillRadius = 14.dp.scaled(screenScale)
    )
    val columns = config.columns.coerceIn(1, 5)
    val spacing = config.itemSpacingDp.coerceIn(0, 32).dp.scaled(screenScale)
    val iconSize = config.iconSizeDp.coerceIn(18, 72).dp.scaled(screenScale)
    val fontSize = config.fontSizeSp.coerceIn(8, 28).sp
    val effectiveShowLabels = config.showLabels || !config.showIcons
    val iconAlignMode = config.resolvedIconAlignment()
    val labelAlignMode = config.resolvedLabelAlignment()
    val labelTextAlign = when (labelAlignMode) {
        0 -> TextAlign.Start
        2 -> TextAlign.End
        else -> TextAlign.Center
    }
    val rowPackAlign = if (config.showIcons) iconAlignMode else labelAlignMode

    @Suppress("UnusedBoxWithConstraintsScope")
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clipToBounds()
            .testTag("shortcut_space_widget_${entry.id}")
            .then(
                if (isEditMode) {
                    Modifier
                        .border(1.5.dp, textColor, containerShape)
                        .padding(8.dp.scaled(screenScale))
                } else {
                    Modifier
                }
            )
    ) {
        val canScrollInternally = scrollable && maxHeight != Dp.Infinity

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = when (labelAlignMode) {
                0 -> Alignment.Start
                2 -> Alignment.End
                else -> Alignment.CenterHorizontally
            }
        ) {
            if (config.title.isNotBlank()) {
                Text(
                    text = config.title,
                    color = textColor.copy(alpha = 0.72f),
                    fontSize = (config.fontSizeSp.coerceIn(10, 20)).sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = labelFontFamily,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = labelTextAlign,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp.scaled(screenScale))
                        .testTag("shortcut_space_title_${entry.id}")
                )
            }

            if (config.items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                        .clip(containerShape)
                        .border(1.dp, textColor.copy(alpha = 0.25f), containerShape)
                        .clickable {
                            GestureHelper.notifyElementClicked()
                            onEditClick()
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .testTag("shortcut_space_empty_${entry.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.shortcut_space_empty_hint),
                        color = textColor.copy(alpha = 0.6f),
                        fontSize = 13.sp,
                        fontFamily = labelFontFamily,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                val rows = remember(config.items, columns) {
                    config.items.chunked(columns)
                }
                val scrollState = rememberScrollState()
                val itemsModifier = if (canScrollInternally) {
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(scrollState, enabled = scrollState.maxValue > 0)
                } else {
                    Modifier.fillMaxWidth()
                }
                Column(
                    modifier = itemsModifier,
                    verticalArrangement = Arrangement.spacedBy(spacing)
                ) {
                    rows.forEach { rowItems ->
                        val remainder = columns - rowItems.size
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(spacing),
                            verticalAlignment = Alignment.Top
                        ) {
                            if (remainder > 0 && rowPackAlign == 2) {
                                repeat(remainder) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            } else if (remainder > 0 && rowPackAlign == 1) {
                                Spacer(modifier = Modifier.weight(remainder / 2f))
                            }
                            rowItems.forEach { item ->
                                ShortcutSpaceItemTile(
                                    item = item,
                                    spaceConfig = config,
                                    showIcon = config.showIcons,
                                    showLabel = effectiveShowLabels,
                                    iconAlignMode = iconAlignMode,
                                    labelAlignMode = labelAlignMode,
                                    iconSize = iconSize,
                                    fontSize = fontSize,
                                    textColor = textColor,
                                    labelFontFamily = labelFontFamily,
                                    onClick = {
                                        if (isEditMode) onEditClick() else onItemClick(item)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (remainder > 0 && rowPackAlign == 0) {
                                repeat(remainder) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            } else if (remainder > 0 && rowPackAlign == 1) {
                                Spacer(modifier = Modifier.weight(remainder / 2f))
                            }
                        }
                    }
                }
            }
        }

        if (isEditMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onEditClick() }
                    .testTag("shortcut_space_edit_button_${entry.id}"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .border(1.5.dp, textColor, RoundedCornerShape(8.dp))
                        .background(backgroundColor, RoundedCornerShape(8.dp))
                        .padding(6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.home_widgets_configure),
                        tint = textColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ShortcutSpaceItemTile(
    item: ShortcutSpaceItem,
    spaceConfig: ShortcutSpaceConfig,
    showIcon: Boolean,
    showLabel: Boolean,
    iconAlignMode: Int,
    labelAlignMode: Int,
    iconSize: androidx.compose.ui.unit.Dp,
    fontSize: androidx.compose.ui.unit.TextUnit,
    textColor: Color,
    labelFontFamily: FontFamily?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val iconSizePx = with(density) { iconSize.roundToPx().coerceAtLeast(32) }
    val initialIconBitmap = remember(
        item.id,
        item.packageName,
        item.activityClass,
        item.shortcutId,
        item.customImagePath,
        item.customIconPackPackage,
        item.customIconDrawableName,
        spaceConfig.iconPackPackage,
        iconSizePx,
        showIcon
    ) {
        if (showIcon) ShortcutSpaceHelper.getCachedItemIconBitmap(item, spaceConfig, iconSizePx) else null
    }
    var iconBitmap by remember(
        item.id,
        item.packageName,
        item.activityClass,
        item.shortcutId,
        item.customImagePath,
        item.customIconPackPackage,
        item.customIconDrawableName,
        spaceConfig.iconPackPackage,
        iconSizePx,
        showIcon
    ) { mutableStateOf(initialIconBitmap) }

    if (showIcon && iconBitmap == null) {
        LaunchedEffect(
            item.id,
            item.packageName,
            item.activityClass,
            item.shortcutId,
            item.customImagePath,
            item.customIconPackPackage,
            item.customIconDrawableName,
            spaceConfig.iconPackPackage,
            iconSizePx
        ) {
            iconBitmap = withContext(Dispatchers.IO) {
                ShortcutSpaceHelper.loadItemIconBitmap(context, item, spaceConfig, iconSizePx)
            }
        }
    }

    val iconHorizontalAlignment = when (iconAlignMode) {
        0 -> Alignment.Start
        2 -> Alignment.End
        else -> Alignment.CenterHorizontally
    }
    val labelTextAlign = when (labelAlignMode) {
        0 -> TextAlign.Start
        2 -> TextAlign.End
        else -> TextAlign.Center
    }

    Column(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable {
                GestureHelper.notifyElementClicked()
                onClick()
            }
            .padding(horizontal = 2.dp, vertical = 4.dp)
            .testTag("shortcut_space_item_${item.id}"),
        horizontalAlignment = iconHorizontalAlignment,
        verticalArrangement = Arrangement.Center
    ) {
        if (showIcon) {
            val bmp = iconBitmap
            if (bmp != null && !bmp.isRecycled) {
                val imageBitmap = remember(bmp) { bmp.asImageBitmap() }
                Image(
                    bitmap = imageBitmap,
                    contentDescription = item.label.ifBlank { item.packageName },
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(iconSize)
                        .clip(RoundedCornerShape(8.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(iconSize)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, textColor.copy(alpha = 0.25f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = item.label.ifBlank { item.packageName },
                        tint = textColor.copy(alpha = 0.7f),
                        modifier = Modifier.size(iconSize * 0.55f)
                    )
                }
            }
        }

        if (showLabel && item.label.isNotBlank()) {
            if (showIcon) {
                Spacer(modifier = Modifier.height(4.dp))
            }
            Text(
                text = item.label,
                color = textColor,
                fontSize = fontSize,
                fontFamily = labelFontFamily,
                maxLines = if (showIcon) 1 else 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = labelTextAlign,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
