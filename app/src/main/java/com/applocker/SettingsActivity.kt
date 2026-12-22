package com.applocker

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.appcompat.app.AlertDialog

class SettingsActivity : ComponentActivity() {

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun toast(m: String) = Toast.makeText(this, m, Toast.LENGTH_SHORT).show()

    private fun heading(t: String) = TextView(this).apply {
        text = t
        textSize = 18f
        setTypeface(null, Typeface.BOLD)
        setTextColor(Color.BLACK)
        setPadding(0, dp(24), 0, dp(4))
    }

    private fun button(label: String, action: () -> Unit): Button = Button(this).apply {
        text = label
        isAllCaps = false
        setOnClickListener { action() }
    }

    private fun switchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit): Switch =
        Switch(this).apply {
            text = label
            textSize = 16f
            isChecked = checked
            setPadding(0, dp(12), 0, dp(12))
            setOnCheckedChangeListener { _, on -> onChange(on) }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(dp(20), dp(24), dp(20), dp(32))
        }
        setContentView(ScrollView(this).apply {
            setBackgroundColor(Color.WHITE)
            addView(box)
        })

        box.addView(TextView(this).apply {
            text = "Settings"
            textSize = 26f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.BLACK)
        })

        // ---------------- Lock type
        box.addView(heading("Lock type"))
        val typeGroup = RadioGroup(this)
        typeGroup.addView(RadioButton(this).apply {
            text = "PIN"
            id = 101
        })
        typeGroup.addView(RadioButton(this).apply {
            text = "Pattern"
            id = 102
        })
        typeGroup.check(if (Prefs.rawType(this) == Prefs.TYPE_PATTERN) 102 else 101)
        typeGroup.setOnCheckedChangeListener { _, id ->
            if (id == 102) {
                Prefs.setLockType(this, Prefs.TYPE_PATTERN)
                if (!Prefs.hasPattern(this)) toast("Now set a pattern below")
            } else {
                Prefs.setLockType(this, Prefs.TYPE_PIN)
                if (!Prefs.hasPin(this)) toast("Now set a PIN below")
            }
        }
        box.addView(typeGroup)

        // ---------------- PIN
        box.addView(heading("PIN"))
        val pinBox = EditText(this).apply {
            hint = "New PIN (4+ digits)"
            setTextColor(Color.BLACK)
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        box.addView(pinBox)
        box.addView(button(if (Prefs.hasPin(this)) "Change PIN" else "Set PIN") {
            val p = pinBox.text.toString()
            if (p.length < 4) {
                toast("PIN must be 4+ digits")
            } else {
                Prefs.setPin(this, p)
                pinBox.text.clear()
                toast("PIN saved")
            }
        })

        // ---------------- Pattern
        box.addView(heading("Pattern"))
        box.addView(button(if (Prefs.hasPattern(this)) "Change pattern" else "Set pattern") {
            setPatternDialog()
        })

        // ---------------- Biometric
        box.addView(heading("Fingerprint / Face / Screen lock"))
        box.addView(switchRow("Allow phone's fingerprint, face or screen lock", Prefs.biometricEnabled(this)) {
            Prefs.setBiometric(this, it)
        })
        box.addView(TextView(this).apply {
            text = "Fingerprints and faces are the ones saved in your phone's own settings. " +
                "To change them, open the phone's Security settings."
            textSize = 13f
            setTextColor(Color.GRAY)
        })
        box.addView(button("Open phone Security settings") {
            try {
                startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
            } catch (e: Exception) {
                toast("Not available on this phone")
            }
        })

        // ---------------- Re-lock
        box.addView(heading("Lock again"))
        val mins = intArrayOf(0, 1, 5, 15)
        val labels = arrayOf("Every time I leave the app", "After 1 minute", "After 5 minutes", "After 15 minutes")
        val relockGroup = RadioGroup(this)
        for (i in mins.indices) {
            relockGroup.addView(RadioButton(this).apply {
                text = labels[i]
                id = 201 + i
            })
        }
        relockGroup.check(201 + maxOf(0, mins.indexOf(Prefs.relockMinutes(this))))
        relockGroup.setOnCheckedChangeListener { _, id ->
            Prefs.setRelockMinutes(this, mins[id - 201])
        }
        box.addView(relockGroup)

        // ---------------- Extra protection
        box.addView(heading("Extra protection"))
        box.addView(switchRow("Lock phone Settings and Play Store", Prefs.protectSystem(this)) {
            Prefs.setProtectSystem(this, it)
        })
        box.addView(switchRow("Fake \"app keeps stopping\" screen (long press App info for the real lock)", Prefs.fakeCrash(this)) {
            Prefs.setFakeCrash(this, it)
        })

        // ---------------- Background
        box.addView(heading("Keep running in background"))
        box.addView(TextView(this).apply {
            text = "On some phones (Xiaomi, Oppo, Vivo, Realme, Samsung) the battery saver can stop the lock. " +
                "Set battery to \"No restrictions\" and allow Autostart."
            textSize = 13f
            setTextColor(Color.GRAY)
        })
        box.addView(button("Battery: no restrictions") {
            try {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (e: Exception) {
                toast("Not available on this phone")
            }
        })
        box.addView(button("App info (Autostart, permissions)") {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
            )
        })
    }

    private fun setPatternDialog() {
        var first: String? = null
        val msg = TextView(this).apply {
            text = "Draw a pattern (at least 4 dots)"
            setTextColor(Color.BLACK)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(12))
        }
        val pv = PatternView(this)
        val holder = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(16), dp(16), dp(16), dp(8))
            addView(msg)
            addView(pv, LinearLayout.LayoutParams(dp(260), dp(260)))
        }
        val dlg = AlertDialog.Builder(this)
            .setTitle("Set pattern")
            .setView(holder)
            .setNegativeButton("Cancel", null)
            .create()

        pv.onPattern = { p ->
            if (p.split("-").size < 4) {
                msg.text = "Too short. Use at least 4 dots"
            } else if (first == null) {
                first = p
                msg.text = "Draw it again to confirm"
            } else if (first == p) {
                Prefs.setPattern(this, p)
                Prefs.setLockType(this, Prefs.TYPE_PATTERN)
                toast("Pattern saved")
                dlg.dismiss()
                recreate()
            } else {
                first = null
                msg.text = "Did not match. Start again"
            }
        }
        dlg.show()
    }
}
