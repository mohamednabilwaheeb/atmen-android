package com.atmen.app

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.appcompat.app.AppCompatActivity

class StreamActivity : AppCompatActivity() {

    companion object { @Volatile var active = false }

    private lateinit var web: WebView
    private var role = "viewer"
    private var wake = false
    private val handler = Handler(Looper.getMainLooper())
    // لو صحي ومحدش دخل، يقفل لوحده
    private val idle = Runnable { finishAndRemoveTask() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        role = intent.getStringExtra("role") ?: "viewer"
        active = true
        wake = intent.getBooleanExtra("wake", false)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (wake) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                setShowWhenLocked(true)
                setTurnScreenOn(true)
            }
            handler.postDelayed(idle, 90_000)
        }

        web = WebView(this)
        setContentView(web)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.mediaPlaybackRequiresUserGesture = false
        web.addJavascriptInterface(Bridge(), "Android")
        web.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest) {
                runOnUiThread {
                    handler.removeCallbacks(idle)
                    request.grant(request.resources)
                }
            }
        }
        web.loadUrl("file:///android_asset/streaming.html#$role")
    }

    inner class Bridge {
        @JavascriptInterface fun getCode(): String = Prefs.code(this@StreamActivity)
        @JavascriptInterface fun isWake(): Boolean = wake
        @JavascriptInterface fun saveCode(code: String, r: String) = Prefs.save(this@StreamActivity, code, r)
        @JavascriptInterface fun sessionEnded() {
            if (wake) runOnUiThread { finishAndRemoveTask() }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // التطبيق مفتوح بالفعل ومتصل، مفيش حاجة تتعمل
    }

    private val leave = Runnable { finishAndRemoveTask() }

    override fun onStart() {
        super.onStart()
        handler.removeCallbacks(leave)
        // أول ما الشاشة ترجع تتفتح، نتأكد إن الاتصال بالسيرفر لسه شغّال
        web.evaluateJavascript("window.forceReconnect && window.forceReconnect();", null)
    }

    override fun onStop() {
        super.onStop()
        // أي طرف يخرج من الشاشة، الجلسة تقفل والكاميرا معاها
        if (isChangingConfigurations) return
        if (role == "viewer") finish() else handler.postDelayed(leave, 3000)
    }

    override fun onDestroy() {
        active = false
        handler.removeCallbacks(idle)
        handler.removeCallbacks(leave)
        web.loadUrl("about:blank")
        web.destroy()
        super.onDestroy()
    }
}
