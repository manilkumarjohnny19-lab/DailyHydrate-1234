package com.hydrate.app

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class ChatHeadOverlayService : Service() {

    private lateinit var windowManager: WindowManager
    private var bubbleView: ImageView? = null
    private var closeZoneView: TextView? = null
    private var miniTabView: LinearLayout? = null
    private var miniTabMlText: TextView? = null
    private lateinit var bubbleParams: WindowManager.LayoutParams

    private val dp: Float by lazy { resources.displayMetrics.density }
    private val screenWidth: Int by lazy { resources.displayMetrics.widthPixels }
    private val screenHeight: Int by lazy { resources.displayMetrics.heightPixels }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        startForegroundServiceNotification()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        setupBubble()
        setupCloseZone()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    private fun startForegroundServiceNotification() {
        val channelId = "daily_hydrate_chathead"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                channelId,
                "Floating Bubble",
                NotificationManager.IMPORTANCE_LOW
            )
            nm.createNotificationChannel(channel)
        }
        val openPending = PendingIntent.getActivity(
            this,
            501,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("DailyHydrate Bubble Active")
            .setContentText("Tap floating icon anytime to log water")
            .setContentIntent(openPending)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun setupBubble() {
        val size = (58 * dp).toInt()
        val imageView = ImageView(this).apply {
            setImageResource(R.drawable.ic_launcher)
            elevation = 12 * dp
        }
        bubbleParams = WindowManager.LayoutParams(
            size,
            size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = screenWidth - size - (12 * dp).toInt()
            y = (screenHeight * 0.35f).toInt()
        }

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        imageView.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = bubbleParams.x
                    startY = bubbleParams.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) {
                        moved = true
                        hideMiniTab()
                        closeZoneView?.visibility = View.VISIBLE
                    }
                    bubbleParams.x = (startX + dx).coerceIn(0, screenWidth - size)
                    bubbleParams.y = (startY + dy).coerceIn(0, screenHeight - size)
                    windowManager.updateViewLayout(imageView, bubbleParams)
                    true
                }

                MotionEvent.ACTION_UP -> {
                    closeZoneView?.visibility = View.GONE
                    val inCloseZone = event.rawY > screenHeight * 0.80f &&
                        abs(event.rawX - screenWidth / 2f) < 90 * dp
                    if (moved && inCloseZone) {
                        stopSelf()
                    } else if (!moved) {
                        toggleMiniTab()
                    } else {
                        val centerX = bubbleParams.x + size / 2
                        bubbleParams.x = if (centerX < screenWidth / 2) {
                            (10 * dp).toInt()
                        } else {
                            screenWidth - size - (10 * dp).toInt()
                        }
                        windowManager.updateViewLayout(imageView, bubbleParams)
                    }
                    true
                }

                else -> false
            }
        }

        bubbleView = imageView
        windowManager.addView(imageView, bubbleParams)
    }

    private fun setupCloseZone() {
        val closeSize = (54 * dp).toInt()
        val closeView = TextView(this).apply {
            text = "✕"
            textSize = 20f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CC1E293B"))
                setStroke((1.5f * dp).toInt(), Color.parseColor("#80E2E8F0"))
            }
            visibility = View.GONE
        }
        val params = WindowManager.LayoutParams(
            closeSize,
            closeSize,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = (36 * dp).toInt()
        }
        closeZoneView = closeView
        windowManager.addView(closeView, params)
    }

    private fun toggleMiniTab() {
        if (miniTabView != null) {
            hideMiniTab()
            return
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.widget_bg_3d_glass)
            val pad = (14 * dp).toInt()
            setPadding(pad, pad, pad, pad)
        }

        val title = TextView(this).apply {
            text = "DailyHydrate"
            setTextColor(Color.parseColor("#E2E8F0"))
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
        }
        val mlLabel = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, (4 * dp).toInt(), 0, (10 * dp).toInt())
        }
        miniTabMlText = mlLabel
        refreshMiniTabText()

        val drinkBtn = TextView(this).apply {
            text = "+250 ml Drink"
            setTextColor(Color.parseColor("#0F172A"))
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setBackgroundResource(R.drawable.widget_btn_white)
            val vPad = (9 * dp).toInt()
            setPadding((16 * dp).toInt(), vPad, (16 * dp).toInt(), vPad)
            setOnClickListener {
                add250MlFromOverlay()
            }
        }

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, (8 * dp).toInt(), 0, 0)
        }
        val openBtn = TextView(this).apply {
            text = "Open App"
            setTextColor(Color.parseColor("#E2E8F0"))
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding((10 * dp).toInt(), (6 * dp).toInt(), (10 * dp).toInt(), (6 * dp).toInt())
            setOnClickListener {
                hideMiniTab()
                startActivity(
                    Intent(this@ChatHeadOverlayService, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                )
            }
        }
        val hideBtn = TextView(this).apply {
            text = "Hide"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding((12 * dp).toInt(), (6 * dp).toInt(), (10 * dp).toInt(), (6 * dp).toInt())
            setOnClickListener { hideMiniTab() }
        }
        row.addView(openBtn)
        row.addView(hideBtn)

        card.addView(title)
        card.addView(mlLabel)
        card.addView(drinkBtn)
        card.addView(row)

        val params = WindowManager.LayoutParams(
            (210 * dp).toInt(),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = (bubbleParams.y + 68 * dp).toInt().coerceAtMost(screenHeight - (220 * dp).toInt())
        }

        miniTabView = card
        windowManager.addView(card, params)
    }

    private fun refreshMiniTabText() {
        val ml = HydrationWidgetProvider.getTodayMl(this)
        val formatted = NumberFormat.getNumberInstance(Locale.US).format(ml)
        miniTabMlText?.text = "$formatted / 3,000 ml"
    }

    private fun add250MlFromOverlay() {
        val prefs = getSharedPreferences(HydrationWidgetProvider.PREFS_NAME, Context.MODE_PRIVATE)
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val lastDate = prefs.getString(HydrationWidgetProvider.KEY_LAST_DATE, "")
        val currentMl = if (lastDate == today) prefs.getInt(HydrationWidgetProvider.KEY_DRUNK_ML, 0) else 0
        val nextMl = (currentMl + 250).coerceAtMost(HydrationWidgetProvider.MAX_ML)

        prefs.edit()
            .putInt(HydrationWidgetProvider.KEY_DRUNK_ML, nextMl)
            .putString(HydrationWidgetProvider.KEY_LAST_DATE, today)
            .apply()

        refreshMiniTabText()
        HydrationWidgetProvider.updateAllWidgets(this)
        HydrationBarWidgetProvider.updateAllWidgets(this)
        sendBroadcast(
            Intent(HydrationWidgetProvider.ACTION_HYDRATION_UPDATED).setPackage(packageName)
        )
    }

    private fun hideMiniTab() {
        miniTabView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        miniTabView = null
        miniTabMlText = null
    }

    override fun onDestroy() {
        super.onDestroy()
        hideMiniTab()
        bubbleView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        closeZoneView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
    }

    companion object {
        private const val NOTIF_ID = 2001
        const val ACTION_STOP = "com.hydrate.app.ACTION_STOP_CHATHEAD"
    }
}
