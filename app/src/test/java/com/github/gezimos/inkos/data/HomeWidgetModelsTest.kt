package com.github.gezimos.inkos.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeWidgetModelsTest {

    @Test
    fun `serializer round-trips system, android, and shortcut space widgets`() {
        val shortcutSpace = HomeWidgetEntry(
            id = "space-1",
            kind = HomeWidgetKind.SHORTCUT_SPACE,
            shortcutSpace = ShortcutSpaceConfig(
                title = "Work",
                columns = 4,
                showIcons = true,
                showLabels = false,
                iconAlignment = 0,
                labelAlignment = 2,
                items = listOf(
                    ShortcutSpaceItem(
                        id = "item-1",
                        kind = ShortcutSpaceItemKind.APP,
                        label = "Notes",
                        packageName = "com.example.notes",
                        activityClass = "com.example.notes.MainActivity"
                    )
                )
            )
        )
        val widgets = listOf(
            HomeWidgetSerializer.newSystemWidget(HomeWidgetKind.QUOTE),
            HomeWidgetSerializer.newAndroidWidget(widgetId = 42, label = "Weather", height = 220),
            shortcutSpace
        )

        val json = HomeWidgetSerializer.toJson(widgets)
        val restored = HomeWidgetSerializer.fromJson(json)

        assertNotNull(restored)
        assertEquals(3, restored!!.size)
        assertEquals(HomeWidgetKind.QUOTE, restored[0].kind)
        assertEquals(42, restored[1].androidWidgetId)
        assertEquals(220, restored[1].androidWidgetHeight)
        assertEquals("Work", restored[2].shortcutSpace?.title)
        assertEquals(0, restored[2].shortcutSpace?.resolvedIconAlignment())
        assertEquals(2, restored[2].shortcutSpace?.resolvedLabelAlignment())
        assertEquals(1, restored[2].shortcutSpace?.items?.size)
        assertEquals("Notes", restored[2].shortcutSpace?.items?.first()?.label)
    }

    @Test
    fun `serializer recovers null shortcutSpace on legacy JSON entries`() {
        val legacyJson = """[{"id":"legacy-space","kind":"SHORTCUT_SPACE"}]"""
        val restored = HomeWidgetSerializer.fromJson(legacyJson)

        assertNotNull(restored)
        assertEquals(1, restored!!.size)
        assertNotNull(restored[0].shortcutSpace)
        assertEquals(1, restored[0].shortcutSpace!!.resolvedIconAlignment())
        assertEquals(1, restored[0].shortcutSpace!!.resolvedLabelAlignment())
    }

    @Test
    fun `serializer returns null for blank or malformed JSON`() {
        assertNull(HomeWidgetSerializer.fromJson(null))
        assertNull(HomeWidgetSerializer.fromJson(""))
        assertNull(HomeWidgetSerializer.fromJson("{not-a-list"))
    }

    @Test
    fun `shortcut space alignment resolves null to center and clamps out-of-range values`() {
        val defaults = ShortcutSpaceConfig(iconAlignment = null, labelAlignment = null)
        assertEquals(1, defaults.resolvedIconAlignment())
        assertEquals(1, defaults.resolvedLabelAlignment())

        val outOfBounds = ShortcutSpaceConfig(iconAlignment = -5, labelAlignment = 99)
        assertEquals(0, outOfBounds.resolvedIconAlignment())
        assertEquals(2, outOfBounds.resolvedLabelAlignment())
    }

    @Test
    fun `home widget kind bidirectional bottom widget mapping is symmetric`() {
        for (kind in HomeWidgetKind.entries) {
            val value = kind.toBottomWidgetTypeValue()
            assertEquals(kind, HomeWidgetKind.fromBottomWidgetTypeValue(value))
        }
        assertNull(HomeWidgetKind.fromBottomWidgetTypeValue("nonexistent_kind"))
    }

    @Test
    fun `widget navigator wraps in infinite mode and clamps in normal mode`() {
        // Infinite mode
        assertEquals(1, HomeWidgetNavigator.nextIndex(0, size = 3, infinite = true))
        assertEquals(0, HomeWidgetNavigator.nextIndex(2, size = 3, infinite = true))
        assertEquals(2, HomeWidgetNavigator.previousIndex(0, size = 3, infinite = true))
        assertEquals(1, HomeWidgetNavigator.previousIndex(2, size = 3, infinite = true))

        // Normal (non-infinite) mode
        assertEquals(1, HomeWidgetNavigator.nextIndex(0, size = 3, infinite = false))
        assertEquals(2, HomeWidgetNavigator.nextIndex(2, size = 3, infinite = false))
        assertEquals(0, HomeWidgetNavigator.previousIndex(0, size = 3, infinite = false))
        assertEquals(1, HomeWidgetNavigator.previousIndex(2, size = 3, infinite = false))

        // Edge cases: single or empty list & out-of-range index
        assertEquals(0, HomeWidgetNavigator.nextIndex(0, size = 1, infinite = true))
        assertEquals(0, HomeWidgetNavigator.previousIndex(0, size = 0, infinite = false))
        assertTrue(HomeWidgetNavigator.nextIndex(99, size = 3, infinite = false) == 2)
    }

    @Test
    fun `widget swipe classifier distinguishes short widget switches from long screen gestures`() {
        val shortPx = 72f
        val longPx = 180f
        val minGapPx = 48f

        // Below short threshold cancels cleanly
        assertEquals(
            WidgetSwipeOutcome.NONE,
            WidgetSwipeClassifier.classify(-50f, widgetCount = 3, activeIndex = 1, infiniteScroll = true, shortPx, longPx, minGapPx)
        )
        assertEquals(
            WidgetSwipeOutcome.NONE,
            WidgetSwipeClassifier.classify(71.9f, widgetCount = 3, activeIndex = 1, infiniteScroll = true, shortPx, longPx, minGapPx)
        )

        // Short swipe switches widget
        assertEquals(
            WidgetSwipeOutcome.NEXT_WIDGET,
            WidgetSwipeClassifier.classify(-100f, widgetCount = 3, activeIndex = 1, infiniteScroll = true, shortPx, longPx, minGapPx)
        )
        assertEquals(
            WidgetSwipeOutcome.PREV_WIDGET,
            WidgetSwipeClassifier.classify(120f, widgetCount = 3, activeIndex = 1, infiniteScroll = true, shortPx, longPx, minGapPx)
        )

        // Long swipe triggers global screen gesture directly
        assertEquals(
            WidgetSwipeOutcome.SCREEN_SWIPE_LEFT,
            WidgetSwipeClassifier.classify(-180f, widgetCount = 3, activeIndex = 1, infiniteScroll = true, shortPx, longPx, minGapPx)
        )
        assertEquals(
            WidgetSwipeOutcome.SCREEN_SWIPE_RIGHT,
            WidgetSwipeClassifier.classify(240f, widgetCount = 3, activeIndex = 1, infiniteScroll = true, shortPx, longPx, minGapPx)
        )
    }

    @Test
    fun `widget swipe classifier passes single widget and non-infinite edge swipes to screen`() {
        val shortPx = 72f
        val longPx = 180f
        val minGapPx = 48f

        // Single widget: always passes horizontal swipes to screen gestures
        assertEquals(
            WidgetSwipeOutcome.SCREEN_SWIPE_LEFT,
            WidgetSwipeClassifier.classify(-80f, widgetCount = 1, activeIndex = 0, infiniteScroll = true, shortPx, longPx, minGapPx)
        )
        assertEquals(
            WidgetSwipeOutcome.SCREEN_SWIPE_RIGHT,
            WidgetSwipeClassifier.classify(80f, widgetCount = 1, activeIndex = 0, infiniteScroll = false, shortPx, longPx, minGapPx)
        )

        // Non-infinite mode at edges: short swipe past edge passes to screen gesture
        assertEquals(
            WidgetSwipeOutcome.SCREEN_SWIPE_RIGHT,
            WidgetSwipeClassifier.classify(90f, widgetCount = 3, activeIndex = 0, infiniteScroll = false, shortPx, longPx, minGapPx)
        )
        assertEquals(
            WidgetSwipeOutcome.SCREEN_SWIPE_LEFT,
            WidgetSwipeClassifier.classify(-90f, widgetCount = 3, activeIndex = 2, infiniteScroll = false, shortPx, longPx, minGapPx)
        )

        // Non-infinite mode inward from edge: still switches widget
        assertEquals(
            WidgetSwipeOutcome.NEXT_WIDGET,
            WidgetSwipeClassifier.classify(-90f, widgetCount = 3, activeIndex = 0, infiniteScroll = false, shortPx, longPx, minGapPx)
        )
        assertEquals(
            WidgetSwipeOutcome.PREV_WIDGET,
            WidgetSwipeClassifier.classify(90f, widgetCount = 3, activeIndex = 2, infiniteScroll = false, shortPx, longPx, minGapPx)
        )

        // Infinite mode at edges: short swipe wraps to next/prev widget
        assertEquals(
            WidgetSwipeOutcome.PREV_WIDGET,
            WidgetSwipeClassifier.classify(90f, widgetCount = 3, activeIndex = 0, infiniteScroll = true, shortPx, longPx, minGapPx)
        )
        assertEquals(
            WidgetSwipeOutcome.NEXT_WIDGET,
            WidgetSwipeClassifier.classify(-90f, widgetCount = 3, activeIndex = 2, infiniteScroll = true, shortPx, longPx, minGapPx)
        )
    }

    @Test
    fun `widget swipe classifier enforces minimum gap and tracks two-stage drag feedback`() {
        // Long threshold smaller than short + gap is automatically raised to short + gap
        assertEquals(168f, WidgetSwipeClassifier.effectiveLongThreshold(120f, 130f, 48f), 0.001f)
        assertEquals(
            WidgetSwipeOutcome.NEXT_WIDGET,
            WidgetSwipeClassifier.classify(-150f, widgetCount = 2, activeIndex = 0, infiniteScroll = true, 120f, 130f, 48f)
        )
        assertEquals(
            WidgetSwipeOutcome.SCREEN_SWIPE_LEFT,
            WidgetSwipeClassifier.classify(-170f, widgetCount = 2, activeIndex = 0, infiniteScroll = true, 120f, 130f, 48f)
        )

        // Drag stages for subtle two-stage haptics
        assertEquals(WidgetSwipeStage.NONE, WidgetSwipeClassifier.dragStage(-40f, 3, 72f, 180f, 48f))
        assertEquals(WidgetSwipeStage.SHORT, WidgetSwipeClassifier.dragStage(-100f, 3, 72f, 180f, 48f))
        assertEquals(WidgetSwipeStage.LONG, WidgetSwipeClassifier.dragStage(-190f, 3, 72f, 180f, 48f))
        // Single widget jumps straight to LONG (screen gesture) once past short threshold
        assertEquals(WidgetSwipeStage.LONG, WidgetSwipeClassifier.dragStage(80f, 1, 72f, 180f, 48f))
    }

    @Test
    fun `widget indicator position parses known values and defaults unknown values to NONE`() {
        assertEquals(WidgetIndicatorPosition.NONE, WidgetIndicatorPosition.fromValue("none"))
        assertEquals(WidgetIndicatorPosition.BOTTOM, WidgetIndicatorPosition.fromValue("bottom"))
        assertEquals(WidgetIndicatorPosition.LEFT, WidgetIndicatorPosition.fromValue("left"))
        assertEquals(WidgetIndicatorPosition.RIGHT, WidgetIndicatorPosition.fromValue("right"))
        assertEquals(WidgetIndicatorPosition.NONE, WidgetIndicatorPosition.fromValue(null))
        assertEquals(WidgetIndicatorPosition.NONE, WidgetIndicatorPosition.fromValue("invalid"))
    }

    @Test
    fun `weather widget kind serializes and maps cleanly`() {
        val weatherEntry = HomeWidgetSerializer.newSystemWidget(HomeWidgetKind.WEATHER)
        val json = HomeWidgetSerializer.toJson(listOf(weatherEntry))
        val restored = HomeWidgetSerializer.fromJson(json)

        assertNotNull(restored)
        assertEquals(1, restored!!.size)
        assertEquals(HomeWidgetKind.WEATHER, restored[0].kind)
        assertEquals("weather", HomeWidgetKind.WEATHER.toBottomWidgetTypeValue())
        assertEquals(HomeWidgetKind.WEATHER, HomeWidgetKind.fromBottomWidgetTypeValue("weather"))
    }

    @Test
    fun `folder widget kind serializes, recovers null config, and resolves title`() {
        val folderEntry = HomeWidgetEntry(
            id = "folder-1",
            kind = HomeWidgetKind.FOLDER,
            folderWidget = FolderWidgetConfig(
                title = "Libros",
                treeUri = "content://com.android.externalstorage.documents/tree/primary%3ABooks",
                folderDisplayName = "Books",
                sortOrder = FolderSortOrder.MODIFIED_DESC,
                showHiddenFiles = true,
                showFileDetails = false,
                showFoldersFirst = true,
                fontSizeSp = 15,
                maxHeightDp = 320
            )
        )
        val json = HomeWidgetSerializer.toJson(listOf(folderEntry))
        val restored = HomeWidgetSerializer.fromJson(json)

        assertNotNull(restored)
        assertEquals(1, restored!!.size)
        assertEquals(HomeWidgetKind.FOLDER, restored[0].kind)
        val cfg = restored[0].folderWidget
        assertNotNull(cfg)
        assertEquals("Libros", cfg!!.resolvedTitle("Folder"))
        assertEquals("Books", cfg.folderDisplayName)
        assertEquals(FolderSortOrder.MODIFIED_DESC, cfg.resolvedSortOrder())
        assertEquals(320, cfg.maxHeightDp)

        // Legacy or partial JSON with null folderWidget recovers a safe default
        val partialJson = """[{"id":"folder-legacy","kind":"FOLDER"}]"""
        val recovered = HomeWidgetSerializer.fromJson(partialJson)
        assertNotNull(recovered)
        assertNotNull(recovered!!.first().folderWidget)
        assertEquals("Folder", recovered.first().folderWidget!!.resolvedTitle("Folder"))
    }

    @Test
    fun `computeDragSwap swaps when crossing neighbor threshold and clamps at edges`() {
        val heights = listOf(100f, 100f, 100f)
        val spacing = 12f
        val step = 112f

        // Small drag below 55% threshold does not swap
        assertNull(com.github.gezimos.inkos.ui.compose.computeDragSwap(0, 50f, heights, spacing))

        // Dragging index 0 down past 55% of step swaps to index 1 and adjusts offset
        val downSwap = com.github.gezimos.inkos.ui.compose.computeDragSwap(0, 70f, heights, spacing)
        assertNotNull(downSwap)
        assertEquals(1, downSwap!!.targetIndex)
        assertEquals(70f - step, downSwap.adjustedOffsetPx, 0.001f)

        // Dragging index 2 up past 55% of step swaps to index 1 and adjusts offset
        val upSwap = com.github.gezimos.inkos.ui.compose.computeDragSwap(2, -70f, heights, spacing)
        assertNotNull(upSwap)
        assertEquals(1, upSwap!!.targetIndex)
        assertEquals(-70f + step, upSwap.adjustedOffsetPx, 0.001f)

        // Edge bounds: cannot drag index 0 up or last index down
        assertNull(com.github.gezimos.inkos.ui.compose.computeDragSwap(0, -100f, heights, spacing))
        assertNull(com.github.gezimos.inkos.ui.compose.computeDragSwap(2, 100f, heights, spacing))
    }
}


