package com.applocker

import android.Manifest
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.os.BatteryManager
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.text.InputType
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import java.io.File
import java.util.Date

class MainActivity : ComponentActivity() {

    private lateinit var batteryText: TextView

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, i: Intent?) {
            if (i != null) showBattery(i)
        }
    }

    private val askCamera =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 40, 40, 40)
        }

        batteryText = TextView(this).apply { textSize = 18f }
        root.addView(batteryText)

        val pinBox = EditText(this).apply {
            hint = "PIN (4+ digits)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        root.addView(pinBox)

        val pinBtn = button(if (Prefs.hasPin(this)) "Change PIN" else "Set PIN") {}
        pinBtn.setOnClickListener {
            val p = pinBox.text.toString()
            if (p.length < 4) {
                toast("PIN must be 4+ digits")
            } else {
                Prefs.setPin(this, p)
                pinBox.text.clear()
                pinBtn.text = "Change PIN"
                toast("PIN saved")
            }
        }
        root.addView(pinBtn)

        root.addView(button("1. Enable accessibility service") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        root.addView(button("2. Allow camera (intruder photo)") {
            askCamera.launch(Manifest.permission.CAMERA)
        })
        root.addView(button("Intruder photos") { showPhotos() })

        root.addView(TextView(this).apply {
            text = "Select apps to lock:"
            textSize = 18f
            setPadding(0, 30, 0, 10)
        })

        val pm = packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(launcher, 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { it.first != packageName }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }

        val locked = Prefs.lockedApps(this)
        for ((pkg, label) in apps) {
            root.addView(CheckBox(this).apply {
                text = label
                isChecked = pkg in locked
                setOnCheckedChangeListener { _, on -> Prefs.setLocked(this@MainActivity, pkg, on) }
            })
        }

        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onStart() {
        super.onStart()
        ContextCompat.registerReceiver(
            this,
            batteryReceiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )?.let { showBattery(it) }
    }

    override fun onStop() {
        super.onStop()
        unregisterReceiver(batteryReceiver)
    }

    private fun button(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        setOnClickListener { action() }
    }

    private fun toast(m: String) = Toast.makeText(this, m, Toast.LENGTH_SHORT).show()

    private fun showBattery(i: Intent) {
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val pct = if (level >= 0 && scale > 0) level * 100 / scale else 0
        val note = when {
            pct <= 15 -> " (low)"
            pct >= 80 -> " (high)"
            else -> ""
        }
        batteryText.text = "Battery: $pct%$note"
    }

    private fun showPhotos() {
        val dir = File(getExternalFilesDir(Environment.DIRECTORY_PICTURES), "intruders")
        val files = dir.listFiles()
            ?.sortedByDescending { it.lastModified() }
            ?.take(20)
            ?: emptyList()

        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 20, 20, 20)
        }
        if (files.isEmpty()) {
            box.addView(TextView(this).apply { text = "No photos yet" })
        }
        for (f in files) {
            box.addView(ImageView(this).apply {
                adjustViewBounds = true
                setImageBitmap(loadRotated(f))
            })
            box.addView(TextView(this).apply { text = Date(f.lastModified()).toString() })
        }

        AlertDialog.Builder(this)
            .setTitle("Intruder photos")
            .setView(ScrollView(this).apply { addView(box) })
            .setPositiveButton("Close", null)
            .show()
    }

    private fun loadRotated(f: File): Bitmap? {
        val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
        val bmp = BitmapFactory.decodeFile(f.path, opts) ?: return null
        val deg = when (ExifInterface(f.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
            6 -> 90f
            3 -> 180f
            8 -> 270f
            else -> 0f
        }
        if (deg == 0f) return bmp
        val m = Matrix().apply { postRotate(deg) }
        return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
    }
}
