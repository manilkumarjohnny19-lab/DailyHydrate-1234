package com.hydrate.app

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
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
    private lateinit var goalHint: TextView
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

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun roundedBg(fillHex: String, radiusDp: Int, strokeHex: String? = null): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(fillHex))
            cornerRadius = dp(radiusDp).toFloat()
            if (strokeHex != null) {
                setStroke(dp(1), Color.parseColor(strokeHex))
            }
        }
    }

    private fun spaceParams(bottomDp: Int): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(0, 0, 0, dp(bottomDp)) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        resetIfNewDay()

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#F0F8FF"))
            isFillViewport = true
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(40), dp(24), dp(32))
        }

        val title = TextView(this).apply {
            text = "Time to Hydrate 💧"
            textSize = 26f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#0277BD"))
            gravity = Gravity.CENTER
            layoutParams = spaceParams(24)
        }

        val trackerCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = roundedBg("#FFFFFF", 18, "#BAE6FD")
            setPadding(dp(20), dp(20), dp(20), dp(20))
            elevation = dp(2).toFloat()
            layoutParams = spaceParams(20)
        }

        countText = TextView(this).apply {
            textSize = 21f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#01579B"))
            gravity = Gravity.CENTER
            layoutParams = spaceParams(12)
        }

        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 8
            progressTintList = ColorStateList.valueOf(Color.parseColor("#0288D1"))
            progressBackgroundTintList = ColorStateList.valueOf(Color.parseColor("#E0F2FE"))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(14)
            ).apply { setMargins(0, 0, 0, dp(10)) }
        }

        goalHint = TextView(this).apply {
            textSize = 13f
            gravity = Gravity.CENTER
        }

        trackerCard.addView(countText)
        trackerCard.addView(progressBar)
        trackerCard.addView(goalHint)

        val addGlassBtn = Button(this).apply {
            text = "+1 Glass (250 ml)"
            textSize = 16f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            backgroundTintList = null
            background = roundedBg("#0288D1", 14)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = spaceParams(10)
            setOnClickListener {
                val current = prefs.getInt("glasses", 0) + 1
                prefs.edit().putInt("glasses", current).apply()
                updateUI()
            }
        }

        val resetBtn = Button(this).apply {
            text = "Reset Today"
            textSize = 14f
            isAllCaps = false
            setTextColor(Color.parseColor("#0277BD"))
            backgroundTintList = null
            background = roundedBg("#FFFFFF", 14, "#BAE6FD")
            setPadding(dp(14), dp(11), dp(14), dp(11))
            layoutParams = spaceParams(22)
            setOnClickListener {
                prefs.edit().putInt("glasses", 0).apply()
                updateUI()
            }
        }

        val reminderCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = roundedBg("#FFFFFF", 18, "#BAE6FD")
            setPadding(dp(18), dp(18), dp(18), dp(18))
            elevation = dp(2).toFloat()
            layoutParams = spaceParams(12)
        }

        statusText = TextView(this).apply {
            textSize = 14f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#334155"))
            gravity = Gravity.CENTER
            layoutParams = spaceParams(12)
        }

        toggleBtn = Button(this).apply {
            textSize = 14f
            isAllCaps = false
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            backgroundTintList = null
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = spaceParams(10)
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
            textSize = 14f
            isAllCaps = false
            setTextColor(Color.parseColor("#334155"))
            backgroundTintList = null
            background = roundedBg("#F1F5F9", 12, "#CBD5E1")
            setPadding(dp(14), dp(11), dp(14), dp(11))
            layoutParams = spaceParams(0)
            setOnClickListener {
                if (hasNotificationPermission()) {
                    WaterReminderWorker.showNotification(this@MainActivity)
                } else {
                    requestPermissionAndSchedule()
                }
            }
        }

        reminderCard.addView(statusText)
        reminderCard.addView(toggleBtn)
        reminderCard.addView(testBtn)

        layout.addView(title)
        layout.addView(trackerCard)
        layout.addView(addGlassBtn)
        layout.addView(resetBtn)
        layout.addView(reminderCard)

        scroll.addView(layout)
        setContentView(scroll)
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

        if (glasses >= 8) {
            goalHint.text = "Daily Goal Reached! Great job staying hydrated!"
            goalHint.setTextColor(Color.parseColor("#059669"))
        } else {
            goalHint.text = "Daily Goal: 2,000 ml (8 glasses)"
            goalHint.setTextColor(Color.parseColor("#64748B"))
        }

        val enabled = prefs.getBoolean("reminders_on", false)
        statusText.text = if (enabled) {
            "Hourly Reminders: ON (7 AM – 10 PM)"
        } else {
            "Hourly Reminders: OFF"
        }
        toggleBtn.text = if (enabled) "Stop Hourly Reminders" else "Start Hourly Reminders"
        toggleBtn.background = if (enabled) {
            roundedBg("#E11D48", 12)
        } else {
            roundedBg("#0284C7", 12)
        }
    }
}
