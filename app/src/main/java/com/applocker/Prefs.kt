package com.applocker

import android.content.Context
import java.security.MessageDigest

object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("locker", Context.MODE_PRIVATE)

    private fun hash(pin: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest("applocker:$pin".toByteArray())
            .joinToString("") { "%02x".format(it) }

    fun hasPin(c: Context) = sp(c).contains("pin")
    fun setPin(c: Context, pin: String) = sp(c).edit().putString("pin", hash(pin)).apply()
    fun checkPin(c: Context, pin: String) = sp(c).getString("pin", null) == hash(pin)

    fun lockedApps(c: Context): Set<String> =
        sp(c).getStringSet("apps", emptySet()) ?: emptySet()

    fun setLocked(c: Context, pkg: String, on: Boolean) {
        val s = lockedApps(c).toMutableSet()
        if (on) s.add(pkg) else s.remove(pkg)
        sp(c).edit().putStringSet("apps", s).apply()
    }

    fun fails(c: Context) = sp(c).getInt("fails", 0)
    fun setFails(c: Context, n: Int) = sp(c).edit().putInt("fails", n).apply()

    fun lockUntil(c: Context) = sp(c).getLong("until", 0L)
    fun setLockUntil(c: Context, t: Long) = sp(c).edit().putLong("until", t).apply()
}
