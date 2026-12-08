package com.github.gezimos.inkos.data

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.util.UUID

enum class HomeWidgetKind {
    QUOTE,
    EVENTS,
    SHORTCUTS,
    TOTAL_USAGE,
    PAGE_DOTS,
    ANDROID_WIDGET,
    SHORTCUT_SPACE,
    WEATHER,
    FOLDER;

    fun toBottomWidgetTypeValue(): String = when (this) {
        QUOTE -> Constants.BottomWidgetType.Quote.value
        EVENTS -> Constants.BottomWidgetType.Events.value
        SHORTCUTS -> Constants.BottomWidgetType.Shortcuts.value
        TOTAL_USAGE -> Constants.BottomWidgetType.TotalUsage.value
        PAGE_DOTS -> Constants.BottomWidgetType.PageDots.value
        ANDROID_WIDGET -> Constants.BottomWidgetType.AndroidWidget.value
        SHORTCUT_SPACE -> Constants.BottomWidgetType.ShortcutSpace.value
        WEATHER -> Constants.BottomWidgetType.Weather.value
        FOLDER -> Constants.BottomWidgetType.Folder.value
    }

    companion object {
        fun fromBottomWidgetTypeValue(value: String): HomeWidgetKind? = when (value) {
            Constants.BottomWidgetType.Quote.value -> QUOTE
            Constants.BottomWidgetType.Events.value -> EVENTS
            Constants.BottomWidgetType.Shortcuts.value -> SHORTCUTS
            Constants.BottomWidgetType.TotalUsage.value -> TOTAL_USAGE
            Constants.BottomWidgetType.PageDots.value -> PAGE_DOTS
            Constants.BottomWidgetType.AndroidWidget.value -> ANDROID_WIDGET
            Constants.BottomWidgetType.ShortcutSpace.value -> SHORTCUT_SPACE
            Constants.BottomWidgetType.Weather.value -> WEATHER
            Constants.BottomWidgetType.Folder.value -> FOLDER
            else -> null
        }
    }
}

enum class ShortcutSpaceItemKind {
    APP,
    APP_SHORTCUT,
    PINNED_SHORTCUT,
    CUSTOM_INTENT_SHORTCUT
}

data class ShortcutSpaceItem(
    val id: String = UUID.randomUUID().toString(),
    val kind: ShortcutSpaceItemKind = ShortcutSpaceItemKind.APP,
    val label: String = "",
    val packageName: String = "",
    val activityClass: String = "",
    val shortcutId: String? = null,
    val userHandle: String = "",
    val intentUri: String? = null,
    val customIconPackPackage: String = "",
    val customIconDrawableName: String = "",
    val customImagePath: String = ""
)

data class ShortcutSpaceConfig(
    val title: String = "Space",
    val columns: Int = 3,
    val showIcons: Boolean = true,
    val showLabels: Boolean = true,
    val fontSizeSp: Int = 13,
    val itemSpacingDp: Int = 10,
    val iconSizeDp: Int = 36,
    val iconPackPackage: String = "",
    val iconAlignment: Int? = null,  // 0=Left, 1=Center, 2=Right (null -> Center)
    val labelAlignment: Int? = null, // 0=Left, 1=Center, 2=Right (null -> Center)
    val items: List<ShortcutSpaceItem> = emptyList()
) {
    fun resolvedIconAlignment(): Int = (iconAlignment ?: 1).coerceIn(0, 2)
    fun resolvedLabelAlignment(): Int = (labelAlignment ?: 1).coerceIn(0, 2)
}

enum class FolderSortOrder {
    NAME,
    MODIFIED_DESC,
    TYPE
}

data class FolderWidgetConfig(
    val title: String = "",
    val treeUri: String = "",
    val folderDisplayName: String = "",
    val sortOrder: FolderSortOrder = FolderSortOrder.NAME,
    val showHiddenFiles: Boolean = false,
    val showFileDetails: Boolean = true,
    val showFoldersFirst: Boolean = true,
    val fontSizeSp: Int = 14,
    val maxHeightDp: Int = 260
) {
    fun resolvedTitle(fallback: String): String =
        title.ifBlank { folderDisplayName.ifBlank { fallback } }

    fun resolvedSortOrder(): FolderSortOrder =
        sortOrder ?: FolderSortOrder.NAME
}

data class HomeWidgetEntry(
    val id: String = UUID.randomUUID().toString(),
    val kind: HomeWidgetKind = HomeWidgetKind.QUOTE,
    val androidWidgetId: Int = -1,
    val androidWidgetLabel: String = "",
    val androidWidgetHeight: Int = Constants.DEFAULT_ANDROID_WIDGET_HEIGHT,
    val androidWidgetMarginStart: Int = Constants.DEFAULT_ANDROID_WIDGET_MARGIN,
    val androidWidgetMarginEnd: Int = Constants.DEFAULT_ANDROID_WIDGET_MARGIN,
    val shortcutSpace: ShortcutSpaceConfig? = null,
    val folderWidget: FolderWidgetConfig? = null
)

object HomeWidgetSerializer {
    private val gson = Gson()
    private val listType = object : TypeToken<List<HomeWidgetEntry>>() {}.type

    fun toJson(widgets: List<HomeWidgetEntry>): String {
        return try {
            gson.toJson(widgets, listType)
        } catch (_: Exception) {
            "[]"
        }
    }

    fun fromJson(json: String?): List<HomeWidgetEntry>? {
        if (json.isNullOrBlank()) return null
        return try {
            val parsed: List<HomeWidgetEntry>? = gson.fromJson(json, listType)
            parsed?.map { entry ->
                // Defend against Gson null fields on older schemas
                when {
                    entry.kind == HomeWidgetKind.SHORTCUT_SPACE && entry.shortcutSpace == null ->
                        entry.copy(shortcutSpace = ShortcutSpaceConfig())
                    entry.kind == HomeWidgetKind.FOLDER && entry.folderWidget == null ->
                        entry.copy(folderWidget = FolderWidgetConfig())
                    else -> entry
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    fun createDefaultFromLegacy(prefs: Prefs): List<HomeWidgetEntry> {
        val legacyType = prefs.bottomWidgetType
        if (legacyType == Constants.BottomWidgetType.Disabled.value) {
            return emptyList()
        }
        val kind = HomeWidgetKind.fromBottomWidgetTypeValue(legacyType) ?: HomeWidgetKind.QUOTE
        return when (kind) {
            HomeWidgetKind.ANDROID_WIDGET -> listOf(
                HomeWidgetEntry(
                    kind = HomeWidgetKind.ANDROID_WIDGET,
                    androidWidgetId = prefs.androidWidgetId,
                    androidWidgetHeight = prefs.androidWidgetHeight,
                    androidWidgetMarginStart = prefs.androidWidgetMarginStart,
                    androidWidgetMarginEnd = prefs.androidWidgetMarginEnd
                )
            )
            HomeWidgetKind.SHORTCUT_SPACE -> listOf(newShortcutSpace())
            HomeWidgetKind.FOLDER -> listOf(newFolderWidget())
            else -> listOf(newSystemWidget(kind))
        }
    }

    fun newSystemWidget(kind: HomeWidgetKind): HomeWidgetEntry {
        return HomeWidgetEntry(
            id = UUID.randomUUID().toString(),
            kind = kind
        )
    }

    fun newAndroidWidget(
        widgetId: Int,
        label: String,
        height: Int = Constants.DEFAULT_ANDROID_WIDGET_HEIGHT,
        marginStart: Int = Constants.DEFAULT_ANDROID_WIDGET_MARGIN,
        marginEnd: Int = Constants.DEFAULT_ANDROID_WIDGET_MARGIN
    ): HomeWidgetEntry {
        return HomeWidgetEntry(
            id = UUID.randomUUID().toString(),
            kind = HomeWidgetKind.ANDROID_WIDGET,
            androidWidgetId = widgetId,
            androidWidgetLabel = label,
            androidWidgetHeight = height,
            androidWidgetMarginStart = marginStart,
            androidWidgetMarginEnd = marginEnd
        )
    }

    fun newShortcutSpace(title: String = "Space"): HomeWidgetEntry {
        return HomeWidgetEntry(
            id = UUID.randomUUID().toString(),
            kind = HomeWidgetKind.SHORTCUT_SPACE,
            shortcutSpace = ShortcutSpaceConfig(title = title)
        )
    }

    fun newFolderWidget(title: String = ""): HomeWidgetEntry {
        return HomeWidgetEntry(
            id = UUID.randomUUID().toString(),
            kind = HomeWidgetKind.FOLDER,
            folderWidget = FolderWidgetConfig(title = title)
        )
    }
}

object HomeWidgetNavigator {
    fun nextIndex(current: Int, size: Int, infinite: Boolean): Int {
        if (size <= 1) return 0
        val clamped = current.coerceIn(0, size - 1)
        return if (infinite) (clamped + 1) % size else (clamped + 1).coerceAtMost(size - 1)
    }

    fun previousIndex(current: Int, size: Int, infinite: Boolean): Int {
        if (size <= 1) return 0
        val clamped = current.coerceIn(0, size - 1)
        return if (infinite) (clamped - 1 + size) % size else (clamped - 1).coerceAtLeast(0)
    }
}

enum class WidgetIndicatorPosition(val value: String) {
    NONE("none"),
    BOTTOM("bottom"),
    LEFT("left"),
    RIGHT("right");

    companion object {
        fun fromValue(raw: String?): WidgetIndicatorPosition =
            entries.firstOrNull { it.value == raw } ?: NONE
    }
}

enum class WidgetSwipeOutcome {
    NONE,
    NEXT_WIDGET,
    PREV_WIDGET,
    SCREEN_SWIPE_LEFT,
    SCREEN_SWIPE_RIGHT
}

enum class WidgetSwipeStage {
    NONE,
    SHORT,
    LONG
}

object WidgetSwipeClassifier {
    /**
     * Ensures there is always a comfortable separation between the short widget-switch
     * threshold and the long screen-gesture threshold.
     */
    fun effectiveLongThreshold(shortThreshold: Float, longThreshold: Float, minGap: Float): Float {
        return maxOf(longThreshold, shortThreshold + minGap)
    }

    /**
     * Evaluates the live drag stage during a horizontal swipe so subtle two-stage haptic cues
     * can notify the user without visual clutter.
     */
    fun dragStage(
        dragDeltaPx: Float,
        widgetCount: Int,
        shortThresholdPx: Float,
        longThresholdPx: Float,
        minGapPx: Float
    ): WidgetSwipeStage {
        if (shortThresholdPx <= 0f) return WidgetSwipeStage.NONE
        val distance = kotlin.math.abs(dragDeltaPx)
        if (widgetCount <= 1) {
            return if (distance >= shortThresholdPx) WidgetSwipeStage.LONG else WidgetSwipeStage.NONE
        }
        val effectiveLong = effectiveLongThreshold(shortThresholdPx, longThresholdPx, minGapPx)
        return when {
            distance >= effectiveLong -> WidgetSwipeStage.LONG
            distance >= shortThresholdPx -> WidgetSwipeStage.SHORT
            else -> WidgetSwipeStage.NONE
        }
    }

    /**
     * Classifies a completed horizontal swipe on the widget area when the pointer is released.
     * Negative [totalDragPx] is a right-to-left swipe (next widget / global swipe left);
     * positive [totalDragPx] is a left-to-right swipe (previous widget / global swipe right).
     */
    fun classify(
        totalDragPx: Float,
        widgetCount: Int,
        activeIndex: Int,
        infiniteScroll: Boolean,
        shortThresholdPx: Float,
        longThresholdPx: Float,
        minGapPx: Float
    ): WidgetSwipeOutcome {
        val distance = kotlin.math.abs(totalDragPx)
        if (shortThresholdPx <= 0f || distance < shortThresholdPx) {
            return WidgetSwipeOutcome.NONE
        }

        val isSwipeLeft = totalDragPx < 0f

        if (widgetCount <= 1) {
            return if (isSwipeLeft) {
                WidgetSwipeOutcome.SCREEN_SWIPE_LEFT
            } else {
                WidgetSwipeOutcome.SCREEN_SWIPE_RIGHT
            }
        }

        val effectiveLong = effectiveLongThreshold(shortThresholdPx, longThresholdPx, minGapPx)
        if (distance >= effectiveLong) {
            return if (isSwipeLeft) {
                WidgetSwipeOutcome.SCREEN_SWIPE_LEFT
            } else {
                WidgetSwipeOutcome.SCREEN_SWIPE_RIGHT
            }
        }

        val clampedIndex = activeIndex.coerceIn(0, widgetCount - 1)
        return if (isSwipeLeft) {
            val nextIdx = HomeWidgetNavigator.nextIndex(clampedIndex, widgetCount, infiniteScroll)
            if (nextIdx != clampedIndex) WidgetSwipeOutcome.NEXT_WIDGET
            else WidgetSwipeOutcome.SCREEN_SWIPE_LEFT
        } else {
            val prevIdx = HomeWidgetNavigator.previousIndex(clampedIndex, widgetCount, infiniteScroll)
            if (prevIdx != clampedIndex) WidgetSwipeOutcome.PREV_WIDGET
            else WidgetSwipeOutcome.SCREEN_SWIPE_RIGHT
        }
    }
}

