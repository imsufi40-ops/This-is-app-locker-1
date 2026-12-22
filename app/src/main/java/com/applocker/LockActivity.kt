package com.applocker

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.CountDownTimer
import android.os.Environment
import android.text.InputType
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import java.io.File

class LockActivity : ComponentActivity() {

    private var target = ""
    private lateinit var title: TextView
    private lateinit var info: TextView
    private lateinit var pinBox: EditText
    private lateinit var btn: Button
    private var timer: CountDownTimer? = null
    private var imageCapture: ImageCapture? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        target = intent.getStringExtra("pkg") ?: ""

        title = TextView(this).apply {
            textSize = 22f
            gravity = Gravity.CENTER
            text = appLabel()
        }
        info = TextView(this).apply {
            gravity = Gravity.CENTER
            textSize = 16f
            text = "Enter PIN"
        }
        pinBox = EditText(this).apply {
            gravity = Gravity.CENTER
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        btn = Button(this).apply {
            text = "Unlock"
            setOnClickListener { tryUnlock() }
        }

        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(60, 60, 60, 60)
            addView(title)
            addView(info)
            addView(pinBox)
            addView(btn)
        })

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goHome()
        })

        startCamera()
        refreshLockout()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        target = intent.getStringExtra("pkg") ?: target
        title.text = appLabel()
        refreshLockout()
    }

    override fun onStop() {
        super.onStop()
        finish()
    }

    override fun onDestroy() {
        timer?.cancel()
        super.onDestroy()
    }

    private fun appLabel(): String = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(target, 0)).toString()
    } catch (e: Exception) {
        target
    }

    private fun tryUnlock() {
        if (System.currentTimeMillis() < Prefs.lockUntil(this)) return

        if (Prefs.checkPin(this, pinBox.text.toString())) {
            Prefs.setFails(this, 0)
            LockService.unlockedPkg = target
            finish()
            return
        }

        pinBox.text.clear()
        val n = Prefs.fails(this) + 1
        if (n >= 3) {
            Prefs.setFails(this, 0)
            Prefs.setLockUntil(this, System.currentTimeMillis() + 60_000)
            takePhoto()
            refreshLockout()
        } else {
            Prefs.setFails(this, n)
            info.text = "Wrong PIN ($n/3)"
        }
    }

    private fun refreshLockout() {
        timer?.cancel()
        val left = Prefs.lockUntil(this) - System.currentTimeMillis()
        if (left <= 0) {
            btn.isEnabled = true
            pinBox.isEnabled = true
            return
        }
        btn.isEnabled = false
        pinBox.isEnabled = false
        timer = object : CountDownTimer(left, 1000) {
            override fun onTick(ms: Long) {
                info.text = "Too many attempts. Wait ${(ms + 999) / 1000}s"
            }

            override fun onFinish() {
                info.text = "Enter PIN"
                btn.isEnabled = true
                pinBox.isEnabled = true
            }
        }.start()
    }

    private fun startCamera() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED
        ) return

        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            try {
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()
                val provider = future.get()
                provider.unbindAll()
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_FRONT_CAMERA, capture)
                imageCapture = capture
            } catch (e: Exception) {
                // No front camera or camera busy: skip silently
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun takePhoto() {
        val capture = imageCapture ?: return
        val dir = File(getExternalFilesDir(Environment.DIRECTORY_PICTURES), "intruders")
        dir.mkdirs()
        val file = File(dir, "intruder_${System.currentTimeMillis()}.jpg")
        capture.takePicture(
            ImageCapture.OutputFileOptions.Builder(file).build(),
            ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {}
                override fun onError(exception: ImageCaptureException) {}
            }
        )
    }

    private fun goHome() {
        startActivity(
            Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        finish()
    }
}
