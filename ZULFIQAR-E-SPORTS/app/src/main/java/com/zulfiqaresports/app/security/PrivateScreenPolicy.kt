package com.zulfiqaresports.app.security

import android.app.Activity
import android.content.ClipData
import android.content.ClipDescription
import android.os.Build
import android.os.PersistableBundle
import android.view.WindowManager

/** Reduces ordinary screenshots/recents previews on sensitive admin screens; not a guarantee against capture. */
object PrivateScreenPolicy {
    fun enable(activity: Activity) {
        activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    fun disable(activity: Activity) {
        activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    fun maskPhoneNumber(number: String): String {
        val digits = number.filter(Char::isDigit)
        if (digits.length < 5) return "•••••"
        return digits.take(2) + "•".repeat((digits.length - 4).coerceAtLeast(1)) + digits.takeLast(2)
    }

    /** Android 13+ clipboard previews can be marked sensitive; older versions offer no equivalent guarantee. */
    fun markClipboardSensitive(clipData: ClipData) {
        if (Build.VERSION.SDK_INT >= 33) {
            clipData.description.extras = PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
    }
}
