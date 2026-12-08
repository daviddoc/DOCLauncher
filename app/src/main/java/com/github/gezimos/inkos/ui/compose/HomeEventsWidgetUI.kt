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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.gezimos.inkos.R
import com.github.gezimos.inkos.helper.CalendarEventsHelper
import com.github.gezimos.inkos.helper.ShapeHelper
import com.github.gezimos.inkos.helper.utils.VibrationHelper
import com.github.gezimos.inkos.style.Theme
import com.github.gezimos.inkos.style.rememberScreenScale

@Composable
internal fun HomeEventsWidgetBlock(
    state: HomeUiRenderState,
    callbacks: HomeUiCallbacks,
    onBottomWidgetClick: () -> Unit,
    isEditMode: Boolean = false,
    isFocused: Boolean = false,
    showTextIslands: Boolean = false
) {
    val context = LocalContext.current
    val scaledQuoteSize = state.quoteSize * rememberScreenScale()
    val highlightColor = Theme.colors.text
    val islandBackgroundColor = if (state.textIslandsInverted) Theme.colors.background else Theme.colors.text
    val islandTextColor = if (state.textIslandsInverted) Theme.colors.text else Theme.colors.background
    val focusBackgroundColor = if (showTextIslands) {
        if (state.textIslandsInverted) Theme.colors.text else Theme.colors.background
    } else {
        highlightColor
    }
    val focusTextColor = if (showTextIslands) {
        if (state.textIslandsInverted) Theme.colors.background else Theme.colors.text
    } else {
        Theme.colors.background
    }
    val textColor = when {
        isFocused && showTextIslands -> focusTextColor
        isFocused -> Theme.colors.background
        showTextIslands -> islandTextColor
        else -> Color(state.textColor)
    }
    val surfaceBgColor = when {
        isFocused && showTextIslands -> focusBackgroundColor
        isFocused -> highlightColor
        showTextIslands -> islandBackgroundColor
        else -> Theme.colors.background
    }

    val quoteTypeface = remember(state.quoteFont, state.quoteCustomFontPath) {
        state.quoteFont.getFont(context, state.quoteCustomFontPath)
    }
    val quoteFontFamily = remember(quoteTypeface) {
        quoteTypeface?.let { FontFamily(it) } ?: FontFamily.Default
    }

    val isRightAligned = state.quoteAlignment == 2
    val isCenterAligned = state.quoteAlignment == 1
    val blockAlignment = when (state.quoteAlignment) {
        0 -> Alignment.Start
        2 -> Alignment.End
        else -> Alignment.CenterHorizontally
    }
    val textAlign = when (state.quoteAlignment) {
        2 -> TextAlign.End
        1 -> TextAlign.Center
        else -> TextAlign.Start
    }

    val containerShape = remember(state.textIslandsShape) {
        ShapeHelper.getRoundedCornerShape(
            textIslandsShape = state.textIslandsShape,
            pillRadius = 18.dp,
            roundedRadius = 12.dp
        )
    }
    val buttonShape = remember(state.textIslandsShape) {
        ShapeHelper.getRoundedCornerShape(
            textIslandsShape = state.textIslandsShape,
            pillRadius = 16.dp,
            roundedRadius = 8.dp
        )
    }

    val hideControls = state.eventsHideControls
    val dayGroups = remember(state.eventsList) {
        CalendarEventsHelper.groupEventsByDay(state.eventsList)
    }
    val hasScrollableList = state.hasCalendarPermission &&
        state.eventsCalendarId != -1L &&
        dayGroups.isNotEmpty()

    val protectVerticalScroll = !isEditMode && hasScrollableList
    DisposableEffect(protectVerticalScroll) {
        if (!protectVerticalScroll) {
            GestureHelper.clearVerticalScrollExclusion()
        }
        onDispose {
            GestureHelper.clearVerticalScrollExclusion()
        }
    }

    val calendarActionButton: @Composable () -> Unit = {
        Box(
            modifier = Modifier
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .clip(buttonShape)
                .clickable {
                    try { VibrationHelper.trigger(VibrationHelper.Effect.SOFT) } catch (_: Exception) {}
                    GestureHelper.notifyElementClicked()
                    if (isEditMode) onBottomWidgetClick() else callbacks.onEventsCalendarClick()
                }
                .testTag("events_open_calendar_button"),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .background(surfaceBgColor, buttonShape)
                    .border(1.25.dp, textColor.copy(alpha = 0.85f), buttonShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = stringResource(R.string.events_choose_calendar),
                    tint = textColor,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isFocused || showTextIslands) {
                    Modifier
                        .background(surfaceBgColor, containerShape)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                } else {
                    Modifier.padding(vertical = 2.dp)
                }
            )
            .then(
                if (isEditMode) {
                    Modifier.clickable {
                        GestureHelper.notifyElementClicked()
                        onBottomWidgetClick()
                    }
                } else {
                    Modifier
                }
            )
            .testTag("home_events_widget"),
        horizontalAlignment = blockAlignment
    ) {
        when {
            !state.hasCalendarPermission -> {
                EventsStatusRow(
                    message = stringResource(R.string.events_grant_permission) + " · " +
                        stringResource(R.string.events_grant_permission_subtitle),
                    bold = true,
                    textColor = textColor,
                    fontSizeSp = (scaledQuoteSize * 0.9f).coerceIn(12f, 22f),
                    fontFamily = quoteFontFamily,
                    textAlign = textAlign,
                    isRightAligned = isRightAligned,
                    showCalendarButton = !hideControls,
                    calendarButton = calendarActionButton,
                    onClick = {
                        GestureHelper.notifyElementClicked()
                        if (isEditMode) onBottomWidgetClick() else callbacks.onEventsGrantPermissionClick()
                    },
                    testTag = "events_grant_permission_row"
                )
            }

            state.eventsCalendarId == -1L -> {
                EventsStatusRow(
                    message = stringResource(R.string.events_no_calendar),
                    bold = false,
                    textColor = textColor.copy(alpha = 0.85f),
                    fontSizeSp = (scaledQuoteSize * 0.9f).coerceIn(12f, 22f),
                    fontFamily = quoteFontFamily,
                    textAlign = textAlign,
                    isRightAligned = isRightAligned,
                    showCalendarButton = !hideControls,
                    calendarButton = calendarActionButton,
                    onClick = {
                        GestureHelper.notifyElementClicked()
                        onBottomWidgetClick()
                    },
                    testTag = "events_no_calendar_row"
                )
            }

            dayGroups.isEmpty() -> {
                EventsStatusRow(
                    message = stringResource(R.string.events_no_events),
                    bold = false,
                    textColor = textColor.copy(alpha = 0.8f),
                    fontSizeSp = (scaledQuoteSize * 0.9f).coerceIn(12f, 22f),
                    fontFamily = quoteFontFamily,
                    textAlign = textAlign,
                    isRightAligned = isRightAligned,
                    showCalendarButton = !hideControls,
                    calendarButton = calendarActionButton,
                    onClick = {
                        GestureHelper.notifyElementClicked()
                        if (isEditMode) onBottomWidgetClick() else callbacks.onEventsCalendarClick()
                    },
                    testTag = "events_empty_row"
                )
            }

            else -> {
                val listState = rememberLazyListState()
                val canScrollForward by remember {
                    derivedStateOf { listState.canScrollForward }
                }
                val todayBadgeText = stringResource(R.string.events_today_badge)
                val untitledEventText = stringResource(R.string.events_untitled)
                val headerFontSp = (scaledQuoteSize * 0.72f).coerceIn(10.5f, 18f)
                val eventFontSp = (scaledQuoteSize * 0.9f).coerceIn(12f, 22f)
                val badgeFontSp = (headerFontSp * 0.82f).coerceIn(9f, 14f)

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp, max = 260.dp)
                        .onGloballyPositioned { coords ->
                            if (protectVerticalScroll) {
                                val pos = coords.positionInRoot()
                                GestureHelper.setVerticalScrollExclusion(
                                    left = pos.x,
                                    top = pos.y,
                                    right = pos.x + coords.size.width.toFloat(),
                                    bottom = pos.y + coords.size.height.toFloat()
                                )
                            } else {
                                GestureHelper.clearVerticalScrollExclusion()
                            }
                        }
                        .testTag("events_agenda_list")
                ) {
                    dayGroups.forEachIndexed { groupIndex, group ->
                        item(key = "day_header_${group.dayKey}") {
                            CalendarDayHeaderRow(
                                group = group,
                                isFirstGroup = groupIndex == 0,
                                todayBadgeText = todayBadgeText,
                                textColor = textColor,
                                surfaceBgColor = surfaceBgColor,
                                headerFontSp = headerFontSp,
                                badgeFontSp = badgeFontSp,
                                fontFamily = quoteFontFamily,
                                textAlign = textAlign,
                                isRightAligned = isRightAligned,
                                isCenterAligned = isCenterAligned,
                                showCalendarButton = !hideControls && groupIndex == 0,
                                calendarButton = calendarActionButton
                            )
                        }

                        itemsIndexed(
                            items = group.events,
                            key = { idx, ev ->
                                "event_${group.dayKey}_${ev.eventId}_${ev.beginTime}_$idx"
                            }
                        ) { _, event ->
                            CalendarEventItemRow(
                                event = event,
                                isToday = group.isToday,
                                is24Hour = state.is24Hour,
                                untitledFallback = untitledEventText,
                                textColor = textColor,
                                fontSizeSp = eventFontSp,
                                fontFamily = quoteFontFamily,
                                textAlign = textAlign,
                                isRightAligned = isRightAligned,
                                onClick = {
                                    try { VibrationHelper.trigger(VibrationHelper.Effect.SOFT) } catch (_: Exception) {}
                                    GestureHelper.notifyElementClicked()
                                    if (isEditMode) {
                                        onBottomWidgetClick()
                                    } else {
                                        callbacks.onEventsEventClick(event)
                                    }
                                }
                            )
                        }
                    }
                }

                if (canScrollForward) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = textColor.copy(alpha = 0.55f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EventsStatusRow(
    message: String,
    bold: Boolean,
    textColor: Color,
    fontSizeSp: Float,
    fontFamily: FontFamily,
    textAlign: TextAlign,
    isRightAligned: Boolean,
    showCalendarButton: Boolean,
    calendarButton: @Composable () -> Unit,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (showCalendarButton && isRightAligned) {
            calendarButton()
        }
        Text(
            text = message,
            style = TextStyle(
                color = textColor,
                fontSize = fontSizeSp.sp,
                fontFamily = fontFamily,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
                textAlign = textAlign
            ),
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (showCalendarButton && !isRightAligned) {
            calendarButton()
        }
    }
}

@Composable
private fun CalendarDayHeaderRow(
    group: CalendarEventsHelper.CalendarDayGroup,
    isFirstGroup: Boolean,
    todayBadgeText: String,
    textColor: Color,
    surfaceBgColor: Color,
    headerFontSp: Float,
    badgeFontSp: Float,
    fontFamily: FontFamily,
    textAlign: TextAlign,
    isRightAligned: Boolean,
    isCenterAligned: Boolean,
    showCalendarButton: Boolean,
    calendarButton: @Composable () -> Unit
) {
    val headerArrangement = when {
        isRightAligned -> Arrangement.End
        isCenterAligned -> Arrangement.Center
        else -> Arrangement.Start
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (isFirstGroup) 0.dp else 10.dp, bottom = 3.dp)
            .testTag(if (group.isToday) "events_day_header_today" else "events_day_header_${group.dayKey}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (showCalendarButton && isRightAligned) {
                calendarButton()
            }

            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = headerArrangement
            ) {
                if (group.isToday && !isRightAligned) {
                    TodayBadgePill(
                        label = todayBadgeText,
                        textColor = textColor,
                        surfaceBgColor = surfaceBgColor,
                        fontSizeSp = badgeFontSp,
                        fontFamily = fontFamily
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                }

                Text(
                    text = group.headerLabel,
                    style = TextStyle(
                        color = if (group.isToday) textColor else textColor.copy(alpha = 0.78f),
                        fontSize = headerFontSp.sp,
                        fontFamily = fontFamily,
                        fontWeight = if (group.isToday) FontWeight.ExtraBold else FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        textAlign = textAlign
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (group.isToday && isRightAligned) {
                    Spacer(modifier = Modifier.size(6.dp))
                    TodayBadgePill(
                        label = todayBadgeText,
                        textColor = textColor,
                        surfaceBgColor = surfaceBgColor,
                        fontSizeSp = badgeFontSp,
                        fontFamily = fontFamily
                    )
                }
            }

            if (showCalendarButton && !isRightAligned) {
                calendarButton()
            }
        }

        Spacer(modifier = Modifier.height(if (group.isToday) 4.dp else 3.dp))
        HorizontalDivider(
            thickness = if (group.isToday) 1.5.dp else 0.75.dp,
            color = if (group.isToday) textColor else textColor.copy(alpha = 0.24f)
        )
    }
}

@Composable
private fun TodayBadgePill(
    label: String,
    textColor: Color,
    surfaceBgColor: Color,
    fontSizeSp: Float,
    fontFamily: FontFamily
) {
    Box(
        modifier = Modifier
            .background(textColor, RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = surfaceBgColor,
                fontSize = fontSizeSp.sp,
                fontFamily = fontFamily,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun CalendarEventItemRow(
    event: CalendarEventsHelper.CalendarEvent,
    isToday: Boolean,
    is24Hour: Boolean,
    untitledFallback: String,
    textColor: Color,
    fontSizeSp: Float,
    fontFamily: FontFamily,
    textAlign: TextAlign,
    isRightAligned: Boolean,
    onClick: () -> Unit
) {
    val timeLabel = remember(event.beginTime, event.isAllDay, is24Hour) {
        CalendarEventsHelper.formatEventTime(event, is24Hour)
    }
    val displayTitle = event.title.ifBlank { untitledFallback }
    val locationStr = event.location?.takeIf { it.isNotBlank() }

    val lineText = remember(timeLabel, displayTitle, locationStr, textColor, isToday, isRightAligned) {
        buildAnnotatedString {
            if (!isRightAligned) {
                withStyle(
                    SpanStyle(
                        color = if (isToday) textColor else textColor.copy(alpha = 0.55f),
                        fontWeight = FontWeight.Bold
                    )
                ) {
                    append("– ")
                }
            }
            if (timeLabel.isNotEmpty()) {
                withStyle(
                    SpanStyle(
                        color = if (isToday) textColor.copy(alpha = 0.78f) else textColor.copy(alpha = 0.65f),
                        fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal
                    )
                ) {
                    append(timeLabel)
                    append("  ")
                }
            }
            withStyle(
                SpanStyle(
                    color = if (isToday) textColor else textColor.copy(alpha = 0.92f),
                    fontWeight = if (isToday) FontWeight.Medium else FontWeight.Normal
                )
            ) {
                append(displayTitle)
            }
            if (locationStr != null) {
                withStyle(
                    SpanStyle(
                        color = textColor.copy(alpha = 0.58f),
                        fontWeight = FontWeight.Normal
                    )
                ) {
                    append(" · ")
                    append(locationStr)
                }
            }
            if (isRightAligned) {
                withStyle(
                    SpanStyle(
                        color = if (isToday) textColor else textColor.copy(alpha = 0.55f),
                        fontWeight = FontWeight.Bold
                    )
                ) {
                    append(" –")
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(6.dp))
            .then(
                if (isToday) {
                    Modifier.drawBehind {
                        val barWidthPx = 2.dp.toPx()
                        val x = if (isRightAligned) size.width - barWidthPx / 2f else barWidthPx / 2f
                        drawLine(
                            color = textColor,
                            start = Offset(x, 6.dp.toPx()),
                            end = Offset(x, size.height - 6.dp.toPx()),
                            strokeWidth = barWidthPx
                        )
                    }
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .padding(
                start = if (isRightAligned) 4.dp else 10.dp,
                end = if (isRightAligned) 10.dp else 4.dp,
                top = 8.dp,
                bottom = 8.dp
            )
            .testTag("events_item_${event.eventId}_${event.beginTime}"),
        contentAlignment = when (textAlign) {
            TextAlign.End -> Alignment.CenterEnd
            TextAlign.Center -> Alignment.Center
            else -> Alignment.CenterStart
        }
    ) {
        Text(
            text = lineText,
            style = TextStyle(
                fontSize = fontSizeSp.sp,
                lineHeight = (fontSizeSp * 1.3f).sp,
                fontFamily = fontFamily,
                textAlign = textAlign
            ),
            modifier = Modifier.fillMaxWidth(),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
