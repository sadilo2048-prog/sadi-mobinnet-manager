package com.sadi.mobinnetmanager

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONObject

class MainActivity : Activity() {
    private lateinit var dashboardView: WebView
    private lateinit var routerSessionView: WebView
    private lateinit var root: LinearLayout
    private lateinit var pageStatus: TextView
    private var routerPageReady = false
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
        root = LinearLayout(this).apply {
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
        pageStatus = TextView(this).apply {
            text = "در حال بارگذاری داشبورد…"
            setTextColor(Color.rgb(226, 203, 125))
            textSize = 12f
            gravity = Gravity.CENTER
            setPadding(8, 8, 8, 8)
        }
        dashboardView = WebView(this).apply {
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
                    pageStatus.visibility = View.GONE
                }
                override fun onReceivedError(
                    view: WebView?, request: android.webkit.WebResourceRequest?,
                    error: android.webkit.WebResourceError?
                ) {
                    if (request?.isForMainFrame == true) {
                        pageStatus.visibility = View.VISIBLE
                        pageStatus.text = "بارگذاری داشبورد ناموفق بود؛ برنامه را ببندید و دوباره باز کنید."
                    }
                }
            }
            addJavascriptInterface(DashboardBridge(), "SadiRouter")
            clearCache(true)
        }
        CookieManager.getInstance().setAcceptCookie(true)
        routerSessionView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.cacheMode = android.webkit.WebSettings.LOAD_NO_CACHE
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    routerPageReady = url?.startsWith(base) == true
                    CookieManager.getInstance().flush()
                }
                override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                    routerPageReady = false
                }
            }
            addJavascriptInterface(RouterSessionBridge(), "SadiRouterSession")
        }
        root.addView(header)
        root.addView(pageStatus, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(dashboardView, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
        dashboardView.post { dashboardView.loadUrl("file:///android_asset/index.html") }
    }

    private fun showRouterLogin() {
        if (routerSessionView.parent is ViewGroup) {
            (routerSessionView.parent as ViewGroup).removeView(routerSessionView)
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("ورود به پنل مودم")
            .setMessage("در همین نشست پایدار وارد پنل مودم شوید؛ درخواست‌های خواندنی بعدی نیز از همین نشست استفاده می‌کنند.")
            .setView(routerSessionView)
            .setPositiveButton("بازگشت به پایش") { d, _ ->
                CookieManager.getInstance().flush()
                d.dismiss()
                dashboardView.evaluateJavascript("window.refreshAfterNativeLogin && window.refreshAfterNativeLogin()", null)
            }
            .setNegativeButton("بستن", null)
            .create()
        dialog.setOnDismissListener {
            if (routerSessionView.parent is ViewGroup) {
                (routerSessionView.parent as ViewGroup).removeView(routerSessionView)
            }
            if (!isFinishing && !isDestroyed) {
                root.addView(routerSessionView, LinearLayout.LayoutParams(1, 1))
            }
        }
        dialog.show()
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.94).toInt(),
            (resources.displayMetrics.heightPixels * 0.82).toInt()
        )
        if (routerSessionView.url.isNullOrBlank()) routerSessionView.loadUrl(base)
    }

    inner class DashboardBridge {
        @JavascriptInterface
        fun getLocal(pathAndQuery: String, requestId: String) {
            if (!allowed.contains(pathAndQuery)) {
                deliver(requestId, 403, "", false, false)
                return
            }
            runOnUiThread {
                if (!routerPageReady) {
                    deliver(requestId, 0, "", false, false)
                    return@runOnUiThread
                }
                val safeUrl = JSONObject.quote(base + pathAndQuery)
                val safeId = JSONObject.quote(requestId)
                val script = """
                    (async function() {
                      try {
                        const response = await fetch($safeUrl, {
                          method: 'GET', credentials: 'include', cache: 'no-store'
                        });
                        const body = (await response.text()).slice(0, 1000000);
                        const finalUrl = response.url.toLowerCase();
                        const login = /login|auth|signin/.test(finalUrl) || /type=["']password/i.test(body);
                        SadiRouterSession.complete($safeId, response.status, body, login);
                      } catch (_) {
                        SadiRouterSession.complete($safeId, 0, '', false);
                      }
                    })();
                """.trimIndent()
                routerSessionView.evaluateJavascript(script, null)
            }
        }
    }

    inner class RouterSessionBridge {
        @JavascriptInterface
        fun complete(requestId: String, status: Int, body: String, loginRedirect: Boolean) {
            val cookiePresent = !CookieManager.getInstance().getCookie(base).isNullOrBlank()
            deliver(requestId, status, body, cookiePresent, loginRedirect)
        }
    }

    private fun deliver(id: String, status: Int, body: String, cookiePresent: Boolean, loginRedirect: Boolean) {
        val safeId = JSONObject.quote(id)
        val safeBody = JSONObject.quote(body)
        val cookieFlag = cookiePresent.toString()
        val loginFlag = loginRedirect.toString()
        runOnUiThread {
            if (::dashboardView.isInitialized) {
                dashboardView.evaluateJavascript(
                    "window.onNativeRouterResponse($safeId,$status,$safeBody,$cookieFlag,$loginFlag)", null
                )
            }
        }
    }

    override fun onDestroy() {
        if (::dashboardView.isInitialized) dashboardView.destroy()
        if (::routerSessionView.isInitialized) routerSessionView.destroy()
        super.onDestroy()
    }
}