package com.github.gezimos.inkos.helper.utils

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import com.github.gezimos.inkos.data.Constants
import com.github.gezimos.inkos.data.Prefs

object EinkRefreshHelper {
    private const val OVERLAY_TAG = "inkos_eink_refresh_overlay"
    private val mainHandler = Handler(Looper.getMainLooper())

    fun clearOverlays(activity: Activity) {
        val decorView = activity.window?.decorView as? ViewGroup ?: return
        removeTaggedOverlays(decorView)
    }

    private fun removeTaggedOverlays(parent: ViewGroup) {
        for (i in parent.childCount - 1 downTo 0) {
            val child = parent.getChildAt(i)
            if (child?.tag == OVERLAY_TAG) {
                try {
                    parent.removeViewAt(i)
                } catch (_: Exception) {}
            }
        }
    }

    fun refreshEink(
        context: Context,
        prefs: Prefs,
        rootView: ViewGroup?,
        delayMs: Int = 100,
        useActivityRoot: Boolean = false
    ) {
        if (!prefs.einkRefreshEnabled) return
        showOverlay(context, prefs, rootView, delayMs, useActivityRoot)
    }

    fun refreshEinkForced(
        context: Context,
        prefs: Prefs,
        rootView: ViewGroup?,
        delayMs: Int = 100,
        useActivityRoot: Boolean = false
    ) {
        showOverlay(context, prefs, rootView, delayMs, useActivityRoot)
    }

    private fun showOverlay(
        context: Context,
        prefs: Prefs,
        rootView: ViewGroup?,
        delayMs: Int,
        useActivityRoot: Boolean
    ) {
        mainHandler.post {
            val activity = context as? Activity
            if (activity != null && (activity.isFinishing || activity.isDestroyed)) return@post
            val parent = if (useActivityRoot) {
                activity?.window?.decorView as? ViewGroup
            } else {
                rootView
            } ?: return@post

            removeTaggedOverlays(parent)

            val isDark = prefs.appTheme == Constants.Theme.Dark
            val overlayColor =
                if (isDark) android.graphics.Color.WHITE else android.graphics.Color.BLACK
            val overlay = View(context).apply {
                tag = OVERLAY_TAG
                isClickable = false
                isFocusable = false
                setBackgroundColor(overlayColor)
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            parent.addView(overlay)
            overlay.bringToFront()
            val safeDelay = delayMs.coerceIn(16, 1000).toLong()
            mainHandler.postDelayed({
                try {
                    (overlay.parent as? ViewGroup)?.removeView(overlay)
                } catch (_: Exception) {}
            }, safeDelay)
        }
    }
}