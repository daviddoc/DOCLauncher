package com.github.gezimos.inkos.ui.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LibraryAddCheck
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.gezimos.inkos.AppsDrawerUiState
import com.github.gezimos.inkos.R
import com.github.gezimos.inkos.data.AppListItem
import com.github.gezimos.inkos.helper.CalculatorResult
import com.github.gezimos.inkos.helper.ContactAction
import com.github.gezimos.inkos.helper.ContactActionType
import com.github.gezimos.inkos.helper.ContactItem
import com.github.gezimos.inkos.helper.IconShape
import com.github.gezimos.inkos.helper.IconShapeUtility
import com.github.gezimos.inkos.helper.ShapeHelper
import com.github.gezimos.inkos.helper.WebSearchEngine
import com.github.gezimos.inkos.style.Theme
import com.github.gezimos.inkos.style.rememberScreenScale
import com.github.gezimos.inkos.style.scaled

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalculatorSearchCard(
    result: CalculatorResult,
    uiState: AppsDrawerUiState,
    appFontFamily: FontFamily,
    onCopyResult: () -> Unit,
    onCopyOperation: () -> Unit
) {
    val screenScale = rememberScreenScale()
    val textColor = Theme.colors.text
    val bgColor = Theme.colors.background
    val cardShape = remember(uiState.textIslandsShape) {
        ShapeHelper.getRoundedCornerShape(uiState.textIslandsShape, pillRadius = 16.dp, roundedRadius = 10.dp)
    }
    val chipShape = remember(uiState.textIslandsShape) {
        ShapeHelper.getRoundedCornerShape(uiState.textIslandsShape, pillRadius = 12.dp, roundedRadius = 6.dp)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .border(1.5.dp, textColor, cardShape)
            .clickable { onCopyResult() }
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("calculator_result_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                painter = painterResource(id = R.drawable.ic_calculator),
                contentDescription = stringResource(R.string.search_calculator),
                tint = textColor.copy(alpha = 0.75f),
                modifier = Modifier.size(18.dp.scaled(screenScale))
            )
            Text(
                text = result.expression,
                color = textColor.copy(alpha = 0.7f),
                fontSize = (uiState.appDrawerSize * 0.72f).coerceIn(12f, 20f).sp.scaled(screenScale),
                fontFamily = appFontFamily,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = "= ${result.formattedResult}",
            color = textColor,
            fontSize = (uiState.appDrawerSize * 1.15f).coerceIn(18f, 36f).sp.scaled(screenScale),
            fontWeight = FontWeight.Bold,
            fontFamily = appFontFamily,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("calculator_result_value")
        )

        Spacer(modifier = Modifier.height(10.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(chipShape)
                    .background(textColor)
                    .clickable { onCopyResult() }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("calc_copy_result_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    tint = bgColor,
                    modifier = Modifier.size(16.dp.scaled(screenScale))
                )
                Text(
                    text = stringResource(R.string.calc_copy_result),
                    color = bgColor,
                    fontSize = (12 * screenScale).sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = appFontFamily,
                    maxLines = 1
                )
            }

            Row(
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(chipShape)
                    .border(1.dp, textColor, chipShape)
                    .clickable { onCopyOperation() }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("calc_copy_operation_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LibraryAddCheck,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(16.dp.scaled(screenScale))
                )
                Text(
                    text = stringResource(R.string.calc_copy_operation),
                    color = textColor,
                    fontSize = (12 * screenScale).sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = appFontFamily,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun ContactSearchRow(
    app: AppListItem,
    contact: ContactItem?,
    uiState: AppsDrawerUiState,
    appFontFamily: FontFamily,
    iconHeight: Dp,
    onContactClick: () -> Unit,
    onActionClick: (ContactItem, ContactAction) -> Unit
) {
    val screenScale = rememberScreenScale()
    val textColor = Theme.colors.text
    val bgColor = Theme.colors.background
    val chipShape = remember(uiState.textIslandsShape) {
        ShapeHelper.getRoundedCornerShape(uiState.textIslandsShape, pillRadius = 18.dp, roundedRadius = 8.dp)
    }

    val displayText = remember(app.customLabel, app.label) {
        if (app.customLabel.isNotEmpty()) app.customLabel else app.label
    }
    val finalText = remember(displayText, uiState.allCapsApps, uiState.smallCapsApps) {
        when {
            uiState.allCapsApps -> displayText.uppercase()
            uiState.smallCapsApps -> displayText.lowercase()
            else -> displayText
        }
    }
    val isRightAligned = uiState.appDrawerAlignment == 2
    val rowArrangement = when (uiState.appDrawerAlignment) {
        1 -> Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
        2 -> Arrangement.spacedBy(4.dp, Alignment.End)
        else -> Arrangement.spacedBy(4.dp, Alignment.Start)
    }
    val scaledIconTextSize = uiState.appDrawerSize.toFloat() * screenScale

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("contact_result_${contact?.id ?: app.activityPackage}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = onContactClick
                )
                .padding(top = uiState.appDrawerGap.dp.coerceAtLeast(4.dp)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = rowArrangement
        ) {
            if (uiState.drawerShowIcons && !isRightAligned && uiState.appDrawerAlignment != 1) {
                val resolvedIconShape = remember(uiState.iconShape) {
                    IconShape.fromPreference(uiState.iconShape)
                }
                AppIconBox(
                    iconSourceMode = uiState.iconSourceMode,
                    iconShape = resolvedIconShape,
                    size = iconHeight * 1.25f,
                    showBackground = false,
                    backgroundColor = textColor,
                    showBorder = true,
                    borderColor = textColor,
                    paddingEnd = 10.dp
                ) {
                    DrawerAppIconContent(
                        packageName = app.activityPackage,
                        label = displayText,
                        iconSourceMode = uiState.iconSourceMode,
                        selectedIconPackPackage = uiState.selectedIconPackPackage,
                        appNameHeight = iconHeight * 1.25f,
                        appTextSize = scaledIconTextSize,
                        labelColor = textColor,
                        labelFontFamily = appFontFamily,
                        iconShape = if (IconShapeUtility.shouldClipBitmap(uiState.iconSourceMode)) {
                            IconShapeUtility.getComposeShape(resolvedIconShape, pillRadius = (iconHeight * 1.25f) / 2)
                        } else null,
                        iconShapeId = uiState.iconShape,
                        activityClass = app.activityClass,
                        user = app.user,
                        shortcutId = app.shortcutId,
                        iconTintColor = textColor,
                        iconInvertColor = null,
                        iconTintContrast = uiState.iconTintContrast,
                        iconBgColor = bgColor,
                        iconPackFallbackMode = uiState.iconPackFallbackMode
                    )
                }
            }

            Text(
                text = finalText,
                color = textColor,
                fontSize = uiState.appDrawerSize.sp.scaled(screenScale),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontFamily = appFontFamily,
                modifier = Modifier.weight(1f, fill = false)
            )

            if (uiState.drawerShowIcons && isRightAligned) {
                val resolvedIconShape = remember(uiState.iconShape) {
                    IconShape.fromPreference(uiState.iconShape)
                }
                AppIconBox(
                    iconSourceMode = uiState.iconSourceMode,
                    iconShape = resolvedIconShape,
                    size = iconHeight * 1.25f,
                    showBackground = false,
                    backgroundColor = textColor,
                    showBorder = true,
                    borderColor = textColor,
                    paddingStart = 10.dp
                ) {
                    DrawerAppIconContent(
                        packageName = app.activityPackage,
                        label = displayText,
                        iconSourceMode = uiState.iconSourceMode,
                        selectedIconPackPackage = uiState.selectedIconPackPackage,
                        appNameHeight = iconHeight * 1.25f,
                        appTextSize = scaledIconTextSize,
                        labelColor = textColor,
                        labelFontFamily = appFontFamily,
                        iconShape = if (IconShapeUtility.shouldClipBitmap(uiState.iconSourceMode)) {
                            IconShapeUtility.getComposeShape(resolvedIconShape, pillRadius = (iconHeight * 1.25f) / 2)
                        } else null,
                        iconShapeId = uiState.iconShape,
                        activityClass = app.activityClass,
                        user = app.user,
                        shortcutId = app.shortcutId,
                        iconTintColor = textColor,
                        iconInvertColor = null,
                        iconTintContrast = uiState.iconTintContrast,
                        iconBgColor = bgColor,
                        iconPackFallbackMode = uiState.iconPackFallbackMode
                    )
                }
            }
        }

        val actions = contact?.actions.orEmpty()
        if (contact != null && actions.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (!contact.phoneNumber.isNullOrBlank()) {
                    Text(
                        text = contact.phoneNumber,
                        color = textColor.copy(alpha = 0.55f),
                        fontSize = (uiState.appDrawerSize * 0.58f).coerceIn(11f, 15f).sp.scaled(screenScale),
                        fontFamily = appFontFamily,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    actions.forEach { action ->
                        ContactActionIconButton(
                            contact = contact,
                            action = action,
                            chipShape = chipShape,
                            textColor = textColor,
                            screenScale = screenScale,
                            onClick = { onActionClick(contact, action) }
                        )
                    }
                }
            }
        }

        HorizontalDivider(
            thickness = 1.dp,
            color = textColor.copy(alpha = 0.14f)
        )
    }
}

@Composable
private fun ContactActionIconButton(
    contact: ContactItem,
    action: ContactAction,
    chipShape: androidx.compose.ui.graphics.Shape,
    textColor: Color,
    screenScale: Float,
    onClick: () -> Unit
) {
    val contentDesc = when (action.type) {
        ContactActionType.WHATSAPP -> stringResource(R.string.contact_action_whatsapp)
        ContactActionType.TELEGRAM -> stringResource(R.string.contact_action_telegram)
        ContactActionType.SMS -> stringResource(R.string.contact_action_sms)
        ContactActionType.CALL -> stringResource(R.string.contact_action_call)
        ContactActionType.EDIT -> stringResource(R.string.contact_action_edit)
    }

    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(chipShape)
            .clickable(onClick = onClick)
            .testTag("contact_action_${action.type.name.lowercase()}_${contact.id}"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(34.dp.scaled(screenScale))
                .clip(chipShape)
                .border(1.dp, textColor.copy(alpha = 0.45f), chipShape),
            contentAlignment = Alignment.Center
        ) {
            val iconSize = 18.dp.scaled(screenScale)
            when (action.type) {
                ContactActionType.WHATSAPP -> Icon(
                    painter = painterResource(id = R.drawable.ic_action_whatsapp),
                    contentDescription = contentDesc,
                    tint = textColor,
                    modifier = Modifier.size(iconSize)
                )
                ContactActionType.TELEGRAM -> Icon(
                    painter = painterResource(id = R.drawable.ic_action_telegram),
                    contentDescription = contentDesc,
                    tint = textColor,
                    modifier = Modifier.size(iconSize)
                )
                ContactActionType.SMS -> Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Message,
                    contentDescription = contentDesc,
                    tint = textColor,
                    modifier = Modifier.size(iconSize)
                )
                ContactActionType.CALL -> Icon(
                    imageVector = Icons.Rounded.Call,
                    contentDescription = contentDesc,
                    tint = textColor,
                    modifier = Modifier.size(iconSize)
                )
                ContactActionType.EDIT -> Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = contentDesc,
                    tint = textColor,
                    modifier = Modifier.size(iconSize)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WebSearchSection(
    query: String,
    engines: List<WebSearchEngine>,
    uiState: AppsDrawerUiState,
    appFontFamily: FontFamily,
    onEngineClick: (WebSearchEngine) -> Unit,
    onConfigureEngines: () -> Unit
) {
    val activeEngines = remember(engines) { engines.filter { it.enabled } }
    if (activeEngines.isEmpty()) return

    val screenScale = rememberScreenScale()
    val textColor = Theme.colors.text
    val cardShape = remember(uiState.textIslandsShape) {
        ShapeHelper.getRoundedCornerShape(uiState.textIslandsShape, pillRadius = 16.dp, roundedRadius = 10.dp)
    }
    val chipShape = remember(uiState.textIslandsShape) {
        ShapeHelper.getRoundedCornerShape(uiState.textIslandsShape, pillRadius = 12.dp, roundedRadius = 6.dp)
    }

    val primary = activeEngines.first()
    val secondary = activeEngines.drop(1)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .testTag("web_search_section")
    ) {
        HorizontalDivider(
            thickness = 1.dp,
            color = textColor.copy(alpha = 0.18f)
        )
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clip(cardShape)
                .border(1.5.dp, textColor, cardShape)
                .clickable { onEngineClick(primary) }
                .padding(start = 12.dp, end = 4.dp)
                .testTag("web_search_primary_${primary.id}"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Public,
                contentDescription = primary.name,
                tint = textColor,
                modifier = Modifier.size(20.dp.scaled(screenScale))
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "${primary.name} · \"$query\"",
                color = textColor,
                fontSize = (uiState.appDrawerSize * 0.82f).coerceIn(14f, 22f).sp.scaled(screenScale),
                fontWeight = FontWeight.Medium,
                fontFamily = appFontFamily,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(chipShape)
                    .clickable { onConfigureEngines() }
                    .testTag("web_search_configure_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = stringResource(R.string.search_web_engines),
                    tint = textColor.copy(alpha = 0.75f),
                    modifier = Modifier.size(18.dp.scaled(screenScale))
                )
            }
        }

        if (secondary.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                secondary.forEach { engine ->
                    Row(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(chipShape)
                            .border(1.dp, textColor.copy(alpha = 0.65f), chipShape)
                            .clickable { onEngineClick(engine) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("web_search_engine_${engine.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = textColor.copy(alpha = 0.8f),
                            modifier = Modifier.size(15.dp.scaled(screenScale))
                        )
                        Text(
                            text = engine.name,
                            color = textColor,
                            fontSize = (13 * screenScale).sp,
                            fontWeight = FontWeight.Medium,
                            fontFamily = appFontFamily,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ContactsPermissionPromptRow(
    uiState: AppsDrawerUiState,
    appFontFamily: FontFamily,
    onRequestPermission: () -> Unit
) {
    val screenScale = rememberScreenScale()
    val textColor = Theme.colors.text
    val chipShape = remember(uiState.textIslandsShape) {
        ShapeHelper.getRoundedCornerShape(uiState.textIslandsShape, pillRadius = 12.dp, roundedRadius = 6.dp)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(chipShape)
            .border(1.dp, textColor.copy(alpha = 0.35f), chipShape)
            .clickable(onClick = onRequestPermission)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("grant_contacts_permission_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Contacts,
            contentDescription = null,
            tint = textColor.copy(alpha = 0.7f),
            modifier = Modifier.size(18.dp.scaled(screenScale))
        )
        Text(
            text = stringResource(R.string.contact_permission_prompt),
            color = textColor.copy(alpha = 0.75f),
            fontSize = (13 * screenScale).sp,
            fontFamily = appFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
