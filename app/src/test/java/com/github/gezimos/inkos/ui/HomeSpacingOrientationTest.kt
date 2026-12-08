package com.github.gezimos.inkos.ui

import com.github.gezimos.inkos.data.Constants
import com.github.gezimos.inkos.ui.compose.HomeUiRenderState
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeSpacingOrientationTest {

    private fun buildSampleState(
        topWidgetMargin: Int = 24,
        bottomWidgetMargin: Int = 30,
        homeClockDateGap: Int = 8,
        homeClockAppsGap: Int = 52,
        homeAppsWidgetGap: Int = 18,
        homeAppsYOffset: Int = 12,
        appPadding: Int = 14,
        homeSideMargin: Int = 32,
        topWidgetMarginLand: Int = 10,
        bottomWidgetMarginLand: Int = 14,
        homeClockDateGapLand: Int = 4,
        homeClockAppsGapLand: Int = 20,
        homeAppsWidgetGapLand: Int = 44,
        homeAppsYOffsetLand: Int = 6,
        appPaddingLand: Int = 9,
        homeSideMarginLand: Int = 48
    ): HomeUiRenderState = HomeUiRenderState(
        homeApps = emptyList(),
        clockText = "12:00",
        dateText = "Mon",
        amPmText = "",
        is24Hour = true,
        isCharging = false,
        showClock = true,
        showDate = true,
        showBattery = false,
        batteryText = "",
        showNotificationCount = false,
        notificationCount = 0,
        showQuote = false,
        quoteText = "",
        backgroundColor = 0,
        backgroundOpacity = 255,
        textColor = 0,
        appsPerPage = 4,
        totalPages = 1,
        currentPage = 0,
        notifications = emptyMap(),
        mediaInfo = null,
        mediaWidgetColor = 0,
        showMediaWidget = false,
        showMediaIndicator = false,
        showMediaName = false,
        clockFont = Constants.FontFamily.System,
        quoteFont = Constants.FontFamily.System,
        clockSize = 40,
        clockMode = 0,
        clockStyle = 0,
        quoteSize = 16,
        dateFont = Constants.FontFamily.System,
        dateSize = 18,
        homeAlignment = 0,
        homeAppsYOffset = homeAppsYOffset,
        bottomWidgetMargin = bottomWidgetMargin,
        topWidgetMargin = topWidgetMargin,
        homeClockDateGap = homeClockDateGap,
        homeClockAppsGap = homeClockAppsGap,
        homeAppsWidgetGap = homeAppsWidgetGap,
        homeSideMargin = homeSideMargin,
        pageIndicatorVisible = false,
        pageIndicatorColor = 0,
        appPadding = appPadding,
        topWidgetMarginLand = topWidgetMarginLand,
        bottomWidgetMarginLand = bottomWidgetMarginLand,
        homeClockDateGapLand = homeClockDateGapLand,
        homeClockAppsGapLand = homeClockAppsGapLand,
        homeAppsWidgetGapLand = homeAppsWidgetGapLand,
        homeAppsYOffsetLand = homeAppsYOffsetLand,
        appPaddingLand = appPaddingLand,
        homeSideMarginLand = homeSideMarginLand,
        appTextSize = 18f,
        hideHomeApps = false,
        appDrawerGap = 8,
        showAmPm = false,
        showSecondClock = false,
        secondClockText = "",
        secondAmPmText = "",
        secondClockOffsetHours = 0,
        allCapsApps = false,
        smallCapsApps = false,
        showNotificationBadge = false,
        showNotificationText = false,
        showNotificationSenderName = false,
        showNotificationGroupName = false,
        showNotificationMessage = false,
        homeAppCharLimit = 20,
        notificationTextSize = 14,
        notificationFont = Constants.FontFamily.System,
        textIslands = false,
        textIslandsInverted = false,
        textIslandsShape = 0,
        showIcons = false,
        clockCustomFontPath = null,
        dateCustomFontPath = null,
        quoteCustomFontPath = null,
        notificationCustomFontPath = null,
        extendHomeAppsArea = false
    )

    @Test
    fun portraitOrientationUsesVerticalSpacingValues() {
        val state = buildSampleState()
        val resolved = state.resolveSpacingForOrientation(isLandscape = false)

        assertEquals(24, resolved.topWidgetMargin)
        assertEquals(30, resolved.bottomWidgetMargin)
        assertEquals(8, resolved.homeClockDateGap)
        assertEquals(52, resolved.homeClockAppsGap)
        assertEquals(18, resolved.homeAppsWidgetGap)
        assertEquals(12, resolved.homeAppsYOffset)
        assertEquals(14, resolved.appPadding)
        assertEquals(32, resolved.homeSideMargin)
    }

    @Test
    fun landscapeOrientationUsesIndependentHorizontalSpacingValues() {
        val state = buildSampleState()
        val resolved = state.resolveSpacingForOrientation(isLandscape = true)

        assertEquals(10, resolved.topWidgetMargin)
        assertEquals(14, resolved.bottomWidgetMargin)
        assertEquals(4, resolved.homeClockDateGap)
        assertEquals(20, resolved.homeClockAppsGap)
        assertEquals(44, resolved.homeAppsWidgetGap)
        assertEquals(6, resolved.homeAppsYOffset)
        assertEquals(9, resolved.appPadding)
        assertEquals(48, resolved.homeSideMargin)

        // Original portrait state remains untouched
        assertEquals(24, state.topWidgetMargin)
        assertEquals(32, state.homeSideMargin)
    }
}
