package com.hydrate.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {

    private val prefs by lazy { getSharedPreferences("hydrate_prefs", Context.MODE_PRIVATE) }
    private lateinit var countText: TextView
    private lateinit var statusText: TextView
    private lateinit var progressBar: ProgressBar
    private lateinit var toggleBtn: Button

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            scheduleHourlyReminder()
        } else {
            Toast.makeText(this, "Notification permission denied", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        resetIfNewDay()

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(64, 100, 64, 64)
            setBackgroundColor(Color.parseColor("#F0F8FF"))
        }

        val title = TextView(this).apply {
            text = "Time to Hydrate 💧"
            textSize = 28f
            setTextColor(Color.parseColor("#0277BD"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 48)
        }

        countText = TextView(this).apply {
            textSize = 22f
            setTextColor(Color.parseColor("#01579B"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 24)
        }

        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 8
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                40
            ).apply { setMargins(0, 0, 0, 48) }
        }

        val addGlassBtn = Button(this).apply {
            text = "+1 Glass (250 ml)"
            textSize = 18f
            setBackgroundColor(Color.parseColor("#0288D1"))
            setTextColor(Color.WHITE)
            setPadding(32, 24, 32, 24)
            setOnClickListener {
                val current = prefs.getInt("glasses", 0) + 1
                prefs.edit().putInt("glasses", current).apply()
                updateUI()
            }
        }

        val resetBtn = Button(this).apply {
            text = "Reset Today"
            setOnClickListener {
                prefs.edit().putInt("glasses", 0).apply()
                updateUI()
            }
        }

        statusText = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.DKGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 48, 0, 24)
        }

        toggleBtn = Button(this).apply {
            setOnClickListener {
                val enabled = prefs.getBoolean("reminders_on", false)
                if (enabled) {
                    WorkManager.getInstance(this@MainActivity).cancelUniqueWork("hydrate_hourly")
                    prefs.edit().putBoolean("reminders_on", false).apply()
                    updateUI()
                } else {
                    requestPermissionAndSchedule()
                }
            }
        }

        val testBtn = Button(this).apply {
            text = "Test Notification Now"
            setOnClickListener {
                if (hasNotificationPermission()) {
                    WaterReminderWorker.showNotification(this@MainActivity)
                } else {
                    requestPermissionAndSchedule()
                }
            }
        }

        layout.addView(title)
        layout.addView(countText)
        layout.addView(progressBar)
        layout.addView(addGlassBtn)
        layout.addView(resetBtn)
        layout.addView(statusText)
        layout.addView(toggleBtn)
        layout.addView(testBtn)

        setContentView(layout)
        updateUI()
    }

    private fun resetIfNewDay() {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val savedDate = prefs.getString("last_date", "")
        if (savedDate != today) {
            prefs.edit().putString("last_date", today).putInt("glasses", 0).apply()
        }
    }

    private fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    private fun requestPermissionAndSchedule() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission()) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            scheduleHourlyReminder()
        }
    }

    private fun scheduleHourlyReminder() {
        val request = PeriodicWorkRequestBuilder<WaterReminderWorker>(1, TimeUnit.HOURS).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "hydrate_hourly",
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
        prefs.edit().putBoolean("reminders_on", true).apply()
        updateUI()
        Toast.makeText(this, "Hourly reminders ON (7 AM - 10 PM)", Toast.LENGTH_SHORT).show()
    }

    private fun updateUI() {
        val glasses = prefs.getInt("glasses", 0)
        val ml = glasses * 250
        countText.text = "$glasses / 8 Glasses ($ml ml)"
        progressBar.progress = glasses.coerceAtMost(8)

        val enabled = prefs.getBoolean("reminders_on", false)
        statusText.text = if (enabled) {
            "Hourly Reminders: ON (7 AM – 10 PM)"
        } else {
            "Hourly Reminders: OFF"
        }
        toggleBtn.text = if (enabled) "Stop Hourly Reminders" else "Start Hourly Reminders"
    }
}
