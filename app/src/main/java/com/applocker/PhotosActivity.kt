package com.applocker

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.appcompat.app.AlertDialog
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

class PhotosActivity : ComponentActivity() {

    private sealed class Row {
        class Header(val day: String) : Row()
        class Photo(val file: File, val time: Long, val result: String, val pkg: String) : Row()
    }

    private val rows = ArrayList<Row>()
    private val pool = Executors.newFixedThreadPool(2)
    private val labelCache = HashMap<String, String>()
    private val dayFmt = SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault())
    private val timeFmt = SimpleDateFormat("hh:mm:ss a", Locale.getDefault())
    private lateinit var adapter: PhotoAdapter
    private lateinit var countText: TextView

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val list = ListView(this)
        list.setBackgroundColor(Color.WHITE)
        list.divider = null

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(dp(20), dp(24), dp(20), dp(8))
        }
        header.addView(TextView(this).apply {
            text = "Photos"
            textSize = 26f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.BLACK)
        })
        countText = TextView(this).apply {
            textSize = 14f
            setTextColor(Color.DKGRAY)
            setPadding(0, dp(4), 0, dp(8))
        }
        header.addView(countText)
        header.addView(Button(this).apply {
            text = "Delete all"
            isAllCaps = false
            setOnClickListener { confirmDelete(allFiles()) }
        })
        header.addView(TextView(this).apply {
            text = "Tap a photo to open it. Long press to delete one."
            textSize = 13f
            setTextColor(Color.GRAY)
        })
        list.addHeaderView(header, null, false)

        adapter = PhotoAdapter()
        list.adapter = adapter
        list.setOnItemClickListener { parent, _, pos, _ ->
            val p = parent.getItemAtPosition(pos) as? Row.Photo
            if (p != null) showFull(p)
        }
        list.setOnItemLongClickListener { parent, _, pos, _ ->
            val p = parent.getItemAtPosition(pos) as? Row.Photo
            if (p != null) confirmDelete(listOf(p.file))
            p != null
        }
        setContentView(list)
        load()
    }

    override fun onDestroy() {
        pool.shutdownNow()
        super.onDestroy()
    }

    private fun allFiles(): List<File> =
        rows.filterIsInstance<Row.Photo>().map { it.file }

    private fun load() {
        rows.clear()
        val files = PhotoStore.dir(this).listFiles { f -> f.name.endsWith(".jpg") }?.toList() ?: emptyList()
        val photos = files.mapNotNull { f ->
            val parts = f.name.removeSuffix(".jpg").split("_", limit = 3)
            if (parts.size < 3) {
                null
            } else {
                Row.Photo(f, parts[0].toLongOrNull() ?: f.lastModified(), parts[1], parts[2])
            }
        }.sortedByDescending { it.time }

        var lastDay = ""
        for (p in photos) {
            val d = dayFmt.format(Date(p.time))
            if (d != lastDay) {
                rows.add(Row.Header(d))
                lastDay = d
            }
            rows.add(p)
        }
        countText.text = "${photos.size} photo(s)"
        adapter.notifyDataSetChanged()
    }

    private fun confirmDelete(files: List<File>) {
        if (files.isEmpty()) return
        AlertDialog.Builder(this)
            .setTitle("Delete")
            .setMessage("Delete ${files.size} photo(s)?")
            .setPositiveButton("Delete") { _, _ ->
                files.forEach { it.delete() }
                load()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showFull(p: Row.Photo) {
        val iv = ImageView(this).apply {
            adjustViewBounds = true
            setImageBitmap(PhotoStore.load(p.file, 2))
        }
        AlertDialog.Builder(this)
            .setTitle(dayFmt.format(Date(p.time)) + "  " + timeFmt.format(Date(p.time)))
            .setView(ScrollView(this).apply { addView(iv) })
            .setPositiveButton("Close", null)
            .show()
    }

    private fun appName(pkg: String): String = labelCache.getOrPut(pkg) {
        try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString()
        } catch (e: Exception) {
            pkg
        }
    }

    // ------------------------------------------------------------ Adapter

    private inner class PhotoAdapter : BaseAdapter() {
        override fun getCount() = rows.size
        override fun getItem(position: Int): Any = rows[position]
        override fun getItemId(position: Int) = position.toLong()
        override fun getViewTypeCount() = 2
        override fun getItemViewType(position: Int) = if (rows[position] is Row.Header) 0 else 1

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val r = rows[position]
            return if (r is Row.Header) headerView(convertView, r) else photoView(convertView, r as Row.Photo)
        }
    }

    private fun headerView(v: View?, h: Row.Header): View {
        val tv = (v as? TextView) ?: TextView(this).apply {
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.BLACK)
            setBackgroundColor(Color.parseColor("#F2F2F2"))
            setPadding(dp(20), dp(10), dp(20), dp(10))
        }
        tv.text = h.day
        return tv
    }

    private fun buildPhotoRow(): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(dp(20), dp(8), dp(20), dp(8))
        }
        row.addView(
            ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP },
            LinearLayout.LayoutParams(dp(72), dp(96))
        )
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), 0, 0, 0)
        }
        texts.addView(TextView(this).apply {
            textSize = 16f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.BLACK)
        })
        texts.addView(TextView(this).apply {
            textSize = 14f
            setTextColor(Color.DKGRAY)
        })
        texts.addView(TextView(this).apply { textSize = 14f })
        row.addView(texts)
        return row
    }

    private fun photoView(v: View?, p: Row.Photo): View {
        val row = (v as? LinearLayout) ?: buildPhotoRow()
        val img = row.getChildAt(0) as ImageView
        val texts = row.getChildAt(1) as LinearLayout

        (texts.getChildAt(0) as TextView).text = appName(p.pkg)
        (texts.getChildAt(1) as TextView).text = timeFmt.format(Date(p.time))
        val res = texts.getChildAt(2) as TextView
        when (p.result) {
            "OK" -> {
                res.text = "Opened (correct)"
                res.setTextColor(Color.parseColor("#2E7D32"))
            }
            "WRONG" -> {
                res.text = "Wrong attempt"
                res.setTextColor(Color.parseColor("#C62828"))
            }
            "FAKE" -> {
                res.text = "Closed the fake crash screen"
                res.setTextColor(Color.parseColor("#EF6C00"))
            }
            else -> {
                res.text = p.result
                res.setTextColor(Color.DKGRAY)
            }
        }

        img.setImageDrawable(null)
        img.tag = p.file.path
        pool.execute {
            val bmp = PhotoStore.load(p.file, 8)
            runOnUiThread {
                if (img.tag == p.file.path && bmp != null) img.setImageBitmap(bmp)
            }
        }
        return row
    }
}
