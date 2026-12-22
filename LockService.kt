package com.applocker

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent

class LockService : AccessibilityService() {

    companion object {
        @Volatile
        var unlockedPkg: String? = null
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        if (e == null || e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = e.packageName?.toString() ?: return
        val cls = e.className?.toString() ?: ""

        // Protect this app's own settings screen too
        if (pkg == packageName) {
            if (cls.endsWith("MainActivity") && Prefs.hasPin(this) && unlockedPkg != packageName) {
                openLock(pkg)
            }
            return
        }

        // Ignore system UI and keyboards
        if (pkg == "com.android.systemui" || pkg.contains("inputmethod") || pkg.contains("keyboard")) return

        if (pkg in Prefs.lockedApps(this)) {
            if (unlockedPkg != pkg) openLock(pkg)
        } else {
            unlockedPkg = null
        }
    }

    private fun openLock(target: String) {
        startActivity(
            Intent(this, LockActivity::class.java)
                .putExtra("pkg", target)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        )
    }

    override fun onInterrupt() {}
}
