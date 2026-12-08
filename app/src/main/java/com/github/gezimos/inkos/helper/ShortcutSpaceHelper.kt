package com.github.gezimos.inkos.helper

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import android.os.Process
import android.util.Log
import android.util.LruCache
import androidx.core.graphics.scale
import com.github.gezimos.common.showShortToast
import com.github.gezimos.inkos.MainViewModel
import com.github.gezimos.inkos.data.AppListItem
import com.github.gezimos.inkos.data.ShortcutSpaceConfig
import com.github.gezimos.inkos.data.ShortcutSpaceItem
import com.github.gezimos.inkos.data.ShortcutSpaceItemKind
import java.io.File
import java.util.UUID

data class ShortcutCreatorInfo(
    val packageName: String,
    val activityClass: String,
    val label: String,
    val appLabel: String
)

object ShortcutSpaceHelper {
    private const val TAG = "ShortcutSpaceHelper"
    private const val ICONS_DIR = "shortcut_space_icons"
    private const val MAX_SAVED_ICON_PX = 256

    private val bitmapCache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(
        maxOf(
            (Runtime.getRuntime().maxMemory() / 1024 / 16).toInt(),
            30 * 128 * 128 * 4 / 1024
        )
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    fun clearCache() {
        bitmapCache.evictAll()
    }

    private fun iconsDir(context: Context): File {
        return File(context.filesDir, ICONS_DIR).apply { if (!exists()) mkdirs() }
    }

    fun saveCustomImageFromUri(context: Context, itemId: String, uri: Uri): String? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight)
            var sampleSize = 1
            while (maxDim / sampleSize > MAX_SAVED_ICON_PX * 2) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val saved = saveCustomBitmap(context, itemId, decoded)
            decoded.recycle()
            saved
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save custom image from URI", e)
            null
        }
    }

    fun saveCustomBitmap(context: Context, itemId: String, bitmap: Bitmap): String? {
        if (bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) return null
        return try {
            val scaled = scaleDownKeepingAspect(bitmap, MAX_SAVED_ICON_PX)
            val safeId = itemId.replace(Regex("[^a-zA-Z0-9._\\-]"), "_")
            val file = File(iconsDir(context), "${safeId}_${System.currentTimeMillis()}.png")
            file.outputStream().use { out ->
                scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            if (scaled !== bitmap) scaled.recycle()
            file.absolutePath
        } catch (e: Exception) {
            Log.e(TAG, "Failed to save custom bitmap", e)
            null
        }
    }

    fun deleteCustomImage(path: String?) {
        if (path.isNullOrBlank()) return
        try {
            val file = File(path)
            if (file.exists() && file.parentFile?.name == ICONS_DIR) {
                file.delete()
            }
        } catch (_: Exception) {}
    }

    fun cleanupSpaceImages(config: ShortcutSpaceConfig?) {
        config?.items?.forEach { item ->
            deleteCustomImage(item.customImagePath)
        }
    }

    private fun scaleDownKeepingAspect(src: Bitmap, maxDim: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= maxDim && h <= maxDim) return src
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return src.scale(targetW, targetH, true)
    }

    fun buildItemIconCacheKey(
        item: ShortcutSpaceItem,
        spaceConfig: ShortcutSpaceConfig,
        sizePx: Int
    ): String {
        val effectivePack = item.customIconPackPackage.ifBlank { spaceConfig.iconPackPackage }
        return buildString {
            append(item.id).append('|')
            append(item.kind.name).append('|')
            append(item.packageName).append('|')
            append(item.activityClass).append('|')
            append(item.shortcutId.orEmpty()).append('|')
            append(effectivePack).append('|')
            append(item.customIconDrawableName).append('|')
            append(item.customImagePath).append('|')
            append(sizePx)
        }
    }

    fun getCachedItemIconBitmap(
        item: ShortcutSpaceItem,
        spaceConfig: ShortcutSpaceConfig,
        sizePx: Int
    ): Bitmap? {
        if (sizePx <= 0) return null
        val cacheKey = buildItemIconCacheKey(item, spaceConfig, sizePx)
        val cached = bitmapCache.get(cacheKey) ?: return null
        if (cached.isRecycled) {
            bitmapCache.remove(cacheKey)
            return null
        }
        return cached
    }

    fun loadItemIconBitmap(
        context: Context,
        item: ShortcutSpaceItem,
        spaceConfig: ShortcutSpaceConfig,
        sizePx: Int
    ): Bitmap? {
        if (sizePx <= 0) return null
        val effectivePack = item.customIconPackPackage.ifBlank { spaceConfig.iconPackPackage }
        val cacheKey = buildItemIconCacheKey(item, spaceConfig, sizePx)
        bitmapCache.get(cacheKey)?.let { cached ->
            if (!cached.isRecycled) return cached else bitmapCache.remove(cacheKey)
        }

        val resolved: Bitmap? = try {
            // 1. Custom user-picked image (or saved shortcut icon bitmap)
            if (item.customImagePath.isNotBlank()) {
                val file = File(item.customImagePath)
                if (file.exists()) {
                    BitmapFactory.decodeFile(file.absolutePath)?.let { raw ->
                        if (raw.width == sizePx && raw.height == sizePx) raw
                        else raw.scale(sizePx, sizePx, true).also { if (it !== raw) raw.recycle() }
                    }
                } else null
            } else null
        } catch (_: Exception) {
            null
        } ?: try {
            // 2. Explicit icon pack drawable chosen by user
            if (effectivePack.isNotBlank() && item.customIconDrawableName.isNotBlank()) {
                IconPackUtility.getDrawableByName(context, effectivePack, item.customIconDrawableName)
                    ?.let { IconUtility.drawableToBitmap(it, sizePx) }
            } else null
        } catch (_: Exception) {
            null
        } ?: try {
            // 3. Space or item icon pack auto-lookup by package/activity
            if (effectivePack.isNotBlank() && item.packageName.isNotBlank()) {
                val cls = item.activityClass.ifBlank {
                    context.packageManager.getLaunchIntentForPackage(item.packageName)?.component?.className.orEmpty()
                }
                IconPackUtility.getIconFromPack(context, effectivePack, item.packageName, cls)
                    ?.let { IconUtility.drawableToBitmap(it, sizePx) }
            } else null
        } catch (_: Exception) {
            null
        } ?: try {
            // 4. Default shortcut or app icon (with icon pack mask/fallback when an icon pack is active)
            val userHandle = if (item.userHandle.isNotBlank()) {
                getUserHandleFromString(context, item.userHandle)
            } else {
                Process.myUserHandle()
            }
            val rawFallback = when (item.kind) {
                ShortcutSpaceItemKind.APP -> {
                    IconUtility.getFullAppIconBitmap(
                        context = context,
                        packageName = item.packageName,
                        sizePx = sizePx,
                        activityClass = item.activityClass,
                        userHandle = userHandle
                    )
                }
                ShortcutSpaceItemKind.APP_SHORTCUT,
                ShortcutSpaceItemKind.PINNED_SHORTCUT -> {
                    if (!item.shortcutId.isNullOrBlank()) {
                        IconUtility.getShortcutIconBitmap(
                            context = context,
                            packageName = item.packageName,
                            shortcutId = item.shortcutId,
                            userHandle = userHandle,
                            sizePx = sizePx
                        )
                    } else {
                        null
                    } ?: IconUtility.getFullAppIconBitmap(
                        context = context,
                        packageName = item.packageName,
                        sizePx = sizePx,
                        activityClass = item.activityClass,
                        userHandle = userHandle
                    )
                }
                ShortcutSpaceItemKind.CUSTOM_INTENT_SHORTCUT -> {
                    if (item.packageName.isNotBlank()) {
                        IconUtility.getFullAppIconBitmap(
                            context = context,
                            packageName = item.packageName,
                            sizePx = sizePx
                        )
                    } else null
                }
            }
            if (effectivePack.isNotBlank() && rawFallback != null && IconPackUtility.hasIconPackMask(context, effectivePack)) {
                IconPackUtility.applyIconPackMask(
                    context = context,
                    iconPackPackage = effectivePack,
                    sourceBitmap = rawFallback,
                    sizePx = sizePx,
                    seedKey = item.packageName.ifBlank { item.id }
                ) ?: rawFallback
            } else {
                rawFallback
            }
        } catch (_: Exception) {
            null
        }

        if (resolved != null) {
            bitmapCache.put(cacheKey, resolved)
        }
        return resolved
    }

    fun getShortcutCreatorActivities(context: Context): List<ShortcutCreatorInfo> {
        return try {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_CREATE_SHORTCUT)
            val activities = pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            activities.mapNotNull { resolveInfo ->
                val activityInfo = resolveInfo.activityInfo ?: return@mapNotNull null
                if (!activityInfo.exported) return@mapNotNull null
                val label = try {
                    resolveInfo.loadLabel(pm).toString().trim()
                } catch (_: Exception) {
                    activityInfo.name
                }
                val appLabel = try {
                    pm.getApplicationLabel(activityInfo.applicationInfo).toString().trim()
                } catch (_: Exception) {
                    activityInfo.packageName
                }
                ShortcutCreatorInfo(
                    packageName = activityInfo.packageName,
                    activityClass = activityInfo.name,
                    label = label.ifBlank { appLabel },
                    appLabel = appLabel
                )
            }.sortedWith(compareBy({ it.appLabel.lowercase() }, { it.label.lowercase() }))
        } catch (e: Exception) {
            Log.e(TAG, "Failed to query ACTION_CREATE_SHORTCUT activities", e)
            emptyList()
        }
    }

    @Suppress("DEPRECATION")
    fun parseCreateShortcutResult(
        context: Context,
        data: Intent?,
        fallbackLabel: String,
        fallbackPackage: String
    ): ShortcutSpaceItem? {
        if (data == null) return null
        val shortcutIntent: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            data.getParcelableExtra(Intent.EXTRA_SHORTCUT_INTENT, Intent::class.java)
        } else {
            data.getParcelableExtra(Intent.EXTRA_SHORTCUT_INTENT)
        }
        if (shortcutIntent == null) return null

        val name = data.getStringExtra(Intent.EXTRA_SHORTCUT_NAME)?.trim().orEmpty()
            .ifBlank { fallbackLabel.ifBlank { "Shortcut" } }

        val targetPackage = shortcutIntent.`package`
            ?: shortcutIntent.component?.packageName
            ?: fallbackPackage

        val itemId = UUID.randomUUID().toString()
        var savedIconPath = ""

        val iconBitmap: Bitmap? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            data.getParcelableExtra(Intent.EXTRA_SHORTCUT_ICON, Bitmap::class.java)
        } else {
            data.getParcelableExtra(Intent.EXTRA_SHORTCUT_ICON)
        }

        if (iconBitmap != null) {
            savedIconPath = saveCustomBitmap(context, itemId, iconBitmap).orEmpty()
        } else {
            val iconRes: Intent.ShortcutIconResource? =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    data.getParcelableExtra(
                        Intent.EXTRA_SHORTCUT_ICON_RESOURCE,
                        Intent.ShortcutIconResource::class.java
                    )
                } else {
                    data.getParcelableExtra(Intent.EXTRA_SHORTCUT_ICON_RESOURCE)
                }
            if (iconRes != null) {
                try {
                    val res = context.packageManager.getResourcesForApplication(iconRes.packageName)
                    val resId = res.getIdentifier(iconRes.resourceName, null, null)
                    if (resId != 0) {
                        val drawable = androidx.core.content.res.ResourcesCompat.getDrawable(res, resId, null)
                        if (drawable != null) {
                            val bmp = if (drawable is BitmapDrawable && drawable.bitmap != null) {
                                drawable.bitmap
                            } else {
                                IconUtility.drawableToBitmap(drawable, 128)
                            }
                            savedIconPath = saveCustomBitmap(context, itemId, bmp).orEmpty()
                        }
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Could not load shortcut icon resource", e)
                }
            }
        }

        return ShortcutSpaceItem(
            id = itemId,
            kind = ShortcutSpaceItemKind.CUSTOM_INTENT_SHORTCUT,
            label = name,
            packageName = targetPackage,
            activityClass = shortcutIntent.component?.className.orEmpty(),
            intentUri = shortcutIntent.toUri(Intent.URI_INTENT_SCHEME),
            customImagePath = savedIconPath
        )
    }

    fun launchSpaceItem(
        context: Context,
        viewModel: MainViewModel,
        item: ShortcutSpaceItem
    ) {
        when (item.kind) {
            ShortcutSpaceItemKind.APP -> {
                val userHandle = if (item.userHandle.isNotBlank()) {
                    getUserHandleFromString(context, item.userHandle)
                } else {
                    Process.myUserHandle()
                }
                val appItem = AppListItem(
                    activityLabel = item.label,
                    activityPackage = item.packageName,
                    activityClass = item.activityClass,
                    user = userHandle,
                    customLabel = item.label
                )
                viewModel.launchApp(appItem)
            }
            ShortcutSpaceItemKind.APP_SHORTCUT,
            ShortcutSpaceItemKind.PINNED_SHORTCUT -> {
                val userHandle = if (item.userHandle.isNotBlank()) {
                    getUserHandleFromString(context, item.userHandle)
                } else {
                    Process.myUserHandle()
                }
                val shortcutId = item.shortcutId
                if (!shortcutId.isNullOrBlank()) {
                    val appItem = AppListItem(
                        activityLabel = item.label,
                        activityPackage = item.packageName,
                        activityClass = item.activityClass,
                        user = userHandle,
                        customLabel = item.label,
                        shortcutId = shortcutId
                    )
                    viewModel.launchApp(appItem)
                } else if (item.packageName.isNotBlank()) {
                    val launcher = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
                    val activities = launcher.getActivityList(item.packageName, userHandle)
                    if (activities.isNotEmpty()) {
                        launcher.startMainActivity(
                            ComponentName(item.packageName, activities.first().name),
                            userHandle,
                            null,
                            null
                        )
                    } else {
                        context.showShortToast("Shortcut not available")
                    }
                }
            }
            ShortcutSpaceItemKind.CUSTOM_INTENT_SHORTCUT -> {
                val uri = item.intentUri
                if (uri.isNullOrBlank()) {
                    context.showShortToast("Shortcut not available")
                    return
                }
                try {
                    val launchIntent = Intent.parseUri(uri, Intent.URI_INTENT_SCHEME).apply {
                        selector = null
                        val grantMask = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            Intent.FLAG_GRANT_WRITE_URI_PERMISSION or
                            Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION or
                            Intent.FLAG_GRANT_PREFIX_URI_PERMISSION
                        flags = (flags and grantMask.inv()) or Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    val resolved = context.packageManager.resolveActivity(
                        launchIntent,
                        PackageManager.MATCH_DEFAULT_ONLY
                    )
                    val targetInfo = resolved?.activityInfo
                    if (targetInfo != null &&
                        targetInfo.packageName == context.packageName &&
                        !targetInfo.exported
                    ) {
                        Log.w(TAG, "Blocked custom intent targeting non-exported internal activity: ${targetInfo.name}")
                        context.showShortToast("Unable to launch shortcut")
                        return
                    }
                    context.startActivity(launchIntent)
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to launch custom intent shortcut", e)
                    context.showShortToast("Unable to launch shortcut")
                }
            }
        }
    }
}
