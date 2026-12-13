package com.hydrate.app

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var webView: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        webView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = true
            webViewClient = WebViewClient()
            addJavascriptInterface(AndroidBridge(), "AndroidBridge")
            loadUrl("file:///android_asset/index.html")
        }
        setContentView(webView)

        requestNotificationPermissionIfNeeded()
        HydrationAlarmReceiver.scheduleNextHourlyReminder(this)
        askOverlayPermissionOnce()
    }

    override fun onResume() {
        super.onResume()
        if (Settings.canDrawOverlays(this)) {
            ContextCompat.startForegroundService(
                this,
                Intent(this, ChatHeadOverlayService::class.java)
            )
        }
        HydrationWidgetProvider.updateAllWidgets(this)
        HydrationBarWidgetProvider.updateAllWidgets(this)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
            }
        }
    }

    private fun askOverlayPermissionOnce() {
        if (!Settings.canDrawOverlays(this)) {
            val prefs = getSharedPreferences(HydrationWidgetProvider.PREFS_NAME, Context.MODE_PRIVATE)
            val asked = prefs.getBoolean("asked_overlay_once", false)
            if (!asked) {
                prefs.edit().putBoolean("asked_overlay_once", true).apply()
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        webView.evaluateJavascript(
            "if (window.handleBackOneStep) { window.handleBackOneStep(); } else { true; }"
        ) { result ->
            if (result == "true") {
                super.onBackPressed()
            }
        }
    }

    inner class AndroidBridge {
        @JavascriptInterface
        fun exitApp() {
            runOnUiThread { finish() }
        }

        @JavascriptInterface
        fun syncHydration(ml: Int) {
            val prefs = getSharedPreferences(HydrationWidgetProvider.PREFS_NAME, Context.MODE_PRIVATE)
            val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            prefs.edit()
                .putInt(HydrationWidgetProvider.KEY_DRUNK_ML, ml.coerceIn(0, HydrationWidgetProvider.MAX_ML))
                .putString(HydrationWidgetProvider.KEY_LAST_DATE, today)
                .apply()
            HydrationWidgetProvider.updateAllWidgets(this@MainActivity)
            HydrationBarWidgetProvider.updateAllWidgets(this@MainActivity)
        }
    }
}
