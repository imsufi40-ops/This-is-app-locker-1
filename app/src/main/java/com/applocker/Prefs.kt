package com.applocker

import android.content.Context
import java.security.MessageDigest

object Prefs {
    const val TYPE_PIN = 0
    const val TYPE_PATTERN = 1

    private fun sp(c: Context) = c.getSharedPreferences("locker", Context.MODE_PRIVATE)

    private fun hash(s: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(s.toByteArray())
            .joinToString("") { "%02x".format(it) }

    // ---- PIN (same hashing as version 1, so an old PIN keeps working)
    fun hasPin(c: Context) = sp(c).contains("pin")
    fun setPin(c: Context, pin: String) =
        sp(c).edit().putString("pin", hash("applocker:$pin")).apply()

    fun checkPin(c: Context, pin: String) =
        sp(c).getString("pin", null) == hash("applocker:$pin")

    // ---- Pattern
    fun hasPattern(c: Context) = sp(c).contains("pattern")
    fun setPattern(c: Context, p: String) =
        sp(c).edit().putString("pattern", hash("pattern:$p")).apply()

    fun checkPattern(c: Context, p: String) =
        sp(c).getString("pattern", null) == hash("pattern:$p")

    // ---- Which lock is used on the lock screen
    fun rawType(c: Context) = sp(c).getInt("type", TYPE_PIN)
    fun setLockType(c: Context, t: Int) = sp(c).edit().putInt("type", t).apply()

    fun lockType(c: Context): Int {
        val t = rawType(c)
        return when {
            t == TYPE_PATTERN && hasPattern(c) -> TYPE_PATTERN
            hasPin(c) -> TYPE_PIN
            hasPattern(c) -> TYPE_PATTERN
            else -> TYPE_PIN
        }
    }

    fun hasLock(c: Context) = hasPin(c) || hasPattern(c)

    // ---- Options
    fun biometricEnabled(c: Context) = sp(c).getBoolean("bio", true)
    fun setBiometric(c: Context, v: Boolean) = sp(c).edit().putBoolean("bio", v).apply()

    fun relockMinutes(c: Context) = sp(c).getInt("relock", 0)
    fun setRelockMinutes(c: Context, m: Int) = sp(c).edit().putInt("relock", m).apply()

    fun fakeCrash(c: Context) = sp(c).getBoolean("fake", false)
    fun setFakeCrash(c: Context, v: Boolean) = sp(c).edit().putBoolean("fake", v).apply()

    fun protectSystem(c: Context) = sp(c).getBoolean("system", false)
    fun setProtectSystem(c: Context, v: Boolean) = sp(c).edit().putBoolean("system", v).apply()

    // ---- Locked apps
    fun lockedApps(c: Context): Set<String> =
        sp(c).getStringSet("apps", emptySet()) ?: emptySet()

    fun setLocked(c: Context, pkg: String, on: Boolean) {
        val s = lockedApps(c).toMutableSet()
        if (on) s.add(pkg) else s.remove(pkg)
        sp(c).edit().putStringSet("apps", s).apply()
    }

    // ---- Wrong attempts and 60 second lockout
    fun fails(c: Context) = sp(c).getInt("fails", 0)
    fun setFails(c: Context, n: Int) = sp(c).edit().putInt("fails", n).apply()

    fun lockUntil(c: Context) = sp(c).getLong("until", 0L)
    fun setLockUntil(c: Context, t: Long) = sp(c).edit().putLong("until", t).apply()
}
