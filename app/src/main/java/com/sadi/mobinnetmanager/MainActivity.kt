package com.sadi.mobinnetmanager

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private val base = "http://192.168.1.1"
    private val endpoints = listOf(
        "سیگنال و آیکون‌ها" to "/cgi-bin/topicons.cgi?Command=getTopIcons",
        "اطلاعات سیستم" to "/cgi-bin/systeminfo.cgi?Command=GetSetting",
        "وضعیت LTE و Wi-Fi" to "/cgi-bin/wirelessstatus.cgi?Command=GetWireless",
        "وضعیت شبکه محلی" to "/cgi-bin/laninfo.cgi?Command=getLocalNetworkStatusASP",
        "وضعیت لینک LAN" to "/cgi-bin/laninfo.cgi?Command=getLocalNetworkLinkStatus",
        "اطلاعات اینترنت و APN" to "/cgi-bin/pdn_info.cgi?Command=getPDNInfo",
        "سرعت و ترافیک" to "/cgi-bin/throughput.cgi?Command=getThroughput"
    )
    private val values = linkedMapOf<String, TextView>()
    private val logs = mutableListOf<String>()
    private lateinit var root: LinearLayout
    private lateinit var router: WebView
    private lateinit var status: TextView
    private lateinit var progress: ProgressBar
    private lateinit var readButton: Button
    private lateinit var autoRefreshButton: Button
    private var loginPanel: LinearLayout? = null
    private val dashboardVisibility = linkedMapOf<View, Int>()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var autoRefresh = false
    private val autoRefreshTask = object : Runnable {
        override fun run() {
            if (autoRefresh && !reading) startReading()
        }
    }
    private var pageReady = false
    private var reading = false
    private var index = 0

    private val fieldAliases = linkedMapOf(
        "RSRP" to listOf("INTERRSRP", "RSRP", "LTE_RSRP"),
        "RSRQ" to listOf("INTERRSRQ", "RSRQ", "LTE_RSRQ"),
        "SINR / CINR" to listOf("INTERSINR", "INTERCINR", "SINR", "CINR", "LTE_SINR"),
        "RSSI" to listOf("INTERRSSI", "RSSI", "LTE_RSSI"),
        "Cell ID" to listOf("INTERCELLID", "CELL_ID", "CELLID", "LTE_CELL_ID", "ECI"),
        "eNB ID" to listOf("INTERENBID", "ENB_ID", "ENODEB_ID", "ENBID"),
        "PCI" to listOf("INTERPCI", "PCI", "LTE_PCI"),
        "EARFCN" to listOf("INTEREARFCN", "EARFCN", "LTE_EARFCN"),
        "باند" to listOf("INTERBAND", "LTE_BAND", "BAND", "BAND_NAME"),
        "پهنای باند" to listOf("INTERBANDWIDTH", "BANDWIDTH", "LTE_BANDWIDTH"),
        "فرکانس دانلود" to listOf("INTERFREQUENCY", "DL_FREQUENCY"),
        "فرکانس آپلود" to listOf("INTERULFREQUENCY", "UL_FREQUENCY"),
        "CQI" to listOf("INTERCQI", "CQI", "LTE_CQI"),
        "TX Power" to listOf("INTERTXPWR", "TX_POWER", "TXPOWER"),
        "تجمیع فرکانس CA" to listOf("SCC_PCI", "CA", "CA_STATUS", "SCC"),
        "وضعیت اتصال LTE" to listOf("UE_STATE", "LTE_STATUS", "LTE_BRIDGE_STATUS"),
        "وضعیت USIM" to listOf("PINDATA", "NOSIMSTATE"),
        "کیفیت سیگنال" to listOf("SIGALDATA", "SIGALMAP"),
        "وضعیت رومینگ" to listOf("STATUS_ROAM", "ROAMDATA"),
        "وضعیت RRC" to listOf("STATUS_RRC"),
        "IP شبکه محلی مودم" to listOf("IPV4ADDRESS", "LAN_IP"),
        "IPv6 شبکه محلی" to listOf("IPV6ADDRESS"),
        "Subnet Mask" to listOf("IPV4NETMASK"),
        "سرعت لینک LAN" to listOf("SPEED"),
        "DNS اصلی اینترنت" to listOf("PRIM_DNS"),
        "DNS جایگزین اینترنت" to listOf("SEC_DNS"),
        "IPv6 اینترنت" to listOf("IPV6_ADDR"),
        "DNS اصلی IPv6" to listOf("IPV6_PRI_DNS"),
        "DNS جایگزین IPv6" to listOf("IPV6_SEC_DNS"),
        "مدل مودم" to listOf("PRODUCT_MODEL"),
        "نسخه سخت‌افزار" to listOf("MB_HW_VER"),
        "نسخه Firmware LTE" to listOf("LTE_FW"),
        "مدت اتصال LTE" to listOf("LTE_UP_TIME"),
        "مدت روشن بودن مودم" to listOf("UPTIME"),
        "پروفایل اینترنت" to listOf("PROFILE"),
        "وضعیت سیم‌کارت" to listOf("SIM_STATUS", "SIM_STATE"),
        "اپراتور / PLMN" to listOf("INTERPLMN", "PLMN", "OPERATOR"),
        "APN" to listOf("APN"),
        "IP اینترنت" to listOf("IPADDR", "WAN_IP", "IP_ADDRESS", "IP"),
        "سرعت دانلود" to listOf("DOWNLOAD_SPEED", "DL_RATE", "DOWNLINK"),
        "سرعت آپلود" to listOf("UPLOAD_SPEED", "UL_RATE", "UPLINK"),
        "نسخه نرم‌افزار" to listOf("FIRMWARE_VERSION", "FW_VERSION", "SOFTWARE_VERSION")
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
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(14))
            setBackgroundColor(Color.rgb(22, 20, 15))
        }
        header.addView(label("SADI MOBINNET MANAGER", 18f, GOLD, true))
        header.addView(label("پایش بومی اندروید • فقط خواندنی", 12f, MUTED))
        root.addView(header)

        val actions = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(12), dp(10), dp(12), dp(4))
        }
        val login = makeButton("ورود به مودم")
        login.setOnClickListener { showLogin() }
        readButton = makeButton("دریافت اطلاعات")
        readButton.setOnClickListener { startReading() }
        actions.addView(login, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(5) })
        actions.addView(readButton, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginStart = dp(5) })
        root.addView(actions)
        autoRefreshButton = makeButton("شروع پایش خودکار")
        autoRefreshButton.setOnClickListener {
            autoRefresh = !autoRefresh
            autoRefreshButton.text = if (autoRefresh) "توقف پایش خودکار" else "شروع پایش خودکار"
            mainHandler.removeCallbacks(autoRefreshTask)
            if (autoRefresh) startReading()
            else status.text = "پایش خودکار متوقف شد."
        }
        root.addView(autoRefreshButton, LinearLayout.LayoutParams(-1, dp(44)).apply {
            setMargins(dp(12), dp(2), dp(12), dp(4))
        })

        val inspectCell = makeButton("بررسی صفحه انتخاب سلول (فقط خواندنی)")
        inspectCell.setOnClickListener { inspectCellSelection() }
        root.addView(inspectCell, LinearLayout.LayoutParams(-1, dp(46)).apply {
            setMargins(dp(12), dp(2), dp(12), dp(6))
        })

        status = label("برای شروع، وارد پنل مودم شوید.", 13f, GOLD).apply {
            setPadding(dp(16), dp(10), dp(16), dp(10))
        }
        root.addView(status)
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = endpoints.size
            visibility = View.GONE
        }
        root.addView(progress, LinearLayout.LayoutParams(-1, dp(4)))

        val scroll = ScrollView(this)
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(24))
        }
        body.addView(section("وضعیت ارتباط"))
        body.addView(card(listOf("وضعیت مودم", "وضعیت نشست", "آخرین بررسی")))
        body.addView(section("اطلاعات شبکه و سیگنال"))
        body.addView(card(fieldAliases.keys.toList()))
        body.addView(section("گزارش درخواست‌ها"))
        val logCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setBackgroundColor(CARD)
        }
        values["گزارش"] = label("هنوز گزارشی ثبت نشده است.", 12f, MUTED)
        logCard.addView(values["گزارش"])
        body.addView(logCard)
        val copy = makeButton("کپی گزارش امن عیب‌یابی")
        copy.setOnClickListener { copyReport() }
        body.addView(copy, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(12) })
        scroll.addView(body)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)

        router = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.cacheMode = android.webkit.WebSettings.LOAD_NO_CACHE
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                    pageReady = false
                    runOnUiThread { setValue("وضعیت مودم", "در حال باز کردن پنل") }
                }
                override fun onPageFinished(view: WebView?, url: String?) {
                    pageReady = url?.startsWith(base) == true
                    runOnUiThread {
                        if (pageReady) installKeyboardBridge()
                        setValue("وضعیت مودم", if (pageReady) "پنل مودم بارگذاری شد" else "هدایت به مسیر دیگر")
                        setValue("وضعیت نشست", if (pageReady) "صفحه باز شد؛ اعتبار ورود هنوز بررسی نشده" else "در انتظار ورود")
                    }
                }
                override fun onReceivedError(view: WebView?, request: android.webkit.WebResourceRequest?, error: android.webkit.WebResourceError?) {
                    if (request?.isForMainFrame == true) {
                        pageReady = false
                        runOnUiThread { status.text = "صفحه مودم باز نشد؛ اتصال Wi-Fi به مودم را بررسی کنید." }
                    }
                }
            }
            addJavascriptInterface(RouterBridge(), "SadiNative")
        }
        root.addView(router, LinearLayout.LayoutParams(1, 1))
        setValue("وضعیت مودم", "هنوز متصل نشده")
        setValue("وضعیت نشست", "ورود انجام نشده")
        setValue("آخرین بررسی", "—")
    }

    private fun label(s: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = s
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

    private fun section(s: String) = label(s, 14f, GOLD, true).apply {
        setPadding(dp(4), dp(16), dp(4), dp(9))
    }

    private fun makeButton(s: String) = Button(this).apply {
        text = s
        isAllCaps = false
        textSize = 13f
        setTextColor(Color.rgb(22, 18, 8))
        setBackgroundColor(GOLD)
    }

    private fun card(names: List<String>): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(8), dp(14), dp(8))
            setBackgroundColor(CARD)
        }
        names.forEachIndexed { i, name ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(10), 0, dp(10))
            }
            row.addView(label(name, 12f, MUTED), LinearLayout.LayoutParams(0, -2, 1f))
            val v = label("—", 13f, TEXT, true).apply { gravity = Gravity.END }
            values[name] = v
            row.addView(v, LinearLayout.LayoutParams(0, -2, 1f))
            box.addView(row)
            if (i != names.lastIndex) box.addView(View(this).apply {
                setBackgroundColor(Color.rgb(54, 50, 40))
            }, LinearLayout.LayoutParams(-1, dp(1)))
        }
        return box
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun setValue(k: String, v: String) { values[k]?.text = v }

    private fun showLogin() {
        if (loginPanel != null) return

        // Keep login WebView in the Activity window instead of an AlertDialog window.
        // This avoids dialog-window focus/IME handoff problems on some Android keyboards.
        dashboardVisibility.clear()
        for (i in 0 until root.childCount) {
            val child = root.getChildAt(i)
            dashboardVisibility[child] = child.visibility
            child.visibility = View.GONE
        }
        (router.parent as? ViewGroup)?.removeView(router)

        router.isFocusable = true
        router.isFocusableInTouchMode = true
        router.descendantFocusability = ViewGroup.FOCUS_AFTER_DESCENDANTS
        router.clearFocus()

        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setBackgroundColor(Color.rgb(22, 20, 15))
            addView(label("ورود به پنل مودم", 16f, GOLD, true),
                LinearLayout.LayoutParams(0, -2, 1f))
            val close = makeButton("بازگشت")
            close.setOnClickListener { closeLogin() }
            addView(close, LinearLayout.LayoutParams(dp(104), dp(44)))
        }

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(9, 9, 9))
            addView(toolbar, LinearLayout.LayoutParams(-1, dp(58)))
            addView(router, LinearLayout.LayoutParams(-1, 0, 1f))
        }
        loginPanel = panel
        root.addView(panel, LinearLayout.LayoutParams(-1, -1))
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        router.requestFocus()
        if (router.url.isNullOrBlank()) {
            router.loadUrl(base)
        } else {
            router.post {
                router.requestFocusFromTouch()
                router.requestFocus()
            }
        }
    }

    private fun closeLogin() {
        val panel = loginPanel ?: return
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(router.windowToken, 0)
        (router.parent as? ViewGroup)?.removeView(router)
        root.removeView(panel)
        loginPanel = null
        dashboardVisibility.forEach { (view, visibility) ->
            if (view.parent === root) view.visibility = visibility
        }
        dashboardVisibility.clear()
        if (!isFinishing && !isDestroyed) {
            root.addView(router, LinearLayout.LayoutParams(1, 1))
        }
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING)
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (loginPanel != null) {
            closeLogin()
        } else {
            super.onBackPressed()
        }
    }

    // Forward DOM text-field focus to Android's IME without reading or logging field contents.
    private fun installKeyboardBridge() {
        if (!::router.isInitialized) return
        val js = """
            (function() {
              if (window.__sadiImeHookInstalled) return;
              window.__sadiImeHookInstalled = true;
              document.addEventListener('focusin', function(event) {
                var el = event.target;
                if (!el || !el.matches) return;
                if (el.matches('input:not([type="hidden"]), textarea, [contenteditable="true"], [role="textbox"]')) {
                  setTimeout(function() {
                    try {
                      if (window.SadiNative && SadiNative.requestKeyboard) SadiNative.requestKeyboard();
                    } catch (_) {}
                  }, 80);
                }
              }, true);
            })();
        """.trimIndent()
        router.evaluateJavascript(js, null)
    }

    private fun startReading() {
        if (reading) return
        if (!pageReady) {
            status.text = "ابتدا ورود به مودم را بزنید و صفحه پنل را باز کنید."
            return
        }
        reading = true
        index = 0
        logs.clear()
        progress.progress = 0
        progress.visibility = View.VISIBLE
        readButton.isEnabled = false
        status.text = "در حال دریافت اطلاعات؛ درخواست‌ها به‌ترتیب اجرا می‌شوند."
        requestNext()
    }

    private fun inspectCellSelection() {
        if (!pageReady) {
            status.text = "ابتدا وارد پنل مودم شوید."
            return
        }
        status.text = "در حال بررسی فقط‌خواندنی صفحه انتخاب سلول و فایل‌های وابسته..."
        val js = """
            (async function() {
              const out = { http: 0, path: '', title: '', login: false, forms: [], scripts: [], endpoints: [], codeHits: [], controls: [], initState: null, error: '' };
              try {
                const r = await fetch('/cell_selection.html', {
                  method: 'GET', credentials: 'include', cache: 'no-store'
                });
                out.http = r.status;
                out.path = new URL(r.url).pathname;
                const html = (await r.text()).slice(0, 1000000);
                const doc = new DOMParser().parseFromString(html, 'text/html');
                out.title = (doc.title || '').slice(0, 120);
                out.login = /login|auth|signin/i.test(out.path) ||
                  /type\s*=\s*["']password/i.test(html);
                if (!out.login && r.status >= 200 && r.status < 300) {
                  out.forms = Array.from(doc.forms).slice(0, 20).map(function(f) {
                    return {
                      method: (f.method || 'GET').toUpperCase(),
                      action: new URL(f.action || location.href).pathname,
                      fields: Array.from(f.elements).slice(0, 60).map(function(e) {
                        return {
                          name: (e.name || '').slice(0, 80),
                          type: (e.type || e.tagName || '').toLowerCase(),
                          value: (e.value || '').slice(0, 80),
                          checked: !!e.checked,
                          options: e.options ? Array.from(e.options).slice(0, 80).map(function(o) {
                            return { value: (o.value || '').slice(0, 80), text: (o.text || '').slice(0, 80), selected: !!o.selected };
                          }) : []
                        };
                      }).filter(function(e) { return e.name; })
                    };
                  });
                  const scriptNodes = Array.from(doc.scripts);
                  const inline = scriptNodes.filter(function(x) { return !x.src && x.textContent; })
                    .map(function(x, i) { return { name: 'inline-' + i, code: x.textContent.slice(0, 300000) }; });
                  const srcs = scriptNodes.filter(function(x) { return !!x.src; }).map(function(x) {
                    return new URL(x.src, location.href);
                  }).filter(function(u) {
                    return u.origin === location.origin && (u.pathname.startsWith('/js/') || u.pathname.startsWith('/'));
                  }).slice(0, 20);
                  const sources = inline.slice();
                  for (const u of srcs) {
                    try {
                      const sr = await fetch(u.href, { method: 'GET', credentials: 'include', cache: 'no-store' });
                      if (sr.status >= 200 && sr.status < 300) {
                        sources.push({ name: u.pathname, code: (await sr.text()).slice(0, 400000) });
                      } else {
                        out.scripts.push({ path: u.pathname, http: sr.status });
                      }
                    } catch (_) {
                      out.scripts.push({ path: u.pathname, http: 0 });
                    }
                  }
                  const found = {};
                  sources.forEach(function(src) {
                    const re = /["']([^"']{0,300}(?:\/cgi-bin\/|Command=)[^"']{0,300})["']/gi;
                    let m;
                    while ((m = re.exec(src.code)) !== null) {
                      const raw = m[1];
                      const pathMatch = raw.match(/(?:\.\/)?(\/?cgi-bin\/[A-Za-z0-9_.-]+\.cgi)/i);
                      const cmdMatch = raw.match(/[?&]Command=([A-Za-z0-9_]+)/i);
                      if (!pathMatch && !cmdMatch) continue;
                      const start = Math.max(0, m.index - 260);
                      const ctx = src.code.slice(start, Math.min(src.code.length, m.index + m[0].length + 260));
                      const upper = ctx.toUpperCase();
                      let method = 'نامشخص';
                      if (/XHRPOST|\.POST\s*\(|TYPE\s*:\s*['"]POST|METHOD\s*:\s*['"]POST/.test(upper)) method = 'POST';
                      else if (/XHRGET|\.GET\s*\(|TYPE\s*:\s*['"]GET|METHOD\s*:\s*['"]GET/.test(upper)) method = 'GET';
                      const key = (pathMatch ? pathMatch[1] : '') + '|' + (cmdMatch ? cmdMatch[1] : '');
                      found[key] = { path: pathMatch ? pathMatch[1] : '', command: cmdMatch ? cmdMatch[1] : '', method: method, source: src.name };
                    }
                  });
                  out.endpoints = Object.keys(found).map(function(k) { return found[k]; }).slice(0, 80);
                  const terms = ['cell_selection.cgi', 'GetInitState', 'name_TDD_Band', 'name_FDD_Band',
                    'name_MIX_Band', 'name_Earfcn', 'name_Freq', 'lte_Band_list'];
                  sources.forEach(function(src) {
                    terms.forEach(function(term) {
                      let pos = -1, count = 0;
                      while ((pos = src.code.indexOf(term, pos + 1)) >= 0 && count < 4) {
                        const from = Math.max(0, pos - 650);
                        const to = Math.min(src.code.length, pos + term.length + 900);
                        let snippet = src.code.slice(from, to);
                        snippet = snippet
                          .replace(/((?:stok|password|passwd|ssid|wifi[_-]?key|imei|imsi|mac)[^:=]{0,30}[:=]\s*)['"][^'"]*['"]/gi, '$1[REDACTED]')
                          .replace(/((?:stok|password|passwd|ssid|wifi[_-]?key|imei|imsi|mac)\s*=\s*)[^&\s,;]+/gi, '$1[REDACTED]')
                          .replace(/\s+/g, ' ').slice(0, 1500);
                        out.codeHits.push({ term: term, source: src.name, code: snippet });
                        count++;
                      }
                    });
                  });
                  out.scripts = out.scripts.concat(srcs.map(function(u) { return { path: u.pathname, fetched: true }; }));

                  // Read-only firmware state query; do not submit the HTML form.
                  try {
                    const stateResponse = await fetch('/cgi-bin/cell_selection.cgi?Command=GetInitState', {
                      method: 'GET', credentials: 'include', cache: 'no-store'
                    });
                    let stateBody = (await stateResponse.text()).slice(0, 100000);
                    let safeBody = stateBody;
                    try {
                      const parsed = JSON.parse(stateBody);
                      const scrub = function(value) {
                        if (Array.isArray(value)) return value.map(scrub);
                        if (value && typeof value === 'object') {
                          const clean = {};
                          Object.keys(value).forEach(function(key) {
                            if (/(stok|token|password|passwd|ssid|wifi[_-]?key|imei|imsi|mac|serial|pin|puk|msisdn)/i.test(key)) clean[key] = '[REDACTED]';
                            else clean[key] = scrub(value[key]);
                          });
                          return clean;
                        }
                        return value;
                      };
                      safeBody = JSON.stringify(scrub(parsed));
                    } catch (_) {
                      safeBody = safeBody
                        .replace(/((?:stok|token|password|passwd|ssid|wifi[_-]?key|imei|imsi|mac|serial|pin|puk|msisdn)[^:=]{0,40}[:=]\s*)["'][^"']*["']/gi, '$1"[REDACTED]"')
                        .replace(/((?:stok|token|password|passwd|ssid|wifi[_-]?key|imei|imsi|mac|serial|pin|puk|msisdn)\s*=\s*)[^&\s,;]+/gi, '$1[REDACTED]');
                    }
                    out.initState = {
                      http: stateResponse.status,
                      contentType: (stateResponse.headers.get('content-type') || '').slice(0, 100),
                      body: safeBody.slice(0, 12000)
                    };
                  } catch (stateError) {
                    out.initState = { http: 0, body: '', error: String(stateError).slice(0, 120) };
                  }
                }
              } catch (e) {
                out.error = String(e).slice(0, 160);
              }
              SadiNative.inspectionComplete(JSON.stringify(out));
            })();
        """.trimIndent()
        router.evaluateJavascript(js, null)
    }

    private fun copyInspectionReport(report: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("SADI firmware inspection", report))
        status.text = "گزارش خلاصه بررسی firmware کپی شد."
    }

    private fun requestNext() {
        if (index >= endpoints.size) {
            reading = false
            progress.visibility = View.GONE
            readButton.isEnabled = true
            setValue("آخرین بررسی", SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()))
            status.text = if (logs.any { it.contains("پاسخ دریافت شد") }) "بررسی تمام شد؛ اطلاعات موجود نمایش داده شد."
                else "پاسخ قابل استفاده‌ای دریافت نشد؛ گزارش امن را کپی کنید."
            if (autoRefresh) mainHandler.postDelayed(autoRefreshTask, 10000L)
            return
        }
        val item = endpoints[index]
        status.text = "در حال بررسی: " + item.first
        val quotedUrl = JSONObject.quote(base + item.second)
        val current = index
        val js = """
            (async function() {
              try {
                const r = await fetch($quotedUrl, {method:'GET', credentials:'include', cache:'no-store'});
                const b = (await r.text()).slice(0, 1000000);
                const login = /login|auth|signin/i.test(r.url || '') || /type\s*=\s*["']password/i.test(b);
                SadiNative.complete($current, r.status, b, login);
              } catch(e) { SadiNative.complete($current, 0, '', false); }
            })();
        """.trimIndent()
        router.evaluateJavascript(js, null)
    }

    inner class RouterBridge {
        @JavascriptInterface
        fun requestKeyboard() {
            runOnUiThread {
                if (!::router.isInitialized || isFinishing || isDestroyed) return@runOnUiThread
                router.isFocusable = true
                router.isFocusableInTouchMode = true
                router.requestFocusFromTouch()
                router.requestFocus()
                mainHandler.post {
                    if (!isFinishing && !isDestroyed && loginPanel != null) {
                        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                        imm.showSoftInput(router, InputMethodManager.SHOW_IMPLICIT)
                    }
                }
            }
        }

        @JavascriptInterface
        fun inspectionComplete(result: String) {
            runOnUiThread {
                val report = try {
                    val o = JSONObject(result)
                    val b = StringBuilder()
                    b.append("صفحه: ").append(o.optString("path", "—")).append('\n')
                    b.append("HTTP: ").append(o.optInt("http", 0)).append('\n')
                    b.append("عنوان: ").append(o.optString("title", "—")).append('\n')
                    if (o.optBoolean("login")) {
                        b.append("نتیجه: نشست معتبر نیست؛ ابتدا دوباره وارد پنل شوید.")
                    } else {
                        val forms = o.optJSONArray("forms") ?: JSONArray()
                        b.append("فرم‌ها: ").append(forms.length()).append('\n')
                        for (i in 0 until forms.length()) {
                            val form = forms.optJSONObject(i) ?: continue
                            b.append("فرم ").append(i + 1).append(": ")
                                .append(form.optString("method")).append(' ')
                                .append(form.optString("action")).append('\n')
                            val fields = form.optJSONArray("fields") ?: JSONArray()
                            for (j in 0 until fields.length()) {
                                val field = fields.optJSONObject(j) ?: continue
                                b.append("  فیلد: ").append(field.optString("name"))
                                    .append(" [").append(field.optString("type")).append("]")
                                    .append(" value=").append(field.optString("value"))
                                    .append(" checked=").append(field.optBoolean("checked")).append('\n')
                                val options = field.optJSONArray("options") ?: JSONArray()
                                for (k in 0 until options.length()) {
                                    val option = options.optJSONObject(k) ?: continue
                                    b.append("    گزینه: ").append(option.optString("value"))
                                        .append(" | ").append(option.optString("text"))
                                        .append(" | selected=").append(option.optBoolean("selected")).append('\n')
                                }
                            }
                        }
                        val endpoints = o.optJSONArray("endpoints") ?: JSONArray()
                        b.append("مسیرهای API استخراج‌شده: ").append(endpoints.length()).append('\n')
                        for (i in 0 until endpoints.length()) {
                            val ep = endpoints.optJSONObject(i) ?: continue
                            b.append("• ").append(ep.optString("method")).append(' ')
                                .append(ep.optString("path"))
                            if (ep.optString("command").isNotBlank()) {
                                b.append(" ?Command=").append(ep.optString("command"))
                            }
                            b.append("  [").append(ep.optString("source")).append("]\n")
                        }
                        val initState = o.optJSONObject("initState")
                        if (initState != null) {
                            b.append("فرمان خواندنی GetInitState: HTTP ")
                                .append(initState.optInt("http", 0))
                                .append(" | ").append(initState.optString("contentType")).append('\n')
                            val stateBody = initState.optString("body")
                            if (stateBody.isNotBlank()) b.append("پاسخ پاک‌سازی‌شده GetInitState: ")
                                .append(stateBody.take(12000)).append('\n')
                            val stateError = initState.optString("error")
                            if (stateError.isNotBlank()) b.append("خطای GetInitState: ").append(stateError).append('\n')
                        }
                        val scripts = o.optJSONArray("scripts") ?: JSONArray()
                        b.append("فایل‌های JS بررسی‌شده: ").append(scripts.length()).append('\n')
                        val codeHits = o.optJSONArray("codeHits") ?: JSONArray()
                        b.append("قطعه‌کدهای مرتبط با انتخاب سلول: ").append(codeHits.length()).append('\n')
                        for (i in 0 until minOf(codeHits.length(), 32)) {
                            val hit = codeHits.optJSONObject(i) ?: continue
                            b.append("--- ").append(hit.optString("term"))
                                .append(" [").append(hit.optString("source")).append("] ---\n")
                            b.append(hit.optString("code")).append('\n')
                        }
                        val err = o.optString("error")
                        if (err.isNotBlank()) b.append("خطا: ").append(err).append('\n')
                        b.append("\nهیچ فرم یا فرمانی اجرا نشد؛ فقط درخواست‌های GET برای خواندن صفحه و فایل‌های JS ارسال شد.")
                    }
                    b.toString()
                } catch (_: Exception) {
                    "پاسخ بررسی firmware قابل پردازش نبود."
                }
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("گزارش بررسی صفحه انتخاب سلول")
                    .setMessage(report)
                    .setPositiveButton("کپی گزارش") { _, _ -> copyInspectionReport(report) }
                    .setNegativeButton("بستن", null)
                    .show()
                status.text = "بررسی خواندنی صفحه انتخاب سلول تمام شد."
            }
        }

        @JavascriptInterface
        fun complete(i: Int, code: Int, body: String, login: Boolean) {
            runOnUiThread {
                if (!reading || i != index || i !in endpoints.indices) return@runOnUiThread
                val parsed = if (!login && code in 200..299) parseBody(body) else emptyMap()
                val message = when {
                    login -> "به صفحه ورود هدایت شد؛ نشست معتبر تشخیص داده نشد"
                    code == 0 -> "خطای شبکه یا اجرای درخواست"
                    code !in 200..299 -> "پاسخ HTTP " + code
                    parsed.isEmpty() -> "پاسخ HTTP " + code + "؛ داده قابل استخراج نبود"
                    else -> "پاسخ دریافت شد (HTTP " + code + ")"
                }
                logs.add(endpoints[i].first + ": " + message)
                if (parsed.isNotEmpty()) applyValues(parsed)
                values["گزارش"]?.text = logs.joinToString("\n")
                progress.progress = i + 1
                index++
                requestNext()
            }
        }
    }

    private fun parseBody(body: String): Map<String, String> {
        val out = linkedMapOf<String, String>()
        if (body.isBlank()) return out
        try { flatten(JSONObject(body), out) } catch (_: Exception) {
            try {
                val arr = JSONArray(body)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    flatten(obj, out)
                }
            } catch (_: Exception) { }
        }
        val xml = Regex("<([A-Za-z_][A-Za-z0-9_.:-]*)\\b[^>]*>([^<]*)</\\1>", RegexOption.IGNORE_CASE)
        xml.findAll(body).forEach {
            val value = it.groupValues[2].trim()
            if (value.isNotEmpty()) out[normalize(it.groupValues[1])] = value
        }
        return out
    }

    private fun flatten(obj: JSONObject, out: MutableMap<String, String>) {
        val it = obj.keys()
        while (it.hasNext()) {
            val key = it.next()
            when (val v = obj.opt(key)) {
                is JSONObject -> flatten(v, out)
                is JSONArray -> Unit
                JSONObject.NULL -> Unit
                null -> Unit
                else -> out[normalize(key)] = v.toString()
            }
        }
    }

    private fun normalize(s: String) = s.uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "")

    private fun applyValues(data: Map<String, String>) {
        fieldAliases.forEach { entry ->
            var found = entry.value.firstNotNullOfOrNull { data[normalize(it)]?.takeIf(String::isNotBlank) }
            val secondary = when (entry.key) {
                "PCI" -> data[normalize("SCC_PCI")]
                "EARFCN" -> data[normalize("SCC_EARFCN")]
                "پهنای باند" -> data[normalize("SCC_BANDWIDTH")]
                "RSRP" -> data[normalize("SCC_RSRP")]
                "RSRQ" -> data[normalize("SCC_RSRQ")]
                "RSSI" -> data[normalize("SCC_RSSI")]
                "SINR / CINR" -> data[normalize("SCC_CINR")]
                else -> null
            }
            if (secondary != null && secondary.isNotBlank() && !secondary.equals("NONE", true)) {
                found = listOfNotNull(found, secondary).joinToString(" / ")
            }
            if (entry.key == "تجمیع فرکانس CA" && found != null) {
                found = if (found.equals("NONE", true)) "غیرفعال" else "فعال"
            }
            if (found != null) {
                val display = when (entry.key) {
                    "سرعت دانلود", "سرعت آپلود" -> {
                        // The MN-6200D reference UI treats dl_rate/ul_rate as bytes per second.
                        val bytesPerSecond = found.toDoubleOrNull()
                        if (bytesPerSecond != null && bytesPerSecond >= 0.0) {
                            String.format(
                                Locale.US,
                                "%.2f kbit/s  (%.2f kB/s)",
                                bytesPerSecond * 8.0 / 1000.0,
                                bytesPerSecond / 1000.0
                            )
                        } else "$found (واحد نامشخص)"
                    }
                    "پهنای باند" -> {
                        found.split(" / ").joinToString(" / ") { raw ->
                            val khz = raw.trim().toDoubleOrNull()
                            if (khz != null) String.format(Locale.US, "%.1f MHz", khz / 1000.0) else raw
                        }
                    }
                    "فرکانس دانلود", "فرکانس آپلود" -> "$found MHz"
                    "RSRP", "RSSI" -> "$found dBm"
                    "RSRQ", "SINR / CINR" -> "$found dB"
                    "TX Power" -> "$found dBm"
                    "PCI", "EARFCN" -> found
                    else -> found
                }
                values[entry.key]?.text = display
            }
        }
        setValue("وضعیت مودم", "داده از مودم دریافت شد")
    }

    private fun copyReport() {
        val report = buildString {
            appendLine("SADI Mobinnet Manager — گزارش امن")
            appendLine("نسخه: Android Native V2")
            appendLine("زمان: " + SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date()))
            logs.forEach { appendLine("• " + it) }
            append("پاسخ خام، مقادیر حساس، کوکی و توکن نشست در این گزارش وجود ندارد.")
        }
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("SADI diagnostic report", report))
        status.text = "گزارش امن عیب‌یابی کپی شد."
    }

    override fun onDestroy() {
        autoRefresh = false
        mainHandler.removeCallbacks(autoRefreshTask)
        if (::router.isInitialized) router.destroy()
        super.onDestroy()
    }

    companion object {
        private val GOLD = Color.rgb(212, 175, 55)
        private val CARD = Color.rgb(25, 24, 20)
        private val TEXT = Color.rgb(238, 234, 221)
        private val MUTED = Color.rgb(164, 157, 139)
    }
}
