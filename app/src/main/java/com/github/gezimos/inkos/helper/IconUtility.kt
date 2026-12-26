package com.github.gezimos.inkos.helper

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.res.XmlResourceParser
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.UserHandle
import android.util.LruCache
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import com.github.gezimos.inkos.R
import com.github.gezimos.inkos.data.Constants
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sqrt
import org.xmlpull.v1.XmlPullParser

object IconUtility {


    private const val TAG = "IconUtility"

    private val bitmapCache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(
        maxOf(
            (Runtime.getRuntime().maxMemory() / 1024 / 8).toInt(),
            50 * 128 * 128 * 4 / 1024
        )
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return value.byteCount / 1024
        }
    }

    private val tintFilterCache = java.util.concurrent.ConcurrentHashMap<Int, ColorMatrixColorFilter>()
    private val imageBitmapCache: LruCache<String, ImageBitmap> = LruCache(400)
    private val failedLookupCache: LruCache<String, Boolean> = LruCache(256)

    @Volatile var tintContrast: Float = 1.0f
    @Volatile var iconPackFallbackMode: Int = Constants.IconPackFallbackMode.AUTO

    fun clearCache() {
        bitmapCache.evictAll()
        imageBitmapCache.evictAll()
        failedLookupCache.evictAll()
        tintFilterCache.clear()
    }

    fun getCachedBitmap(key: String): Bitmap? {
        val cached = bitmapCache.get(key) ?: return null
        if (cached.isRecycled) {
            bitmapCache.remove(key)
            imageBitmapCache.remove(key)
            return null
        }
        return cached
    }

    fun getCachedImageBitmap(key: String): ImageBitmap? {
        val bmp = getCachedBitmap(key) ?: return null
        return imageBitmapCache.get(key) ?: bmp.asImageBitmap().also {
            imageBitmapCache.put(key, it)
        }
    }

    fun isKnownMissing(key: String): Boolean = failedLookupCache.get(key) == true

    fun markMissing(key: String) {
        failedLookupCache.put(key, true)
    }

    @Synchronized
    fun cacheBitmapIfAbsent(key: String, bitmap: Bitmap) {
        if (bitmap.isRecycled) return
        failedLookupCache.remove(key)
        val existing = bitmapCache.get(key)
        if (existing == null || existing.isRecycled) {
            bitmapCache.put(key, bitmap)
            imageBitmapCache.put(key, bitmap.asImageBitmap())
        }
    }

    fun appIconCacheKey(
        packageName: String,
        iconSourceMode: Int,
        selectedIconPackPackage: String,
        sizePx: Int,
        activityClass: String = "",
        userHandle: UserHandle? = null,
        shortcutId: String? = null,
        tintArgb: Int = 0,
        iconShapeId: Int = -1,
        bgArgb: Int = 0
    ): String = buildAppIconCacheKey(packageName, iconSourceMode, selectedIconPackPackage, sizePx, activityClass, userHandle, shortcutId, tintArgb, iconShapeId, bgArgb)

    private fun buildAppIconCacheKey(
        packageName: String,
        iconSourceMode: Int,
        selectedIconPackPackage: String,
        sizePx: Int,
        activityClass: String,
        userHandle: UserHandle?,
        shortcutId: String?,
        tintArgb: Int,
        iconShapeId: Int,
        bgArgb: Int
    ): String {
        val isSynth = isSyntheticPackage(packageName) &&
            (shortcutId == null || isInkOSInternalShortcut(shortcutId))
        val effectiveFallback = iconPackFallbackMode
        val shapeSuffix = if ((iconSourceMode == 5 || iconSourceMode == 6 || iconSourceMode == 3) && iconShapeId >= 0) ":s$iconShapeId" else ""
        val contrastSuffix = if (iconSourceMode == 4 || (iconSourceMode == 3 && effectiveFallback == Constants.IconPackFallbackMode.MONOCHROME)) ":c${(tintContrast * 10f).toInt()}" else ""
        val bgSuffix = if (iconSourceMode == 6 || iconSourceMode == 3) ":b$bgArgb" else ""
        val fallbackSuffix = if (iconSourceMode == 3) ":fb$effectiveFallback:t$tintArgb" else ""
        return if (shortcutId != null && !isSynth) {
            when (iconSourceMode) {
                4 -> "shortcut:mono:$tintArgb:$packageName:$shortcutId:$selectedIconPackPackage:$sizePx$contrastSuffix"
                5 -> "shortcut:minimal:$tintArgb:$packageName:$shortcutId:$selectedIconPackPackage:$sizePx$shapeSuffix"
                6 -> "shortcut:filled:$tintArgb:$packageName:$shortcutId:$selectedIconPackPackage:$sizePx$shapeSuffix$bgSuffix"
                3 -> "shortcut:pack:$packageName:$shortcutId:$selectedIconPackPackage:$sizePx$fallbackSuffix$shapeSuffix$contrastSuffix$bgSuffix"
                else -> "shortcut:$packageName:$shortcutId:$iconSourceMode:$selectedIconPackPackage:$sizePx"
            }
        } else {
            buildCacheKey(packageName, iconSourceMode, sizePx, isSynth, selectedIconPackPackage, activityClass, userHandle, tintArgb) +
                fallbackSuffix + shapeSuffix + contrastSuffix + bgSuffix
        }
    }

    fun loadAppIcon(
        context: Context,
        packageName: String,
        iconSourceMode: Int,
        selectedIconPackPackage: String,
        sizePx: Int,
        activityClass: String = "",
        userHandle: UserHandle? = null,
        shortcutId: String? = null,
        tintArgb: Int = 0,
        iconShapeId: Int = -1,
        bgArgb: Int = 0
    ): Pair<String, Bitmap?> {
        val isSynth = isSyntheticPackage(packageName) &&
            (shortcutId == null || isInkOSInternalShortcut(shortcutId))
        val isShortcutOverride = shortcutId != null && !isSynth
        val cacheKey = buildAppIconCacheKey(packageName, iconSourceMode, selectedIconPackPackage, sizePx, activityClass, userHandle, shortcutId, tintArgb, iconShapeId, bgArgb)

        // Fast path: already cached or known missing
        getCachedBitmap(cacheKey)?.let { return cacheKey to it }
        if (isKnownMissing(cacheKey)) return cacheKey to null

        if (iconSourceMode == 0) return cacheKey to null

        val bitmap: Bitmap? = try {
            when {
                isSynth -> {
                    if (iconSourceMode == 5 || iconSourceMode == 6) {
                        val res = getSyntheticDrawableRes(packageName)
                        val sil = if (res != null) {
                            ContextCompat.getDrawable(context, res)
                                ?.let { renderMinimalSilhouette(it, sizePx, tintArgb) }
                                ?: getMinimalAppIconBitmap(context, context.packageName, sizePx, tintArgb)
                        } else {
                            getMinimalAppIconBitmap(context, context.packageName, sizePx, tintArgb)
                        }
                        if (iconSourceMode == 6 && sil != null) invertToFilledTile(sil, sizePx, tintArgb, bgArgb, iconShapeId) else sil
                    } else if (iconSourceMode == 4) {
                        val res = getSyntheticDrawableRes(packageName)
                        if (res != null) {
                            ContextCompat.getDrawable(context, res)?.let { d ->
                                val mut = d.mutate()
                                mut.setTint(tintArgb)
                                mut.setTintMode(PorterDuff.Mode.SRC_IN)
                                val size = sizePx.coerceAtLeast(1)
                                val padding = (size * 0.2f).toInt()
                                val bitmap = createBitmap(size, size, Bitmap.Config.ARGB_8888)
                                mut.setBounds(padding, padding, size - padding, size - padding)
                                mut.draw(Canvas(bitmap))
                                bitmap
                            }
                        } else {
                            getMonochromeAppIconBitmap(context, context.packageName, sizePx, tintArgb)
                        }
                    } else {
                        val raw = if (iconSourceMode == 3) {
                            val cls = activityClass.ifEmpty {
                                context.packageManager.getLaunchIntentForPackage(packageName)?.component?.className ?: ""
                            }
                            IconPackUtility.getIconFromPack(context, selectedIconPackPackage, packageName, cls)
                                ?.let { drawableToBitmap(it, sizePx) }
                                ?: renderSyntheticPackFallback(context, packageName, sizePx, tintArgb, bgArgb, iconShapeId, selectedIconPackPackage)
                        } else getSyntheticIconBitmap(context, packageName, sizePx)
                        raw
                    }
                }

                isShortcutOverride -> {
                    if (iconSourceMode == 5 || iconSourceMode == 6) {
                        val isPinned = try {
                            PinnedShortcutUtility.isPinned(context, packageName, shortcutId!!, userHandle ?: android.os.Process.myUserHandle())
                        } catch (_: Exception) { false }
                        val sil = if (isPinned) {
                            // PWA / user-pinned: matrix-tint the shortcut bitmap (preserves brightness/structure)
                            val raw = getShortcutIconBitmap(context, packageName, shortcutId!!, userHandle, sizePx)
                                ?: getFullAppIconBitmap(context, packageName, sizePx, activityClass, userHandle)
                            raw?.let { bakeMatrixTint(it, tintArgb, sizePx) }
                                ?: getInkOSMonochromeDrawable(context)?.let { renderMonochromeBaked(it, sizePx, tintArgb) }
                        } else if (iconSourceMode == 6) {
                            // App shortcut: render parent app's Filled icon
                            getFilledAppIconBitmap(context, packageName, sizePx, tintArgb, bgArgb, activityClass, userHandle, iconShapeId)
                                ?: getInkOSMonochromeDrawable(context)?.let { renderMonochromeBaked(it, sizePx, tintArgb) }
                        } else {
                            // App shortcut (manifest/dynamic): ignore shortcut icon, render parent app's Minimal
                            getMinimalAppIconBitmap(context, packageName, sizePx, tintArgb, activityClass, userHandle, iconShapeId)
                                ?: getInkOSMonochromeDrawable(context)?.let { renderMonochromeBaked(it, sizePx, tintArgb) }
                        }
                        if (iconSourceMode == 6 && isPinned && sil != null) invertToFilledTile(sil, sizePx, tintArgb, bgArgb, iconShapeId) else sil
                    } else {
                        val raw = if (iconSourceMode == 3) {
                            val cls = activityClass.ifEmpty {
                                context.packageManager.getLaunchIntentForPackage(packageName)?.component?.className ?: ""
                            }
                            IconPackUtility.getIconFromPack(context, selectedIconPackPackage, packageName, cls)
                                ?.let { drawableToBitmap(it, sizePx) }
                                ?: renderShortcutPackFallback(
                                    context, packageName, shortcutId!!, userHandle, sizePx,
                                    activityClass, tintArgb, bgArgb, iconShapeId, selectedIconPackPackage
                                )
                        } else {
                            getShortcutIconBitmap(context, packageName, shortcutId!!, userHandle, sizePx)
                                ?: getFullAppIconBitmap(context, packageName, sizePx, activityClass, userHandle)
                        }
                        if (iconSourceMode == 4 && raw != null) bakeMatrixTint(raw, tintArgb, sizePx) else raw
                    }
                }

                else -> when (iconSourceMode) {
                    2 -> getFullAppIconBitmap(context, packageName, sizePx, activityClass, userHandle)
                    4 -> getMonochromeAppIconBitmap(context, packageName, sizePx, tintArgb, activityClass, userHandle)
                    5 -> getMinimalAppIconBitmap(context, packageName, sizePx, tintArgb, activityClass, userHandle, iconShapeId)
                        ?: getInkOSMonochromeDrawable(context)?.let { renderMonochromeBaked(it, sizePx, tintArgb) }
                    6 -> getFilledAppIconBitmap(context, packageName, sizePx, tintArgb, bgArgb, activityClass, userHandle, iconShapeId)
                        ?: getInkOSMonochromeDrawable(context)?.let { renderMonochromeBaked(it, sizePx, tintArgb)?.let { silh -> invertToFilledTile(silh, sizePx, tintArgb, bgArgb, iconShapeId) } }
                    3 -> {
                        val cls = activityClass.ifEmpty {
                            context.packageManager.getLaunchIntentForPackage(packageName)?.component?.className ?: ""
                        }
                        IconPackUtility.getIconFromPack(context, selectedIconPackPackage, packageName, cls)
                            ?.let { drawableToBitmap(it, sizePx) }
                            ?: renderAppPackFallback(
                                context, packageName, sizePx, activityClass, userHandle,
                                tintArgb, bgArgb, iconShapeId, selectedIconPackPackage
                            )
                    }
                    else -> null
                }
            }
        } catch (_: Exception) { null }

        if (bitmap != null) {
            cacheBitmapIfAbsent(cacheKey, bitmap)
        } else {
            markMissing(cacheKey)
        }
        return cacheKey to bitmap
    }

    private fun resolveFallbackTint(tintArgb: Int, bgArgb: Int): Int {
        if (tintArgb != 0) return tintArgb
        if (bgArgb != 0) {
            val lum = 0.2126f * Color.red(bgArgb) + 0.7152f * Color.green(bgArgb) + 0.0722f * Color.blue(bgArgb)
            return if (lum < 128f) Color.WHITE else Color.BLACK
        }
        return Color.BLACK
    }

    private fun resolveFallbackBg(bgArgb: Int, tintArgb: Int): Int {
        if (bgArgb != 0) return bgArgb
        if (tintArgb != 0) {
            val lum = 0.2126f * Color.red(tintArgb) + 0.7152f * Color.green(tintArgb) + 0.0722f * Color.blue(tintArgb)
            return if (lum < 128f) Color.WHITE else Color.BLACK
        }
        return Color.WHITE
    }

    private fun resolvePackAlignedTint(packStyle: IconPackStyleInfo, effTint: Int, effBg: Int): Int {
        val packTint = packStyle.dominantTintArgb
        if (packTint == 0) return effTint
        val packLum = (0.2126f * Color.red(packTint) + 0.7152f * Color.green(packTint) + 0.0722f * Color.blue(packTint)) / 255f
        val bgLum = (0.2126f * Color.red(effBg) + 0.7152f * Color.green(effBg) + 0.0722f * Color.blue(effBg)) / 255f
        return if (abs(packLum - bgLum) >= 0.30f) packTint else effTint
    }

    private fun renderAppPackFallback(
        context: Context,
        packageName: String,
        sizePx: Int,
        activityClass: String,
        userHandle: UserHandle?,
        tintArgb: Int,
        bgArgb: Int,
        iconShapeId: Int,
        selectedIconPackPackage: String
    ): Bitmap? {
        val effTint = resolveFallbackTint(tintArgb, bgArgb)
        val effBg = resolveFallbackBg(bgArgb, effTint)
        return when (iconPackFallbackMode) {
            Constants.IconPackFallbackMode.AUTO -> {
                val packStyle = IconPackUtility.getPackVisualStyle(context, selectedIconPackPackage)
                val alignedTint = resolvePackAlignedTint(packStyle, effTint, effBg)
                when (packStyle.style) {
                    IconPackVisualStyle.LINE_ART_MONO ->
                        getOutlineAppIconBitmap(context, packageName, sizePx, alignedTint, activityClass, userHandle, iconShapeId)
                            ?: getMinimalAppIconBitmap(context, packageName, sizePx, alignedTint, activityClass, userHandle, iconShapeId)
                            ?: getFullAppIconBitmap(context, packageName, sizePx, activityClass, userHandle)
                    IconPackVisualStyle.FILLED_MONO -> {
                        if (IconPackUtility.hasIconPackMask(context, selectedIconPackPackage)) {
                            val full = getFullAppIconBitmap(context, packageName, sizePx, activityClass, userHandle)
                            if (full != null) {
                                IconPackUtility.applyIconPackMask(context, selectedIconPackPackage, full, sizePx, packageName)
                                    ?.let { return it }
                            }
                        }
                        getMinimalAppIconBitmap(context, packageName, sizePx, alignedTint, activityClass, userHandle, iconShapeId)
                            ?: getMonochromeAppIconBitmap(context, packageName, sizePx, alignedTint, activityClass, userHandle)
                            ?: getFullAppIconBitmap(context, packageName, sizePx, activityClass, userHandle)
                    }
                    IconPackVisualStyle.COLORFUL -> {
                        if (IconPackUtility.hasIconPackMask(context, selectedIconPackPackage)) {
                            val full = getFullAppIconBitmap(context, packageName, sizePx, activityClass, userHandle)
                            if (full != null) {
                                IconPackUtility.applyIconPackMask(context, selectedIconPackPackage, full, sizePx, packageName)
                                    ?.let { return it }
                            }
                        }
                        getMinimalAppIconBitmap(context, packageName, sizePx, effTint, activityClass, userHandle, iconShapeId)
                            ?: getMonochromeAppIconBitmap(context, packageName, sizePx, effTint, activityClass, userHandle)
                            ?: getFullAppIconBitmap(context, packageName, sizePx, activityClass, userHandle)
                    }
                }
            }
            Constants.IconPackFallbackMode.OUTLINE ->
                getOutlineAppIconBitmap(context, packageName, sizePx, effTint, activityClass, userHandle, iconShapeId)
                    ?: getMinimalAppIconBitmap(context, packageName, sizePx, effTint, activityClass, userHandle, iconShapeId)
                    ?: getFullAppIconBitmap(context, packageName, sizePx, activityClass, userHandle)
            Constants.IconPackFallbackMode.MINIMAL ->
                getMinimalAppIconBitmap(context, packageName, sizePx, effTint, activityClass, userHandle, iconShapeId)
                    ?: getFullAppIconBitmap(context, packageName, sizePx, activityClass, userHandle)
            Constants.IconPackFallbackMode.MONOCHROME ->
                getMonochromeAppIconBitmap(context, packageName, sizePx, effTint, activityClass, userHandle)
                    ?: getFullAppIconBitmap(context, packageName, sizePx, activityClass, userHandle)
            Constants.IconPackFallbackMode.FILLED ->
                getFilledAppIconBitmap(context, packageName, sizePx, effTint, effBg, activityClass, userHandle, iconShapeId)
                    ?: getFullAppIconBitmap(context, packageName, sizePx, activityClass, userHandle)
            else ->
                getFullAppIconBitmap(context, packageName, sizePx, activityClass, userHandle)
        }
    }

    private fun renderShortcutPackFallback(
        context: Context,
        packageName: String,
        shortcutId: String,
        userHandle: UserHandle?,
        sizePx: Int,
        activityClass: String,
        tintArgb: Int,
        bgArgb: Int,
        iconShapeId: Int,
        selectedIconPackPackage: String
    ): Bitmap? {
        val effTint = resolveFallbackTint(tintArgb, bgArgb)
        val effBg = resolveFallbackBg(bgArgb, effTint)
        val rawShortcut = getShortcutIconBitmap(context, packageName, shortcutId, userHandle, sizePx)
            ?: getFullAppIconBitmap(context, packageName, sizePx, activityClass, userHandle)
        return when (iconPackFallbackMode) {
            Constants.IconPackFallbackMode.AUTO -> {
                val packStyle = IconPackUtility.getPackVisualStyle(context, selectedIconPackPackage)
                val alignedTint = resolvePackAlignedTint(packStyle, effTint, effBg)
                if (packStyle.style == IconPackVisualStyle.LINE_ART_MONO) {
                    return rawShortcut?.let { renderOutlineFromBitmap(it, sizePx, alignedTint) }
                        ?: getOutlineAppIconBitmap(context, packageName, sizePx, alignedTint, activityClass, userHandle, iconShapeId)
                }
                if (rawShortcut != null && IconPackUtility.hasIconPackMask(context, selectedIconPackPackage)) {
                    IconPackUtility.applyIconPackMask(context, selectedIconPackPackage, rawShortcut, sizePx, "$packageName:$shortcutId")
                        ?.let { return it }
                }
                rawShortcut?.let { bakeMatrixTint(it, alignedTint, sizePx) }
                    ?: getMinimalAppIconBitmap(context, packageName, sizePx, alignedTint, activityClass, userHandle, iconShapeId)
            }
            Constants.IconPackFallbackMode.OUTLINE ->
                rawShortcut?.let { renderOutlineFromBitmap(it, sizePx, effTint) }
                    ?: getOutlineAppIconBitmap(context, packageName, sizePx, effTint, activityClass, userHandle, iconShapeId)
            Constants.IconPackFallbackMode.MINIMAL ->
                getMinimalAppIconBitmap(context, packageName, sizePx, effTint, activityClass, userHandle, iconShapeId)
                    ?: rawShortcut?.let { bakeMatrixTint(it, effTint, sizePx) }
            Constants.IconPackFallbackMode.MONOCHROME ->
                rawShortcut?.let { bakeMatrixTint(it, effTint, sizePx) }
            Constants.IconPackFallbackMode.FILLED ->
                getFilledAppIconBitmap(context, packageName, sizePx, effTint, effBg, activityClass, userHandle, iconShapeId)
                    ?: rawShortcut?.let { invertToFilledTile(bakeMatrixTint(it, effTint, sizePx), sizePx, effTint, effBg, iconShapeId) }
            else -> rawShortcut
        }
    }

    private fun renderSyntheticPackFallback(
        context: Context,
        packageName: String,
        sizePx: Int,
        tintArgb: Int,
        bgArgb: Int,
        iconShapeId: Int,
        selectedIconPackPackage: String
    ): Bitmap? {
        val effTint = resolveFallbackTint(tintArgb, bgArgb)
        val effBg = resolveFallbackBg(bgArgb, effTint)
        val res = getSyntheticDrawableRes(packageName)
        return when (iconPackFallbackMode) {
            Constants.IconPackFallbackMode.AUTO -> {
                val packStyle = IconPackUtility.getPackVisualStyle(context, selectedIconPackPackage)
                val alignedTint = resolvePackAlignedTint(packStyle, effTint, effBg)
                if (packStyle.style == IconPackVisualStyle.LINE_ART_MONO) {
                    return if (res != null) {
                        ContextCompat.getDrawable(context, res)?.let { renderOutlineFromDrawable(it, sizePx, alignedTint) }
                    } else {
                        getOutlineAppIconBitmap(context, context.packageName, sizePx, alignedTint, iconShapeId = iconShapeId)
                    }
                }
                if (IconPackUtility.hasIconPackMask(context, selectedIconPackPackage)) {
                    val raw = getSyntheticIconBitmap(context, packageName, sizePx)
                    if (raw != null) {
                        IconPackUtility.applyIconPackMask(context, selectedIconPackPackage, raw, sizePx, packageName)
                            ?.let { return it }
                    }
                }
                if (res != null) {
                    ContextCompat.getDrawable(context, res)?.let { renderMinimalSilhouette(it, sizePx, alignedTint) }
                } else {
                    getMinimalAppIconBitmap(context, context.packageName, sizePx, alignedTint)
                }
            }
            Constants.IconPackFallbackMode.OUTLINE -> {
                if (res != null) {
                    ContextCompat.getDrawable(context, res)?.let { renderOutlineFromDrawable(it, sizePx, effTint) }
                } else {
                    getOutlineAppIconBitmap(context, context.packageName, sizePx, effTint, iconShapeId = iconShapeId)
                }
            }
            Constants.IconPackFallbackMode.MINIMAL -> {
                if (res != null) {
                    ContextCompat.getDrawable(context, res)?.let { renderMinimalSilhouette(it, sizePx, effTint) }
                } else {
                    getMinimalAppIconBitmap(context, context.packageName, sizePx, effTint)
                }
            }
            Constants.IconPackFallbackMode.MONOCHROME -> {
                if (res != null) {
                    ContextCompat.getDrawable(context, res)?.let { d ->
                        val mut = d.mutate()
                        mut.setTint(effTint)
                        mut.setTintMode(PorterDuff.Mode.SRC_IN)
                        val size = sizePx.coerceAtLeast(1)
                        val padding = (size * 0.2f).toInt()
                        val bmp = createBitmap(size, size, Bitmap.Config.ARGB_8888)
                        mut.setBounds(padding, padding, size - padding, size - padding)
                        mut.draw(Canvas(bmp))
                        bmp
                    }
                } else {
                    getMonochromeAppIconBitmap(context, context.packageName, sizePx, effTint)
                }
            }
            Constants.IconPackFallbackMode.FILLED -> {
                val sil = if (res != null) {
                    ContextCompat.getDrawable(context, res)?.let { renderMinimalSilhouette(it, sizePx, effTint) }
                } else {
                    getMinimalAppIconBitmap(context, context.packageName, sizePx, effTint)
                }
                sil?.let { invertToFilledTile(it, sizePx, effTint, effBg, iconShapeId) }
            }
            else -> getSyntheticIconBitmap(context, packageName, sizePx)
        }
    }

    fun buildCacheKey(
        packageName: String,
        iconSourceMode: Int,
        sizePx: Int,
        isSynthetic: Boolean,
        iconPackPackage: String = "",
        activityClass: String = "",
        userHandle: UserHandle? = null,
        tintArgb: Int = 0
    ): String {
        return if (isSynthetic) {
            when (iconSourceMode) {
                4 -> "synthetic:mono:$tintArgb:$packageName:$sizePx"
                5 -> "synthetic:minimal:$tintArgb:$packageName:$sizePx"
                6 -> "synthetic:filled:$tintArgb:$packageName:$sizePx"
                else -> "synthetic:$packageName:$sizePx"
            }
        } else {
            when (iconSourceMode) {
                3 -> if (activityClass.isNotEmpty() && userHandle != null) {
                    "pack:$iconPackPackage:$packageName:${userHandle}:$activityClass:$sizePx"
                } else if (activityClass.isNotEmpty()) {
                    "pack:$iconPackPackage:$packageName:$activityClass:$sizePx"
                } else {
                    "pack:$iconPackPackage:$packageName:$sizePx"
                }
                4 -> if (activityClass.isNotEmpty() && userHandle != null) {
                    "mono:$tintArgb:$packageName:${userHandle}:$activityClass:$sizePx"
                } else {
                    "mono:$tintArgb:$packageName:$sizePx"
                }
                5 -> if (activityClass.isNotEmpty() && userHandle != null) {
                    "minimal:$tintArgb:$packageName:${userHandle}:$activityClass:$sizePx"
                } else {
                    "minimal:$tintArgb:$packageName:$sizePx"
                }
                6 -> if (activityClass.isNotEmpty() && userHandle != null) {
                    "filled:$tintArgb:$packageName:${userHandle}:$activityClass:$sizePx"
                } else {
                    "filled:$tintArgb:$packageName:$sizePx"
                }
                2 -> if (activityClass.isNotEmpty() && userHandle != null) {
                    "full:$packageName:${userHandle}:$activityClass:$sizePx"
                } else {
                    "full:$packageName:$sizePx"
                }
                else -> "full:$packageName:$sizePx"
            }
        }
    }

    fun isSyntheticPackage(packageName: String): Boolean {
        return packageName.startsWith("com.inkos.") ||
            packageName.startsWith("app.inkos") ||
            packageName == com.github.gezimos.inkos.BuildConfig.APPLICATION_ID
    }

    fun isInkOSInternalShortcut(shortcutId: String): Boolean {
        return shortcutId.startsWith("inkos_")
    }

    fun buildTintColorMatrix(tintColor: androidx.compose.ui.graphics.Color): androidx.compose.ui.graphics.ColorMatrix {
        val tR = tintColor.red
        val tG = tintColor.green
        val tB = tintColor.blue
        val textLum = 0.2126f * tR + 0.7152f * tG + 0.0722f * tB
        val isDark = textLum < 0.5f
        val contrast = tintContrast
        val aR = (if (isDark) -0.2126f else 0.2126f) * contrast
        val aG = (if (isDark) -0.7152f else 0.7152f) * contrast
        val aB = (if (isDark) -0.0722f else 0.0722f) * contrast
        val aOff = if (isDark) 255f * contrast else 255f * (1f - contrast)
        val alphaWeight = 2f
        return androidx.compose.ui.graphics.ColorMatrix(floatArrayOf(
            0f, 0f, 0f, 0f, tR * 255f,
            0f, 0f, 0f, 0f, tG * 255f,
            0f, 0f, 0f, 0f, tB * 255f,
            aR, aG, aB, alphaWeight, aOff - alphaWeight * 255f
        ))
    }

    fun getInkOSFullIconBitmap(context: Context, sizePx: Int): Bitmap? {
        if (sizePx <= 0) return null

        val cacheKey = "inkos_full:$sizePx"
        bitmapCache.get(cacheKey)?.let { return it }

        return try {
            val pm = context.packageManager
            val drawable = pm.getApplicationIcon(context.packageName)
            val bitmap = if (drawable is AdaptiveIconDrawable) {
                renderAdaptiveIcon(drawable, sizePx)
            } else {
                drawableToBitmap(drawable, sizePx)
            }
            bitmapCache.put(cacheKey, bitmap)
            bitmap
        } catch (e: Exception) {
            Log.e(TAG, "Error getting inkOS full icon bitmap", e)
            null
        }
    }

    fun getSyntheticIconBitmap(context: Context, packageName: String, sizePx: Int): Bitmap? {
        if (sizePx <= 0) return null

        val drawableRes = getSyntheticDrawableRes(packageName)
            ?: return getInkOSFullIconBitmap(context, sizePx)

        val cacheKey = "synthetic:$packageName:$sizePx"
        bitmapCache.get(cacheKey)?.let { return it }

        return try {
            val drawable = ContextCompat.getDrawable(context, drawableRes)
                ?: return getInkOSFullIconBitmap(context, sizePx)

            val size = sizePx.coerceAtLeast(1)
            val bitmap = createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            canvas.drawColor(Color.WHITE)

            val padding = (size * 0.2f).toInt()
            drawable.setBounds(padding, padding, size - padding, size - padding)
            drawable.draw(canvas)

            bitmapCache.put(cacheKey, bitmap)
            bitmap
        } catch (_: Exception) {
            getInkOSFullIconBitmap(context, sizePx)
        }
    }

    private fun getSyntheticDrawableRes(packageName: String): Int? {
        return when {
            packageName.startsWith(Constants.INTERNAL_CONTACT_PREFIX) -> R.drawable.ic_contacts
            packageName.startsWith(Constants.INTERNAL_BOOKMARK_PREFIX) -> R.drawable.ic_web
            packageName.startsWith(Constants.INTERNAL_QUICK_ACTION_PREFIX) -> R.drawable.ic_web
            packageName == Constants.INTERNAL_MUSIC -> R.drawable.ic_music
            packageName == Constants.INTERNAL_FILES -> R.drawable.ic_files
            packageName == Constants.INTERNAL_WEB_SEARCH -> R.drawable.ic_web
            packageName == Constants.INTERNAL_SETTINGS -> R.drawable.ic_settings
            packageName == Constants.INTERNAL_CALCULATOR -> R.drawable.ic_calculator
            else -> null
        }
    }

    fun getFullAppIconBitmap(
        context: Context,
        packageName: String,
        sizePx: Int,
        activityClass: String = "",
        userHandle: UserHandle? = null
    ): Bitmap? {
        if (packageName.isBlank() || sizePx <= 0) return null

        val cacheKey = buildCacheKey(packageName, 2, sizePx, false, "", activityClass, userHandle)
        bitmapCache.get(cacheKey)?.let { return it }

        val sourceIcon = resolveSourceIconDrawable(context, packageName, activityClass, userHandle) ?: return null
        val bitmap = if (sourceIcon is AdaptiveIconDrawable) {
            renderAdaptiveIcon(sourceIcon, sizePx)
        } else {
            drawableToBitmap(sourceIcon, sizePx)
        }
        bitmapCache.put(cacheKey, bitmap)
        return bitmap
    }

    private fun resolveSourceIconDrawable(
        context: Context,
        packageName: String,
        activityClass: String,
        userHandle: UserHandle?
    ): Drawable? {
        if (activityClass.isNotEmpty() && userHandle != null) {
            try {
                val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
                if (launcherApps != null) {
                    val activities = launcherApps.getActivityList(packageName, userHandle)
                    val matching = activities.find { it.name == activityClass }
                        ?: activities.firstOrNull()
                    if (matching != null) {
                        val density = context.resources.displayMetrics.densityDpi
                        return matching.getIcon(density)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "LauncherApps icon failed for $packageName, falling back to PackageManager", e)
            }
        }
        return try {
            context.packageManager.getApplicationIcon(packageName)
        } catch (e: PackageManager.NameNotFoundException) {
            Log.w(TAG, "Package not found for icon: $packageName", e)
            null
        } catch (e: Exception) {
            Log.e(TAG, "Error getting source icon for $packageName", e)
            null
        }
    }

    fun getMonochromeAppIconBitmap(
        context: Context,
        packageName: String,
        sizePx: Int,
        tintArgb: Int,
        activityClass: String = "",
        userHandle: UserHandle? = null
    ): Bitmap? {
        if (packageName.isBlank() || sizePx <= 0) return null

        val sourceIcon = resolveSourceIconDrawable(context, packageName, activityClass, userHandle) ?: return null

        val adaptiveSource: AdaptiveIconDrawable? = when {
            sourceIcon is AdaptiveIconDrawable -> sourceIcon
            else -> try {
                context.packageManager.getApplicationIcon(packageName) as? AdaptiveIconDrawable
            } catch (_: Exception) { null }
        }

        if (adaptiveSource != null) {
            return bakeMatrixTint(renderAdaptiveIcon(adaptiveSource, sizePx), tintArgb, sizePx)
        }
        // Non-adaptive: legacy mono PNG → SRC_IN tint at native sizePx so dark-ink icons stay
        // visible in dark mode (matrix tint zeroes out alpha for uniform-luminance ink).
        val raw = drawableToBitmap(sourceIcon, sizePx)
        if (isEffectivelyMonochrome(raw)) {
            raw.recycle()
            val tinted = sourceIcon.mutate()
            tinted.setTint(tintArgb)
            tinted.setTintMode(PorterDuff.Mode.SRC_IN)
            return drawableToBitmap(tinted, sizePx)
        }
        return bakeMatrixTint(raw, tintArgb, sizePx)
    }

    private fun getInkOSMonochromeDrawable(context: Context): Drawable? {
        return try {
            val pm = context.packageManager
            val ourIcon = pm.getApplicationIcon(context.packageName) as? AdaptiveIconDrawable
            val mono: Drawable? = if (ourIcon != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ourIcon.monochrome
            } else {
                extractMonochromeFromManifest(context, context.packageName)
            }
            mono ?: ourIcon?.foreground
                ?: ContextCompat.getDrawable(context, R.drawable.ic_foreground)
        } catch (_: Exception) {
            ContextCompat.getDrawable(context, R.drawable.ic_foreground)
        }
    }

    fun getMinimalAppIconBitmap(
        context: Context, packageName: String, sizePx: Int, tintArgb: Int,
        activityClass: String = "", userHandle: UserHandle? = null, iconShapeId: Int = -1
    ): Bitmap? = getMinimalOrFilledIconBitmap(context, packageName, sizePx, tintArgb, 0, activityClass, userHandle, iconShapeId, filled = false)

    fun getFilledAppIconBitmap(
        context: Context, packageName: String, sizePx: Int, tintArgb: Int, bgArgb: Int,
        activityClass: String = "", userHandle: UserHandle? = null, iconShapeId: Int = -1
    ): Bitmap? = getMinimalOrFilledIconBitmap(context, packageName, sizePx, tintArgb, bgArgb, activityClass, userHandle, iconShapeId, filled = true)

    private fun getMinimalOrFilledIconBitmap(
        context: Context, packageName: String, sizePx: Int, tintArgb: Int, bgArgb: Int,
        activityClass: String, userHandle: UserHandle?, iconShapeId: Int, filled: Boolean
    ): Bitmap? {
        if (packageName.isBlank() || sizePx <= 0) return null
        val sourceIcon = resolveSourceIconDrawable(context, packageName, activityClass, userHandle) ?: return null
        val size = sizePx.coerceAtLeast(1)
        val rawSize = (size * 2).coerceIn(96, 256)

        val adaptiveSource: AdaptiveIconDrawable? = when {
            sourceIcon is AdaptiveIconDrawable -> sourceIcon
            else -> try {
                context.packageManager.getApplicationIcon(packageName) as? AdaptiveIconDrawable
            } catch (_: Exception) { null }
        }

        if (adaptiveSource != null) {
            // Type 1a: explicit monochrome layer
            val mono: Drawable? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                adaptiveSource.monochrome
            } else {
                extractMonochromeFromManifest(context, packageName, activityClass)
            }
            if (mono != null) {
                return finalizeType1or2(renderMinimalSilhouette(mono, sizePx, tintArgb), sizePx, tintArgb, bgArgb, iconShapeId, filled)
            }
            adaptiveSource.foreground?.let { fg ->
                val mut = fg.mutate()
                mut.setTintList(null)
                val raw = createBitmap(rawSize, rawSize, Bitmap.Config.ARGB_8888)
                mut.setBounds(0, 0, rawSize, rawSize)
                mut.draw(Canvas(raw))

                val rawCov = alphaCoverage(raw)
                if (rawCov > 0.008f) {
                    val cleaned = stripBackgroundPlateIfPresent(raw)
                    val plateStripped = cleaned !== raw
                    val cleanCov = alphaCoverage(cleaned)
                    if (plateStripped || (isEffectivelyMonochrome(cleaned) && cleanCov < 0.72f)) {
                        val sil = renderMinimalSilhouetteFromBitmap(cleaned, sizePx, tintArgb)
                        cleaned.recycle()
                        return finalizeType1or2(sil, sizePx, tintArgb, bgArgb, iconShapeId, filled)
                    }
                    // Foreground already has a transparent margin around the logo (don't discard it!)
                    if (cleanCov in 0.01f..0.68f) {
                        val sil = renderMinimalSilhouetteFromBitmap(cleaned, sizePx, tintArgb)
                        cleaned.recycle()
                        return finalizeType1or2(sil, sizePx, tintArgb, bgArgb, iconShapeId, filled)
                    }
                    // Type 2: bg absent → matrix-tint of fg-only
                    if (!isBackgroundPresent(adaptiveSource)) {
                        val tinted = bakeMatrixTint(cleaned, tintArgb, rawSize)
                        if (tinted !== cleaned) cleaned.recycle()
                        return finalizeType1or2(normalizeBitmap(tinted, size), sizePx, tintArgb, bgArgb, iconShapeId, filled)
                    }
                    cleaned.recycle()
                } else {
                    raw.recycle()
                }
                // Type 3: bg+fg composite → strip uniform plate if present, else polarity-aware luminance silhouette.
                val composite = renderAdaptiveIcon(adaptiveSource, rawSize)
                val stripped = stripBackgroundPlateIfPresent(composite)
                if (stripped !== composite) {
                    val sil = renderMinimalSilhouetteFromBitmap(stripped, sizePx, tintArgb)
                    stripped.recycle()
                    return finalizeType1or2(sil, sizePx, tintArgb, bgArgb, iconShapeId, filled)
                }
                return renderType3LuminanceSilhouette(stripped, sizePx, tintArgb, bgArgb, iconShapeId, filled, clipGlyphToShape = false)
            }
        }
        // Non-adaptive: strip uniform background plate first so legacy square icons become clean glyphs.
        val srcBitmap = createBitmap(rawSize, rawSize, Bitmap.Config.ARGB_8888)
        val mut = sourceIcon.mutate()
        mut.setTintList(null)
        mut.setBounds(0, 0, rawSize, rawSize)
        mut.draw(Canvas(srcBitmap))
        val cleaned = stripBackgroundPlateIfPresent(srcBitmap)
        val plateStripped = cleaned !== srcBitmap
        val cleanCov = alphaCoverage(cleaned)
        if (plateStripped || (isEffectivelyMonochrome(cleaned) && cleanCov < 0.72f)) {
            val sil = renderMinimalSilhouetteFromBitmap(cleaned, sizePx, tintArgb)
            cleaned.recycle()
            return finalizeType1or2(sil, sizePx, tintArgb, bgArgb, iconShapeId, filled)
        }
        return renderType3LuminanceSilhouette(cleaned, sizePx, tintArgb, bgArgb, iconShapeId, filled, clipGlyphToShape = false)
    }

    private fun finalizeType1or2(silhouette: Bitmap, sizePx: Int, tintArgb: Int, bgArgb: Int, iconShapeId: Int, filled: Boolean): Bitmap =
        if (filled) invertToFilledTile(silhouette, sizePx, tintArgb, bgArgb, iconShapeId) else silhouette

    private fun renderType3LuminanceSilhouette(src: Bitmap, sizePx: Int, tintArgb: Int, bgArgb: Int, iconShapeId: Int, filled: Boolean, clipGlyphToShape: Boolean = false): Bitmap {
        val size = sizePx.coerceAtLeast(1)
        return if (filled) {
            val glyphSize = (size * FILLED_GLYPH_SCALE).toInt().coerceAtLeast(1)
            val rawSil = renderLuminanceSilhouette(src, glyphSize, tintArgb)
            src.recycle()
            val sil = if (clipGlyphToShape) clipBitmapToIconShape(rawSil, iconShapeId) else rawSil
            invertToFilledTile(sil, sizePx, tintArgb, bgArgb, iconShapeId)
        } else {
            val sil = renderLuminanceSilhouette(src, size, tintArgb)
            src.recycle()
            if (clipGlyphToShape) clipBitmapToIconShape(sil, iconShapeId) else sil
        }
    }

    private const val FILLED_GLYPH_SCALE = 0.55f
    private const val OUTLINE_GRID_SIZE = 96

    /**
     * Renders an unthemed app icon as a crisp, anti-aliased line-art outline on a transparent
     * canvas so it blends seamlessly with minimalist line-art icon packs (e.g. Arcticons).
     */
    fun getOutlineAppIconBitmap(
        context: Context,
        packageName: String,
        sizePx: Int,
        tintArgb: Int,
        activityClass: String = "",
        userHandle: UserHandle? = null,
        iconShapeId: Int = -1
    ): Bitmap? {
        if (packageName.isBlank() || sizePx <= 0) return null
        val fg = extractCleanForegroundBitmap(context, packageName, OUTLINE_GRID_SIZE, activityClass, userHandle)
            ?: return null
        return renderOutlineCore(fg, sizePx, tintArgb)
    }

    /**
     * Renders an Android App Shortcut drawable as a clean, monochrome-tinted glyph
     * suitable for the launcher's high-contrast context sheets (stripping circular/square
     * background plates when present so dark and light themes stay crisp and legible).
     */
    fun renderShortcutMenuIcon(drawable: Drawable, sizePx: Int, tintArgb: Int): Bitmap? {
        val size = sizePx.coerceAtLeast(1)
        val rawSize = (size * 2).coerceIn(64, 128)
        return try {
            val raw: Bitmap = if (drawable is AdaptiveIconDrawable) {
                val fg = drawable.foreground
                if (fg != null) {
                    val bmp = createBitmap(rawSize, rawSize, Bitmap.Config.ARGB_8888)
                    val mut = fg.mutate()
                    mut.setTintList(null)
                    mut.setBounds(0, 0, rawSize, rawSize)
                    mut.draw(Canvas(bmp))
                    if (alphaCoverage(bmp) > 0.008f) {
                        bmp
                    } else {
                        bmp.recycle()
                        renderAdaptiveIcon(drawable, rawSize)
                    }
                } else {
                    renderAdaptiveIcon(drawable, rawSize)
                }
            } else {
                val bmp = createBitmap(rawSize, rawSize, Bitmap.Config.ARGB_8888)
                val mut = drawable.mutate()
                mut.setTintList(null)
                mut.setBounds(0, 0, rawSize, rawSize)
                mut.draw(Canvas(bmp))
                bmp
            }
            val cleaned = stripBackgroundPlateIfPresent(raw)
            val sil = renderMinimalSilhouetteFromBitmap(cleaned, size, tintArgb)
            cleaned.recycle()
            sil
        } catch (_: Exception) {
            null
        }
    }

    private fun renderOutlineFromDrawable(drawable: Drawable, sizePx: Int, tintArgb: Int): Bitmap {
        val raw = createBitmap(OUTLINE_GRID_SIZE, OUTLINE_GRID_SIZE, Bitmap.Config.ARGB_8888)
        val mut = drawable.mutate()
        mut.setTintList(null)
        mut.setBounds(0, 0, OUTLINE_GRID_SIZE, OUTLINE_GRID_SIZE)
        mut.draw(Canvas(raw))
        val cleaned = stripBackgroundPlateIfPresent(raw)
        val normalized = normalizeBitmap(cleaned, OUTLINE_GRID_SIZE, padding = 0.08f)
        return renderOutlineCore(normalized, sizePx, tintArgb)
    }

    private fun renderOutlineFromBitmap(srcBitmap: Bitmap, sizePx: Int, tintArgb: Int): Bitmap {
        val copy = createBitmap(OUTLINE_GRID_SIZE, OUTLINE_GRID_SIZE, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        Canvas(copy).drawBitmap(
            srcBitmap,
            android.graphics.Rect(0, 0, srcBitmap.width, srcBitmap.height),
            android.graphics.Rect(0, 0, OUTLINE_GRID_SIZE, OUTLINE_GRID_SIZE),
            paint
        )
        val cleaned = stripBackgroundPlateIfPresent(copy)
        val normalized = normalizeBitmap(cleaned, OUTLINE_GRID_SIZE, padding = 0.08f)
        return renderOutlineCore(normalized, sizePx, tintArgb)
    }

    private fun extractCleanForegroundBitmap(
        context: Context,
        packageName: String,
        gridSize: Int,
        activityClass: String,
        userHandle: UserHandle?
    ): Bitmap? {
        val sourceIcon = resolveSourceIconDrawable(context, packageName, activityClass, userHandle) ?: return null
        val adaptiveSource: AdaptiveIconDrawable? = when {
            sourceIcon is AdaptiveIconDrawable -> sourceIcon
            else -> try {
                context.packageManager.getApplicationIcon(packageName) as? AdaptiveIconDrawable
            } catch (_: Exception) { null }
        }

        if (adaptiveSource != null) {
            val mono: Drawable? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                adaptiveSource.monochrome
            } else {
                extractMonochromeFromManifest(context, packageName, activityClass)
            }
            if (mono != null) {
                val raw = createBitmap(gridSize, gridSize, Bitmap.Config.ARGB_8888)
                val mut = mono.mutate()
                mut.setTintList(null)
                mut.setBounds(0, 0, gridSize, gridSize)
                mut.draw(Canvas(raw))
                val cleaned = stripBackgroundPlateIfPresent(raw)
                return normalizeBitmap(cleaned, gridSize, padding = 0.08f)
            }
            adaptiveSource.foreground?.let { fg ->
                val raw = createBitmap(gridSize, gridSize, Bitmap.Config.ARGB_8888)
                val mut = fg.mutate()
                mut.setTintList(null)
                mut.setBounds(0, 0, gridSize, gridSize)
                mut.draw(Canvas(raw))
                if (alphaCoverage(raw) > 0.008f) {
                    val cleaned = stripBackgroundPlateIfPresent(raw)
                    return normalizeBitmap(cleaned, gridSize, padding = 0.08f)
                }
                raw.recycle()
            }
            val composite = renderAdaptiveIcon(adaptiveSource, gridSize)
            val cleaned = stripBackgroundPlateIfPresent(composite)
            return normalizeBitmap(cleaned, gridSize, padding = 0.08f)
        }

        val raw = createBitmap(gridSize, gridSize, Bitmap.Config.ARGB_8888)
        val mut = sourceIcon.mutate()
        mut.setTintList(null)
        mut.setBounds(0, 0, gridSize, gridSize)
        mut.draw(Canvas(raw))
        val cleaned = stripBackgroundPlateIfPresent(raw)
        return normalizeBitmap(cleaned, gridSize, padding = 0.08f)
    }

    /**
     * Detects and removes a uniform solid/subtle-gradient background plate (e.g. a white or
     * colored rounded square behind a logo) via border-seeded BFS flood fill, returning a
     * bitmap with only the inner foreground symbol on a transparent canvas.
     * Recycles [src] when returning a new bitmap; returns [src] unchanged if no plate is found.
     */
    private fun stripBackgroundPlateIfPresent(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        if (w < 8 || h < 8) return src

        val n = w * h
        val pixels = IntArray(n)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        var opaqueCount = 0
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                if (((pixels[row + x] ushr 24) and 0xff) > 32) {
                    opaqueCount++
                    if (x < minX) minX = x
                    if (y < minY) minY = y
                    if (x > maxX) maxX = x
                    if (y > maxY) maxY = y
                }
            }
        }
        if (opaqueCount == 0 || maxX <= minX || maxY <= minY) return src

        val bboxArea = (maxX - minX + 1) * (maxY - minY + 1)
        val bboxFill = opaqueCount.toFloat() / bboxArea.toFloat()
        // Irregular freeform shapes (logos already on transparent canvas) have lower bbox fill
        if (bboxFill < 0.60f) return src

        // Sample outer shell of the opaque region
        val shellIndices = IntArray(n)
        var shellCount = 0
        val bucketCounts = HashMap<Int, Int>(32)
        var bestBucket = 0
        var bestBucketCount = 0

        for (y in minY..maxY) {
            val row = y * w
            for (x in minX..maxX) {
                val idx = row + x
                val p = pixels[idx]
                val a = (p ushr 24) and 0xff
                if (a <= 140) continue
                val onBoxBorder = x <= minX + 1 || x >= maxX - 1 || y <= minY + 1 || y >= maxY - 1
                val touchesTransparent = x == 0 || y == 0 || x == w - 1 || y == h - 1 ||
                    ((pixels[idx - 1] ushr 24) and 0xff) <= 32 ||
                    ((pixels[idx + 1] ushr 24) and 0xff) <= 32 ||
                    ((pixels[idx - w] ushr 24) and 0xff) <= 32 ||
                    ((pixels[idx + w] ushr 24) and 0xff) <= 32
                if (onBoxBorder || touchesTransparent) {
                    shellIndices[shellCount++] = idx
                    val r = (p shr 16) and 0xff
                    val g = (p shr 8) and 0xff
                    val b = p and 0xff
                    val bucket = ((r shr 3) shl 10) or ((g shr 3) shl 5) or (b shr 3)
                    val c = (bucketCounts[bucket] ?: 0) + 1
                    bucketCounts[bucket] = c
                    if (c > bestBucketCount) {
                        bestBucketCount = c
                        bestBucket = bucket
                    }
                }
            }
        }
        if (shellCount < 12) return src

        val modeR = ((bestBucket shr 10) and 0x1f) shl 3
        val modeG = ((bestBucket shr 5) and 0x1f) shl 3
        val modeB = (bestBucket and 0x1f) shl 3

        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        var matchShell = 0
        for (i in 0 until shellCount) {
            val p = pixels[shellIndices[i]]
            val r = (p shr 16) and 0xff
            val g = (p shr 8) and 0xff
            val b = p and 0xff
            val dr = r - modeR
            val dg = g - modeG
            val db = b - modeB
            if (dr * dr + dg * dg + db * db <= 42 * 42) {
                sumR += r; sumG += g; sumB += b
                matchShell++
            }
        }
        if (matchShell.toFloat() / shellCount.toFloat() < 0.48f) return src

        val bgR = (sumR / matchShell).toInt()
        val bgG = (sumG / matchShell).toInt()
        val bgB = (sumB / matchShell).toInt()
        val bgLum = (0.2126f * bgR + 0.7152f * bgG + 0.0722f * bgB) / 255f

        // Verify there is a meaningful contrasting symbol inside the plate
        var contrastCount = 0
        for (i in 0 until n) {
            val p = pixels[i]
            if (((p ushr 24) and 0xff) <= 64) continue
            val r = (p shr 16) and 0xff
            val g = (p shr 8) and 0xff
            val b = p and 0xff
            val dr = r - bgR
            val dg = g - bgG
            val db = b - bgB
            val lum = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
            if (dr * dr + dg * dg + db * db > 50 * 50 || abs(lum - bgLum) > 0.16f) {
                contrastCount++
            }
        }
        val contrastRatio = contrastCount.toFloat() / opaqueCount.toFloat()
        if (contrastRatio < 0.012f || contrastRatio > 0.86f) return src

        // Border-seeded BFS flood fill removing background plate pixels
        val isBg = BooleanArray(n)
        val queue = IntArray(n)
        var head = 0
        var tail = 0

        fun tryEnqueue(idx: Int) {
            if (!isBg[idx]) {
                isBg[idx] = true
                queue[tail++] = idx
            }
        }

        // Seed from bitmap perimeter + transparent pixels + shell pixels matching plate color
        for (i in 0 until n) {
            val p = pixels[i]
            if (((p ushr 24) and 0xff) <= 32) {
                tryEnqueue(i)
            }
        }
        for (i in 0 until shellCount) {
            val idx = shellIndices[i]
            val p = pixels[idx]
            val r = (p shr 16) and 0xff
            val g = (p shr 8) and 0xff
            val b = p and 0xff
            val dr = r - bgR
            val dg = g - bgG
            val db = b - bgB
            if (dr * dr + dg * dg + db * db <= 52 * 52) {
                tryEnqueue(idx)
            }
        }

        val strictDistSq = 46 * 46
        val gradDistSq = 72 * 72
        val stepDistSq = 20 * 20

        while (head < tail) {
            val curr = queue[head++]
            val cx = curr % w
            val cy = curr / w
            val cp = pixels[curr]
            val cOpaque = ((cp ushr 24) and 0xff) > 32
            val cr = (cp shr 16) and 0xff
            val cg = (cp shr 8) and 0xff
            val cb = cp and 0xff

            fun visitNeighbor(nIdx: Int) {
                if (isBg[nIdx]) return
                val np = pixels[nIdx]
                val na = (np ushr 24) and 0xff
                if (na <= 32) {
                    tryEnqueue(nIdx)
                    return
                }
                val nr = (np shr 16) and 0xff
                val ng = (np shr 8) and 0xff
                val nb = np and 0xff
                val drBg = nr - bgR
                val dgBg = ng - bgG
                val dbBg = nb - bgB
                val dBgSq = drBg * drBg + dgBg * dgBg + dbBg * dbBg
                if (dBgSq <= strictDistSq) {
                    tryEnqueue(nIdx)
                } else if (cOpaque && dBgSq <= gradDistSq) {
                    val drStep = nr - cr
                    val dgStep = ng - cg
                    val dbStep = nb - cb
                    if (drStep * drStep + dgStep * dgStep + dbStep * dbStep <= stepDistSq) {
                        tryEnqueue(nIdx)
                    }
                }
            }

            if (cx > 0) visitNeighbor(curr - 1)
            if (cx < w - 1) visitNeighbor(curr + 1)
            if (cy > 0) visitNeighbor(curr - w)
            if (cy < h - 1) visitNeighbor(curr + w)
        }

        var remainingOpaque = 0
        for (i in 0 until n) {
            if (!isBg[i] && ((pixels[i] ushr 24) and 0xff) > 48) remainingOpaque++
        }
        if (remainingOpaque < (n * 0.005f).toInt().coerceAtLeast(8)) return src
        // Ensure we actually stripped a significant background plate
        val strippedFraction = (opaqueCount - remainingOpaque).toFloat() / opaqueCount.toFloat()
        if (strippedFraction < 0.12f) return src

        val outPixels = IntArray(n)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                val idx = row + x
                if (isBg[idx]) {
                    outPixels[idx] = 0
                } else {
                    val p = pixels[idx]
                    val a = (p ushr 24) and 0xff
                    val touchesBg = (x > 0 && isBg[idx - 1]) || (x < w - 1 && isBg[idx + 1]) ||
                        (y > 0 && isBg[idx - w]) || (y < h - 1 && isBg[idx + w])
                    if (touchesBg && a > 0) {
                        val r = (p shr 16) and 0xff
                        val g = (p shr 8) and 0xff
                        val b = p and 0xff
                        val dist = sqrt(((r - bgR) * (r - bgR) + (g - bgG) * (g - bgG) + (b - bgB) * (b - bgB)).toFloat())
                        val feather = ((dist - 36f) / 38f).coerceIn(0f, 1f)
                        val newA = (a * feather).toInt().coerceIn(0, 255)
                        outPixels[idx] = (newA shl 24) or (p and 0x00ffffff)
                    } else {
                        outPixels[idx] = p
                    }
                }
            }
        }

        val out = createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(outPixels, 0, w, 0, 0, w, h)
        src.recycle()
        return out
    }

    /**
     * Converts a normalized [OUTLINE_GRID_SIZE]×[OUTLINE_GRID_SIZE] foreground bitmap into a
     * crisp, anti-aliased thin line-art outline matching minimalist line icon packs.
     * Consumes (recycles) [fg].
     */
    private fun renderOutlineCore(fg: Bitmap, sizePx: Int, tintArgb: Int): Bitmap {
        val targetSize = sizePx.coerceAtLeast(1)
        val w = fg.width
        val h = fg.height
        val n = w * h
        val pixels = IntArray(n)
        fg.getPixels(pixels, 0, w, 0, 0, w, h)

        var opaqueCount = 0
        var boundaryCount = 0
        var minLum = 1f
        var maxLum = 0f
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                val p = pixels[row + x]
                val a = (p ushr 24) and 0xff
                if (a > 48) {
                    opaqueCount++
                    val isEdge = x == 0 || y == 0 || x == w - 1 || y == h - 1 ||
                        ((pixels[row + x - 1] ushr 24) and 0xff) <= 48 ||
                        ((pixels[row + x + 1] ushr 24) and 0xff) <= 48 ||
                        ((pixels[row - w + x] ushr 24) and 0xff) <= 48 ||
                        ((pixels[row + w + x] ushr 24) and 0xff) <= 48
                    if (isEdge) boundaryCount++
                    if (a > 128) {
                        val r = (p shr 16) and 0xff
                        val g = (p shr 8) and 0xff
                        val b = p and 0xff
                        val lum = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
                        if (lum < minLum) minLum = lum
                        if (lum > maxLum) maxLum = lum
                    }
                }
            }
        }

        val tintRGB = tintArgb and 0x00ffffff
        val opaqueRatio = opaqueCount.toFloat() / n.toFloat()
        val edgeToFill = if (opaqueCount > 0) boundaryCount.toFloat() / opaqueCount.toFloat() else 0f

        // If the extracted foreground is ALREADY thin line-art (e.g. "+ |" or thin vector glyph),
        // tint it directly instead of double-outlining thin strokes!
        if (opaqueCount > 0 && edgeToFill >= 0.50f && opaqueRatio <= 0.28f) {
            val outPixels = IntArray(n)
            for (i in 0 until n) {
                val a = (pixels[i] ushr 24) and 0xff
                if (a > 8) {
                    val boosted = ((a / 255f).pow(0.75f) * 255f).toInt().coerceIn(0, 255)
                    outPixels[i] = (boosted shl 24) or tintRGB
                }
            }
            fg.recycle()
            return finishOutlineBitmap(outPixels, w, h, targetSize)
        }

        // If the icon remained a dense full-bleed square (e.g., a complex photo/gradient with no plate),
        // round its corners slightly inside the padded grid so its outer outline forms a clean rounded frame.
        if (opaqueRatio > 0.72f) {
            val rounded = createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(rounded)
            val inset = w * 0.08f
            val rect = android.graphics.RectF(inset, inset, w - inset, h - inset)
            val radius = (w - inset * 2f) * 0.18f
            val path = android.graphics.Path().apply {
                addRoundRect(rect, radius, radius, android.graphics.Path.Direction.CW)
            }
            canvas.clipPath(path)
            canvas.drawBitmap(fg, 0f, 0f, null)
            rounded.getPixels(pixels, 0, w, 0, 0, w, h)
            rounded.recycle()
        }
        fg.recycle()

        val alphaField = FloatArray(n)
        val lumField = FloatArray(n)
        for (i in 0 until n) {
            val p = pixels[i]
            val a = ((p ushr 24) and 0xff) / 255f
            alphaField[i] = a
            val r = (p shr 16) and 0xff
            val g = (p shr 8) and 0xff
            val b = p and 0xff
            lumField[i] = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
        }

        // 3×3 Gaussian smooth to remove jagged raster aliasing before edge extraction
        val alphaSmooth = FloatArray(n)
        val lumSmooth = FloatArray(n)
        for (y in 1 until h - 1) {
            val row = y * w
            val rowUp = row - w
            val rowDn = row + w
            for (x in 1 until w - 1) {
                val i = row + x
                alphaSmooth[i] = (
                    alphaField[rowUp + x - 1] + 2f * alphaField[rowUp + x] + alphaField[rowUp + x + 1] +
                    2f * alphaField[i - 1] + 4f * alphaField[i] + 2f * alphaField[i + 1] +
                    alphaField[rowDn + x - 1] + 2f * alphaField[rowDn + x] + alphaField[rowDn + x + 1]
                ) / 16f
                lumSmooth[i] = (
                    lumField[rowUp + x - 1] + 2f * lumField[rowUp + x] + lumField[rowUp + x + 1] +
                    2f * lumField[i - 1] + 4f * lumField[i] + 2f * lumField[i + 1] +
                    lumField[rowDn + x - 1] + 2f * lumField[rowDn + x] + lumField[rowDn + x + 1]
                ) / 16f
            }
        }

        val hasInternalDetail = (maxLum - minLum) > 0.24f
        val outPixels = IntArray(n)

        for (y in 1 until h - 1) {
            val row = y * w
            val rowUp = row - w
            val rowDn = row + w
            for (x in 1 until w - 1) {
                val i = row + x
                val aTL = alphaSmooth[rowUp + x - 1]
                val aTC = alphaSmooth[rowUp + x]
                val aTR = alphaSmooth[rowUp + x + 1]
                val aML = alphaSmooth[i - 1]
                val aMR = alphaSmooth[i + 1]
                val aBL = alphaSmooth[rowDn + x - 1]
                val aBC = alphaSmooth[rowDn + x]
                val aBR = alphaSmooth[rowDn + x + 1]

                val gxA = (-aTL + aTR) + 2f * (-aML + aMR) + (-aBL + aBR)
                val gyA = (-aTL - 2f * aTC - aTR) + (aBL + 2f * aBC + aBR)
                val gradA = hypot(gxA, gyA) * 0.28f

                var gradL = 0f
                if (hasInternalDetail &&
                    aTL > 0.65f && aTC > 0.65f && aTR > 0.65f &&
                    aML > 0.65f && alphaSmooth[i] > 0.65f && aMR > 0.65f &&
                    aBL > 0.65f && aBC > 0.65f && aBR > 0.65f
                ) {
                    val lTL = lumSmooth[rowUp + x - 1]
                    val lTC = lumSmooth[rowUp + x]
                    val lTR = lumSmooth[rowUp + x + 1]
                    val lML = lumSmooth[i - 1]
                    val lMR = lumSmooth[i + 1]
                    val lBL = lumSmooth[rowDn + x - 1]
                    val lBC = lumSmooth[rowDn + x]
                    val lBR = lumSmooth[rowDn + x + 1]
                    val gxL = (-lTL + lTR) + 2f * (-lML + lMR) + (-lBL + lBR)
                    val gyL = (-lTL - 2f * lTC - lTR) + (lBL + 2f * lBC + lBR)
                    gradL = hypot(gxL, gyL) * 0.26f
                }

                val edge = maxOf(gradA * 1.15f, gradL * 0.85f)
                val t = ((edge - 0.14f) / 0.30f).coerceIn(0f, 1f)
                val smooth = t * t * (3f - 2f * t)
                val outA = (smooth * 255f).toInt().coerceIn(0, 255)
                outPixels[i] = if (outA > 0) (outA shl 24) or tintRGB else 0
            }
        }

        return finishOutlineBitmap(outPixels, w, h, targetSize)
    }

    private fun finishOutlineBitmap(outPixels: IntArray, w: Int, h: Int, targetSize: Int): Bitmap {
        val gridBmp = createBitmap(w, h, Bitmap.Config.ARGB_8888)
        gridBmp.setPixels(outPixels, 0, w, 0, 0, w, h)
        if (w == targetSize && h == targetSize) return gridBmp
        val scaled = createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        Canvas(scaled).drawBitmap(
            gridBmp,
            android.graphics.Rect(0, 0, w, h),
            android.graphics.Rect(0, 0, targetSize, targetSize),
            paint
        )
        gridBmp.recycle()
        return scaled
    }

    private fun invertToFilledTile(silhouette: Bitmap, sizePx: Int, tintArgb: Int, bgArgb: Int, iconShapeId: Int): Bitmap {
        val size = sizePx.coerceAtLeast(1)
        val glyphSize = (size * FILLED_GLYPH_SCALE).toInt().coerceAtLeast(1)
        val glyph = if (silhouette.width != glyphSize || silhouette.height != glyphSize) {
            val s = silhouette.scale(glyphSize, glyphSize, true)
            if (s !== silhouette) silhouette.recycle()
            s
        } else silhouette

        val tile = createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(tile)
        canvas.drawColor(tintArgb)
        val left = (size - glyphSize) / 2f
        val top = (size - glyphSize) / 2f
        val paint = Paint().apply {
            isAntiAlias = true
            isFilterBitmap = true
            colorFilter = PorterDuffColorFilter(bgArgb, PorterDuff.Mode.SRC_IN)
        }
        canvas.drawBitmap(glyph, left, top, paint)
        glyph.recycle()
        return clipBitmapToIconShape(tile, iconShapeId)
    }

    private fun isBackgroundPresent(adaptive: AdaptiveIconDrawable): Boolean {
        val bg = adaptive.background ?: return false
        val probeSize = 16
        val probe = createBitmap(probeSize, probeSize, Bitmap.Config.ARGB_8888)
        bg.setBounds(0, 0, probeSize, probeSize)
        bg.draw(Canvas(probe))
        val coverage = alphaCoverage(probe)
        probe.recycle()
        return coverage > BG_PRESENT_COVERAGE_THRESHOLD
    }

    private const val BG_PRESENT_COVERAGE_THRESHOLD = 0.05f

    private const val LUM_CUTOUT_PERCENTILE = 0.55f

    private fun alphaCoverage(bmp: Bitmap): Float {
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        var opaque = 0
        var total = 0
        val step = 4
        var y = 0
        while (y < h) {
            var x = 0
            val rowBase = y * w
            while (x < w) {
                if ((pixels[rowBase + x] ushr 24) and 0xff > 64) opaque++
                total++
                x += step
            }
            y += step
        }
        return if (total == 0) 0f else opaque.toFloat() / total
    }

    private fun renderLuminanceSilhouette(srcBitmap: Bitmap, sizePx: Int, tintArgb: Int): Bitmap {
        val size = sizePx.coerceAtLeast(1)
        val scaled = if (srcBitmap.width != size || srcBitmap.height != size) {
            srcBitmap.scale(size, size, true)
        } else srcBitmap

        val pixels = IntArray(size * size)
        scaled.getPixels(pixels, 0, size, 0, 0, size, size)

        var minLum = 1f
        var maxLum = 0f
        var borderLumSum = 0f
        var borderCount = 0
        for (y in 0 until size) {
            val row = y * size
            val onEdgeY = y <= 1 || y >= size - 2
            for (x in 0 until size) {
                val p = pixels[row + x]
                if ((p ushr 24) and 0xff > 64) {
                    val r = (p shr 16) and 0xff
                    val g = (p shr 8) and 0xff
                    val b = p and 0xff
                    val lum = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
                    if (lum < minLum) minLum = lum
                    if (lum > maxLum) maxLum = lum
                    if (onEdgeY || x <= 1 || x >= size - 2) {
                        borderLumSum += lum
                        borderCount++
                    }
                }
            }
        }
        val midLum = (minLum + maxLum) * 0.5f
        val borderLum = if (borderCount > 0) borderLumSum / borderCount else maxLum
        // Determine whether the outer background is darker than the inner logo (e.g. colored tile + white logo)
        val keepBrightForeground = borderLum < midLum
        val threshold = minLum + (maxLum - minLum) * if (keepBrightForeground) LUM_CUTOUT_PERCENTILE else (1f - LUM_CUTOUT_PERCENTILE)
        val tintRGB = tintArgb and 0x00ffffff
        val opaqueTint = (255 shl 24) or tintRGB

        for (i in pixels.indices) {
            val p = pixels[i]
            val a = (p ushr 24) and 0xff
            if (a < 64) {
                pixels[i] = 0
                continue
            }
            val r = (p shr 16) and 0xff
            val g = (p shr 8) and 0xff
            val b = p and 0xff
            val lum = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
            val isForeground = if (keepBrightForeground) lum >= threshold else lum <= threshold
            pixels[i] = if (isForeground) opaqueTint else 0
        }

        val out = createBitmap(size, size, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, size, 0, 0, size, size)
        if (scaled !== srcBitmap) scaled.recycle()
        return normalizeBitmap(out, size)
    }

    private fun clipBitmapToIconShape(src: Bitmap, iconShapeId: Int): Bitmap {
        if (iconShapeId < 0 || iconShapeId == 2) return src
        val w = src.width
        val h = src.height
        val result = createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val path = android.graphics.Path()
        val rect = android.graphics.RectF(0f, 0f, w.toFloat(), h.toFloat())
        when (iconShapeId) {
            0 -> path.addOval(rect, android.graphics.Path.Direction.CW)
            1 -> {
                val r = w * 0.10f
                path.addRoundRect(rect, r, r, android.graphics.Path.Direction.CW)
            }
        }
        canvas.clipPath(path)
        canvas.drawBitmap(src, 0f, 0f, null)
        src.recycle()
        return result
    }

    private fun isEffectivelyMonochrome(src: Bitmap): Boolean {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        val seen = HashSet<Int>(8)
        val step = 4
        var y = 0
        while (y < h) {
            var x = 0
            val rowBase = y * w
            while (x < w) {
                val p = pixels[rowBase + x]
                if ((p ushr 24) and 0xff > 64) {
                    val r = (p shr 20) and 0xf
                    val g = (p shr 12) and 0xf
                    val b = (p shr 4) and 0xf
                    seen.add((r shl 8) or (g shl 4) or b)
                    if (seen.size > 3) return false
                }
                x += step
            }
            y += step
        }
        return true
    }

    private fun renderMinimalSilhouette(drawable: Drawable, sizePx: Int, tintArgb: Int): Bitmap {
        val tinted = drawable.mutate()
        tinted.setTint(tintArgb)
        tinted.setTintMode(PorterDuff.Mode.SRC_IN)
        return renderDrawableNormalized(tinted, sizePx)
    }

    private fun renderMinimalSilhouetteFromBitmap(src: Bitmap, sizePx: Int, tintArgb: Int): Bitmap {
        val tinted = createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val paint = Paint().apply {
            isAntiAlias = true
            isFilterBitmap = true
            colorFilter = android.graphics.PorterDuffColorFilter(tintArgb, PorterDuff.Mode.SRC_IN)
        }
        Canvas(tinted).drawBitmap(src, 0f, 0f, paint)
        return normalizeBitmap(tinted, sizePx.coerceAtLeast(1))
    }

    private fun renderDrawableNormalized(drawable: Drawable, sizePx: Int): Bitmap {
        val size = sizePx.coerceAtLeast(1)
        val rawSize = size * 2 // oversample for sharp scale-down
        val raw = createBitmap(rawSize, rawSize, Bitmap.Config.ARGB_8888)
        val rawCanvas = Canvas(raw)
        drawable.setBounds(0, 0, rawSize, rawSize)
        drawable.draw(rawCanvas)
        return normalizeBitmap(raw, size)
    }

    private fun normalizeBitmap(src: Bitmap, size: Int, padding: Float = 0.04f): Bitmap {
        val srcW = src.width
        val srcH = src.height
        val pixels = IntArray(srcW * srcH)
        src.getPixels(pixels, 0, srcW, 0, 0, srcW, srcH)
        var minX = srcW
        var minY = srcH
        var maxX = -1
        var maxY = -1
        for (y in 0 until srcH) {
            val rowBase = y * srcW
            for (x in 0 until srcW) {
                val a = (pixels[rowBase + x] ushr 24) and 0xff
                if (a > 16) {
                    if (x < minX) minX = x
                    if (y < minY) minY = y
                    if (x > maxX) maxX = x
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < 0) {
            src.recycle()
            return createBitmap(size, size, Bitmap.Config.ARGB_8888)
        }
        val w = maxX - minX + 1
        val h = maxY - minY + 1
        val targetMax = size * (1f - 2f * padding)
        val scale = targetMax / maxOf(w, h)
        val scaledW = (w * scale).toInt().coerceAtLeast(1)
        val scaledH = (h * scale).toInt().coerceAtLeast(1)

        val cropped = Bitmap.createBitmap(src, minX, minY, w, h)
        src.recycle()
        val scaled = if (scaledW != w || scaledH != h) {
            val s = cropped.scale(scaledW, scaledH, true)
            if (s !== cropped) cropped.recycle()
            s
        } else cropped

        val result = createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val resultCanvas = Canvas(result)
        val left = (size - scaledW) / 2f
        val top = (size - scaledH) / 2f
        resultCanvas.drawBitmap(scaled, left, top, null)
        scaled.recycle()
        return result
    }

    private fun extractMonochromeFromManifest(
        context: Context,
        packageName: String,
        activityClass: String = ""
    ): Drawable? {
        return try {
            val pm = context.packageManager
            val appInfo = pm.getApplicationInfo(packageName, 0)
            val res = pm.getResourcesForApplication(appInfo)

            val candidates = mutableListOf<Int>()
            if (activityClass.isNotEmpty()) {
                try {
                    val activityInfo = pm.getActivityInfo(android.content.ComponentName(packageName, activityClass), 0)
                    if (activityInfo.icon != 0) candidates += activityInfo.icon
                } catch (_: Exception) {}
            }
            if (appInfo.icon != 0) candidates += appInfo.icon

            try {
                val field = appInfo.javaClass.getField("roundIconResource")
                val roundRes = field.getInt(appInfo)
                if (roundRes != 0) candidates += roundRes
            } catch (_: Throwable) {}

            if (candidates.isEmpty()) return null

            val androidNs = "http://schemas.android.com/apk/res/android"
            for (iconRes in candidates.distinct()) {
                var drawableRes = 0
                val parser: XmlResourceParser = try { res.getXml(iconRes) } catch (_: Exception) { continue }
                try {
                    var event = parser.eventType
                    while (event != XmlPullParser.END_DOCUMENT) {
                        if (event == XmlPullParser.START_TAG && parser.name == "monochrome") {
                            drawableRes = parser.getAttributeResourceValue(androidNs, "drawable", 0)
                            break
                        }
                        event = parser.next()
                    }
                } finally {
                    parser.close()
                }
                if (drawableRes != 0) {
                    return ResourcesCompat.getDrawable(res, drawableRes, null)
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private const val ADAPTIVE_LAYER_RATIO = 108f / 72f

    private fun cropToSafeArea(layerBitmap: Bitmap, sizePx: Int): Bitmap {
        val layerSize = layerBitmap.width
        val offset = (layerSize - sizePx) / 2
        val result = createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        Canvas(result).drawBitmap(layerBitmap, -offset.toFloat(), -offset.toFloat(), null)
        layerBitmap.recycle()
        return result
    }

    private fun renderMonochromeBaked(drawable: Drawable, sizePx: Int, tintArgb: Int): Bitmap {
        val size = sizePx.coerceAtLeast(1)
        val layerSize = (size * ADAPTIVE_LAYER_RATIO).toInt()

        val tinted = drawable.mutate()
        tinted.setTint(tintArgb)
        tinted.setTintMode(PorterDuff.Mode.SRC_IN)

        val layerBitmap = createBitmap(layerSize, layerSize, Bitmap.Config.ARGB_8888)
        tinted.setBounds(0, 0, layerSize, layerSize)
        tinted.draw(Canvas(layerBitmap))
        return cropToSafeArea(layerBitmap, size)
    }

    private fun bakeMatrixTint(srcBitmap: Bitmap, tintArgb: Int, sizePx: Int): Bitmap {
        val size = sizePx.coerceAtLeast(1)
        val filter = tintFilterCache.getOrPut(tintArgb) {
            val tintColor = androidx.compose.ui.graphics.Color(tintArgb)
            val composeMatrix = buildTintColorMatrix(tintColor)
            ColorMatrixColorFilter(android.graphics.ColorMatrix(composeMatrix.values))
        }
        val paint = Paint().apply {
            isAntiAlias = true
            isFilterBitmap = true
            colorFilter = filter
        }
        val result = createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val srcRect = android.graphics.Rect(0, 0, srcBitmap.width, srcBitmap.height)
        val dstRect = android.graphics.Rect(0, 0, size, size)
        canvas.drawBitmap(srcBitmap, srcRect, dstRect, paint)
        return result
    }

    @Suppress("NewApi")
    private fun renderAdaptiveIcon(icon: AdaptiveIconDrawable, sizePx: Int): Bitmap {
        val size = sizePx.coerceAtLeast(1)
        val layerSize = (size * ADAPTIVE_LAYER_RATIO).toInt()

        val layerBitmap = createBitmap(layerSize, layerSize, Bitmap.Config.ARGB_8888)
        val layerCanvas = Canvas(layerBitmap)

        icon.background?.let { bg ->
            bg.setBounds(0, 0, layerSize, layerSize)
            bg.draw(layerCanvas)
        }
        icon.foreground?.let { fg ->
            fg.setBounds(0, 0, layerSize, layerSize)
            fg.draw(layerCanvas)
        }
        return cropToSafeArea(layerBitmap, size)
    }

    private const val SHORTCUT_ICON_DIR = "shortcut_icons"

    private fun shortcutIconFileName(packageName: String, shortcutId: String): String {
        val raw = "${packageName}_${shortcutId}"
        return raw.replace(Regex("[^a-zA-Z0-9._\\-]"), "_") + ".png"
    }

    fun savePinnedShortcutIcon(context: Context, packageName: String, shortcutId: String, drawable: Drawable) {
        try {
            val bitmap = drawableToShortcutBitmap(drawable, 128)
            val dir = java.io.File(context.filesDir, SHORTCUT_ICON_DIR).also { it.mkdirs() }
            val file = java.io.File(dir, shortcutIconFileName(packageName, shortcutId))
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } catch (e: Exception) {
            Log.w(TAG, "Could not save shortcut icon for $packageName/$shortcutId", e)
        }
    }

    fun deleteShortcutIconsForPackage(context: Context, packageName: String) {
        try {
            val dir = java.io.File(context.filesDir, SHORTCUT_ICON_DIR)
            if (!dir.exists()) return
            val sanitizedPrefix = packageName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_") + "_"
            dir.listFiles()?.forEach { file ->
                if (file.name.startsWith(sanitizedPrefix)) {
                    file.delete()
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not clean shortcut icons for $packageName", e)
        }
    }

    private fun loadPinnedShortcutIcon(context: Context, packageName: String, shortcutId: String, sizePx: Int): Bitmap? {
        return try {
            val file = java.io.File(context.filesDir, "$SHORTCUT_ICON_DIR/${shortcutIconFileName(packageName, shortcutId)}")
            if (!file.exists()) return null
            val raw = android.graphics.BitmapFactory.decodeFile(file.absolutePath) ?: return null
            if (raw.width == sizePx && raw.height == sizePx) raw
            else raw.scale(sizePx, sizePx, true)
        } catch (_: Exception) {
            null
        }
    }

    private fun drawableToShortcutBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        return if (drawable is AdaptiveIconDrawable) {
            renderAdaptiveIcon(drawable, sizePx)
        } else {
            drawableToBitmap(drawable, sizePx)
        }
    }

    fun getShortcutIconBitmap(
        context: Context,
        packageName: String,
        shortcutId: String,
        userHandle: UserHandle?,
        sizePx: Int
    ): Bitmap? {
        if (sizePx <= 0) return null

        val cacheKey = "shortcut:$packageName:$shortcutId:${userHandle}:$sizePx"
        bitmapCache.get(cacheKey)?.let { return it }

        val systemBitmap = try {
            val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
            if (launcherApps != null && launcherApps.hasShortcutHostPermission()) {
                val profile = userHandle ?: android.os.Process.myUserHandle()
                val query = LauncherApps.ShortcutQuery().apply {
                    setPackage(packageName)
                    setShortcutIds(listOf(shortcutId))
                    setQueryFlags(
                        LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                        LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC
                    )
                }
                val shortcuts = launcherApps.getShortcuts(query, profile)
                val shortcut = shortcuts?.firstOrNull()
                if (shortcut != null) {
                    val density = context.resources.displayMetrics.densityDpi
                    val drawable = launcherApps.getShortcutIconDrawable(shortcut, density)
                    if (drawable != null) drawableToShortcutBitmap(drawable, sizePx) else null
                } else null
            } else null
        } catch (e: Exception) {
            Log.w(TAG, "Shortcut icon query failed for $packageName/$shortcutId", e)
            null
        }

        val result = systemBitmap
            ?: loadPinnedShortcutIcon(context, packageName, shortcutId, sizePx)

        if (result != null) bitmapCache.put(cacheKey, result)
        return result
    }

    fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        val bitmap = createBitmap(
            sizePx.coerceAtLeast(1),
            sizePx.coerceAtLeast(1),
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    fun generateIconCodes(labels: List<String>): Map<String, String> {
        val result = mutableMapOf<String, String>()
        val usedCodes = mutableSetOf<String>()
        
        for (label in labels) {
            val code = generateCodeForLabel(label, usedCodes)
            result[label] = code
            usedCodes.add(code)
        }
        
        return result
    }
    
    fun generateCodeForLabel(label: String, usedCodes: Set<String> = emptySet()): String {
        val trimmed = label.trim()
        if (trimmed.isEmpty()) return ""
        
        val letters = trimmed.filter { it.isLetter() }

        if (letters.length == 1) {
            return letters[0].uppercaseChar().toString()
        }
        
        val firstLetter = trimmed.firstOrNull { it.isLetter() }?.uppercaseChar() ?: 'X'
        val secondLetter = findSecondLetter(trimmed)?.lowercaseChar()

        if (secondLetter == null) {
            return firstLetter.toString()
        }
        
        val baseCode = "$firstLetter$secondLetter"

        if (usedCodes.contains(baseCode)) {
            return resolveConflict(baseCode, trimmed, usedCodes)
        }
        
        return baseCode
    }
    
    private fun findSecondLetter(text: String): Char? {
        var foundFirstLetter = false

        for (i in text.indices) {
            if (text[i].isLetter()) {
                if (!foundFirstLetter) {
                    foundFirstLetter = true
                }
            } else if (foundFirstLetter) {
                for (j in i until text.length) {
                    if (text[j].isLetter()) {
                        return text[j]
                    }
                }
                break
            }
        }
        
        if (foundFirstLetter) {
            for (i in 1 until text.length) {
                if (text[i].isLetter()) {
                    return text[i]
                }
            }
        }
        
        return null
    }
    
    private fun resolveConflict(baseCode: String, text: String, usedCodes: Set<String>): String {
        val firstLetter = baseCode[0].uppercaseChar()
        val letters = text.filter { it.isLetter() }
        
        if (letters.length >= 2) {
            if (letters.length >= 3) {
                val candidate = "${firstLetter}${letters[2].lowercaseChar()}"
                if (!usedCodes.contains(candidate)) {
                    return candidate
                }
            }
            
            if (letters.length >= 4) {
                val candidate = "${firstLetter}${letters[3].lowercaseChar()}"
                if (!usedCodes.contains(candidate)) {
                    return candidate
                }
            }
            
            if (letters.length >= 3) {
                val candidate = "${letters[1].uppercaseChar()}${letters[2].lowercaseChar()}"
                if (!usedCodes.contains(candidate)) {
                    return candidate
                }
            }
            
            if (letters.length >= 5) {
                val candidate = "${firstLetter}${letters[4].lowercaseChar()}"
                if (!usedCodes.contains(candidate)) {
                    return candidate
                }
            }
        }
        
        var counter = 1
        while (true) {
            val candidate = "${firstLetter}${counter}"
            if (!usedCodes.contains(candidate)) {
                return candidate
            }
            counter++
            if (counter > 99) break
        }
        
        return baseCode
    }
}
