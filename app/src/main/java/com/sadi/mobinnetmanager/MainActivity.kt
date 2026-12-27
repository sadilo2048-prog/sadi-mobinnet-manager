package com.sadi.mobinnetmanager

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.view.Gravity
import android.view.ViewGroup
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private val executor = Executors.newFixedThreadPool(4)
    private val base = "http://192.168.1.1"
    private val allowed = setOf(
        "/cgi-bin/topicons.cgi?Command=getTopIcons",
        "/cgi-bin/systeminfo.cgi?Command=GetSetting",
        "/cgi-bin/wirelessstatus.cgi?Command=GetWireless",
        "/cgi-bin/laninfo.cgi?Command=getLocalNetworkStatusASP",
        "/cgi-bin/laninfo.cgi?Command=getLocalNetworkLinkStatus",
        "/cgi-bin/pdn_info.cgi?Command=getPDNInfo",
        "/cgi-bin/throughput.cgi?Command=getThroughput"
    )

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(9, 9, 9)
        window.navigationBarColor = Color.rgb(9, 9, 9)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(9, 9, 9))
        }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(14, 8, 14, 8)
            setBackgroundColor(Color.rgb(20, 19, 15))
        }
        val title = TextView(this).apply {
            text = "SADI  |  اتصال فقط‌خواندنی"
            setTextColor(Color.rgb(226, 203, 125))
            textSize = 13f
        }
        val login = Button(this).apply {
            text = "ورود به مودم"
            setOnClickListener { showRouterLogin() }
        }
        header.addView(title, LinearLayout.LayoutParams(0, 48, 1f))
        header.addView(login, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, 48))
        val pageStatus = TextView(this).apply {
            text = "در حال بارگذاری داشبورد…"
            setTextColor(Color.rgb(226, 203, 125))
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(8, 8, 8, 8)
        }
        webView = WebView(this).apply {
            setBackgroundColor(Color.rgb(9, 9, 9))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.cacheMode = android.webkit.WebSettings.LOAD_NO_CACHE
            settings.allowFileAccess = true
            settings.allowContentAccess = false
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    pageStatus.visibility = android.view.View.GONE
                }
                override fun onReceivedError(
                    view: WebView?,
                    request: android.webkit.WebResourceRequest?,
                    error: android.webkit.WebResourceError?
                ) {
                    if (request?.isForMainFrame == true) {
                        pageStatus.visibility = android.view.View.VISIBLE
                        pageStatus.text = "بارگذاری داشبورد ناموفق بود؛ برنامه را ببندید و دوباره باز کنید."
                    }
                }
            }
            addJavascriptInterface(RouterBridge(), "SadiRouter")
            clearCache(true)
        }
        root.addView(header)
        root.addView(pageStatus, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(webView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
        webView.post { webView.loadUrl("file:///android_asset/index.html") }
    }

    private fun showRouterLogin() {
        val loginView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    CookieManager.getInstance().flush()
                }
            }
            loadUrl(base)
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("ورود به پنل مودم")
            .setMessage("در صورت نیاز، داخل پنل مودم وارد شوید. این برنامه فقط وضعیت را می‌خواند.")
            .setView(loginView)
            .setPositiveButton("بازگشت به پایش") { d, _ ->
                CookieManager.getInstance().flush()
                d.dismiss()
                webView.evaluateJavascript("window.refreshAfterNativeLogin && window.refreshAfterNativeLogin()", null)
            }
            .setNegativeButton("بستن", null)
            .create()
        dialog.setOnDismissListener { loginView.destroy() }
        dialog.show()
        dialog.window?.setLayout((resources.displayMetrics.widthPixels * 0.94).toInt(), (resources.displayMetrics.heightPixels * 0.82).toInt())
    }

    inner class RouterBridge {
        @JavascriptInterface
        fun getLocal(pathAndQuery: String, requestId: String) {
            if (!allowed.contains(pathAndQuery)) {
                deliver(requestId, 403, "", false, false)
                return
            }
            executor.execute {
                var connection: HttpURLConnection? = null
                var hasCookie = false
                var redirectedToLogin = false
                try {
                    val cookie = CookieManager.getInstance().getCookie(base)
                    hasCookie = !cookie.isNullOrBlank()
                    connection = (URL(base + pathAndQuery).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 7000
                        readTimeout = 9000
                        instanceFollowRedirects = false
                        setRequestProperty("Accept", "application/xml,text/xml,*/*")
                        cookie?.takeIf { it.isNotBlank() }?.let { setRequestProperty("Cookie", it) }
                    }
                    val status = connection.responseCode
                    val location = connection.getHeaderField("Location").orEmpty()
                    redirectedToLogin = location.contains("login", ignoreCase = true) ||
                        location.contains("auth", ignoreCase = true)
                    val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                    val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText().take(1_000_000) } ?: ""
                    deliver(requestId, status, body, hasCookie, redirectedToLogin)
                } catch (_: Exception) {
                    deliver(requestId, 0, "", hasCookie, redirectedToLogin)
                } finally {
                    connection?.disconnect()
                }
            }
        }
    }

    private fun deliver(id: String, status: Int, body: String, hasCookie: Boolean, redirectedToLogin: Boolean) {
        val safeId = org.json.JSONObject.quote(id)
        val safeBody = org.json.JSONObject.quote(body)
        val cookieFlag = if (hasCookie) "true" else "false"
        val loginFlag = if (redirectedToLogin) "true" else "false"
        runOnUiThread {
            if (::webView.isInitialized) {
                webView.evaluateJavascript("window.onNativeRouterResponse($safeId,$status,$safeBody,$cookieFlag,$loginFlag)", null)
            }
        }
    }

    override fun onDestroy() {
        if (::webView.isInitialized) webView.destroy()
        executor.shutdownNow()
        super.onDestroy()
    }
}
