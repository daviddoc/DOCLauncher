package com.github.gezimos.inkos.ui.compose

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.gezimos.inkos.R
import com.github.gezimos.inkos.helper.AppPopupShortcut
import com.github.gezimos.inkos.helper.IconUtility
import com.github.gezimos.inkos.helper.utils.VibrationHelper
import com.github.gezimos.inkos.style.SettingsTheme
import com.github.gezimos.inkos.style.Theme
import com.github.gezimos.inkos.style.rememberScreenScale
import com.github.gezimos.inkos.style.scaled
import com.github.gezimos.inkos.ui.compose.SettingsComposable.pillHighlight

@Composable
fun HomeAppMenuSheet(
    appLabel: String,
    shortcuts: List<AppPopupShortcut>,
    hasShortcutPermission: Boolean,
    canReplace: Boolean,
    canOpenInfo: Boolean,
    onShortcutClick: (AppPopupShortcut) -> Unit,
    onReplaceApp: () -> Unit,
    onAppInfo: () -> Unit,
    onDismiss: () -> Unit
) {
    val screenScale = rememberScreenScale()
    val textColor = Theme.colors.text
    val bgColor = Theme.colors.background
    val iconColor = SettingsTheme.color.image
    val density = LocalDensity.current
    val iconBoxSize = 24.dp.scaled(screenScale)
    val iconPx = with(density) { iconBoxSize.roundToPx() }.coerceAtLeast(24)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_app_menu_sheet"),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        Text(
            text = appLabel.uppercase(),
            style = SettingsTheme.typography.header,
            fontWeight = FontWeight.Bold,
            color = textColor,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        if (shortcuts.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                shortcuts.forEach { shortcut ->
                    val interactionSource = remember { MutableInteractionSource() }
                    val isFocused = interactionSource.collectIsFocusedAsState().value
                    val activeTint = if (isFocused) bgColor else iconColor
                    val shortcutBitmap = remember(shortcut.shortcutId, iconPx, activeTint) {
                        shortcut.iconDrawable?.let { drawable ->
                            IconUtility.renderShortcutMenuIcon(drawable, iconPx, activeTint.toArgb())
                                ?.asImageBitmap()
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("home_shortcut_${shortcut.shortcutId}")
                            .padding(vertical = 6.dp)
                            .pillHighlight(isFocused, 6.dp, textColor, outerVertical = 14.dp)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = {
                                    try { VibrationHelper.trigger(VibrationHelper.Effect.CLICK) } catch (_: Exception) {}
                                    onDismiss()
                                    onShortcutClick(shortcut)
                                }
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (shortcutBitmap != null) {
                            Image(
                                bitmap = shortcutBitmap,
                                contentDescription = shortcut.label,
                                modifier = Modifier.size(iconBoxSize)
                            )
                        } else {
                            Image(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = shortcut.label,
                                colorFilter = ColorFilter.tint(activeTint),
                                modifier = Modifier.size(iconBoxSize)
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp.scaled(screenScale)))
                        Text(
                            text = shortcut.label,
                            style = SettingsTheme.typography.title,
                            color = if (isFocused) bgColor else textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        } else if (!hasShortcutPermission) {
            Text(
                text = stringResource(R.string.shortcuts_require_default_launcher),
                style = SettingsTheme.typography.title,
                fontSize = (SettingsTheme.typography.title.fontSize.value * 0.72f).sp,
                color = textColor.copy(alpha = 0.65f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            )
        }

        if (shortcuts.isNotEmpty() && (canReplace || canOpenInfo)) {
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                thickness = 1.dp,
                color = textColor.copy(alpha = 0.18f)
            )
        }

        if (canReplace) {
            SettingsComposable.SettingsHomeItem(
                title = stringResource(R.string.replace_app),
                imageVector = Icons.Rounded.SwapHoriz,
                onClick = {
                    onDismiss()
                    onReplaceApp()
                },
                horizontalPadding = 0.dp,
                verticalPadding = 8.dp,
                focusVerticalPadding = 16.dp
            )
        }

        if (canOpenInfo) {
            SettingsComposable.SettingsHomeItem(
                title = stringResource(R.string.app_info),
                imageVector = Icons.Rounded.Info,
                onClick = {
                    onDismiss()
                    onAppInfo()
                },
                horizontalPadding = 0.dp,
                verticalPadding = 8.dp,
                focusVerticalPadding = 16.dp
            )
        }
    }
}
