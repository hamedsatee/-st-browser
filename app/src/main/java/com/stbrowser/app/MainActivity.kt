package com.stbrowser.app

import android.app.*
import android.os.Bundle
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.view.inputmethod.EditorInfo
import android.webkit.*
import android.widget.*
import android.text.InputType
import android.content.Intent
import android.net.Uri

class MainActivity : Activity() {
    private lateinit var root: LinearLayout
    private lateinit var address: EditText
    private lateinit var webHost: FrameLayout
    private lateinit var tabsLabel: TextView
    private val pages = mutableListOf<WebView>()
    private var active = 0
    private val prefs by lazy { getSharedPreferences("st_browser", Context.MODE_PRIVATE) }
    private val bg = Color.rgb(13, 17, 25)
    private val glass = Color.rgb(28, 36, 49)
    private val accent = Color.rgb(157, 211, 235)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.systemUiVisibility = 0
        buildShell()
        addTab("https://www.google.com")
    }

    private fun rounded(color: Int, stroke: Int = Color.TRANSPARENT): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = 28f; if (stroke != Color.TRANSPARENT) setStroke(1, stroke) }

    private fun text(value: String, size: Float, color: Int = Color.WHITE): TextView =
        TextView(this).apply { text = value; textSize = size; setTextColor(color); gravity = Gravity.CENTER; typeface = Typeface.create("sans-serif", Typeface.NORMAL) }

    private fun buildShell() {
        root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(18, 14, 18, 10); setBackgroundColor(bg) }
        val brand = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; orientation = LinearLayout.HORIZONTAL }
        brand.addView(text("ST", 27f, accent), LinearLayout.LayoutParams(0, 54, 1f))
        brand.addView(text("BROWSER  ·  PRIVATE BY DESIGN", 10f, Color.LTGRAY))
        root.addView(brand)
        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(14, 4, 8, 4); background = rounded(glass, Color.rgb(60, 75, 91)) }
        address = EditText(this).apply {
            hint = "Search or enter address"; setHintTextColor(Color.GRAY); setTextColor(Color.WHITE); textSize = 14f
            singleLine = true; inputType = InputType.TYPE_TEXT_VARIATION_URI; imeOptions = EditorInfo.IME_ACTION_GO
            setBackgroundColor(Color.TRANSPARENT); setPadding(4, 12, 4, 12)
            setOnEditorActionListener { _, action, _ -> if (action == EditorInfo.IME_ACTION_GO || action == EditorInfo.IME_ACTION_DONE) { loadAddress(address.text.toString()); true } else false }
        }
        bar.addView(address, LinearLayout.LayoutParams(0, 52, 1f))
        val go = text("↗", 22f, accent).apply { setPadding(12, 8, 8, 8); setOnClickListener { loadAddress(address.text.toString()) } }
        bar.addView(go)
        root.addView(bar, LinearLayout.LayoutParams(-1, -2).apply { topMargin = 12 })
        webHost = FrameLayout(this).apply { background = rounded(Color.rgb(18, 23, 32)); clipToOutline = true }
        root.addView(webHost, LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = 14; bottomMargin = 12 })
        val nav = LinearLayout(this).apply { gravity = Gravity.CENTER; orientation = LinearLayout.HORIZONTAL; setPadding(8, 8, 8, 8); background = rounded(glass, Color.rgb(60, 75, 91)) }
        fun navItem(label: String, action: () -> Unit, weight: Float = 1f) {
            val v = text(label, 17f, accent).apply { setOnClickListener { action() }; setPadding(4, 12, 4, 12) }
            nav.addView(v, LinearLayout.LayoutParams(0, 48, weight))
        }
        navItem("‹", { current()?.let { if (it.canGoBack()) it.goBack() } })
        navItem("›", { current()?.let { if (it.canGoForward()) it.goForward() } })
        navItem("⌂", { showHome() })
        tabsLabel = text("▢ 1", 14f, Color.WHITE)
        tabsLabel.setOnClickListener { showTabs() }
        nav.addView(tabsLabel, LinearLayout.LayoutParams(0, 48, 1f))
        navItem("⋯", { showMenu() })
        root.addView(nav)
        setContentView(root)
    }

    private fun current(): WebView? = pages.getOrNull(active)

    private fun addTab(url: String? = null) {
        val w = WebView(this)
        w.settings.javaScriptEnabled = true
        w.settings.domStorageEnabled = true
        w.settings.loadsImagesAutomatically = true
        w.settings.javaScriptCanOpenWindowsAutomatically = false
        w.settings.setSupportMultipleWindows(false)
        w.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                address.setText(url ?: "")
            }
            override fun onPageFinished(view: WebView?, url: String?) {
                address.setText(url ?: "")
                url?.let { prefs.edit().putString("last_url", it).apply() }
            }
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val uri = request?.url ?: return false
                if (uri.scheme == "http" || uri.scheme == "https") return false
                return true
            }
        }
        w.setDownloadListener { downloadUrl, userAgent, contentDisposition, mimeType, _ ->
            try {
                val request = DownloadManager.Request(Uri.parse(downloadUrl))
                request.addRequestHeader("User-Agent", userAgent)
                request.setMimeType(mimeType)
                request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                request.setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS, URLUtil.guessFileName(downloadUrl, contentDisposition, mimeType))
                (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
                Toast.makeText(this, "Download started", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) { Toast.makeText(this, "Could not start download", Toast.LENGTH_SHORT).show() }
        }
        pages.add(w); active = pages.lastIndex
        webHost.addView(w, FrameLayout.LayoutParams(-1, -1))
        showActive()
        if (url != null) w.loadUrl(url) else showHome()
    }

    private fun showActive() {
        pages.forEachIndexed { i, web -> web.visibility = if (i == active) View.VISIBLE else View.GONE }
        tabsLabel.text = "▢ ${pages.size}"
    }

    private fun loadAddress(raw: String) {
        val q = raw.trim()
        if (q.isEmpty()) return
        val engine = prefs.getString("engine", "Google") ?: "Google"
        val searchBase = when (engine) {
            "DuckDuckGo" -> "https://duckduckgo.com/?q="
            "Bing" -> "https://www.bing.com/search?q="
            else -> "https://www.google.com/search?q="
        }
        val target = if (q.contains(" ") || (!q.contains(".") && !q.startsWith("http"))) searchBase + Uri.encode(q)
            else if (q.startsWith("http://") || q.startsWith("https://")) q else "https://$q"
        current()?.loadUrl(target)
        address.clearFocus()
    }

    private fun showHome() {
        address.setText("")
        current()?.loadUrl(when (prefs.getString("engine", "Google")) { "DuckDuckGo" -> "https://duckduckgo.com"; "Bing" -> "https://www.bing.com"; else -> "https://www.google.com" })
    }

    private fun showTabs() {
        val names = pages.mapIndexed { i, w -> "${i + 1}. ${w.title ?: "New tab"}" }.toMutableList()
        names.add("+ New tab")
        AlertDialog.Builder(this).setTitle("Your tabs").setItems(names.toTypedArray()) { _, which ->
            if (which == pages.size) addTab() else { active = which; showActive(); address.setText(current()?.url ?: "") }
        }.setNegativeButton("Close current") { _, _ ->
            if (pages.size > 1) { webHost.removeView(current()); current()?.destroy(); pages.removeAt(active); active = (active - 1).coerceAtLeast(0); showActive(); address.setText(current()?.url ?: "") }
            else Toast.makeText(this, "Keep at least one tab open", Toast.LENGTH_SHORT).show()
        }.show()
    }

    private fun showMenu() {
        val items = arrayOf("New tab", "Bookmarks", "History", "Share page", "Reload", "Settings")
        AlertDialog.Builder(this).setTitle("ST Browser").setItems(items) { _, which ->
            when (which) {
                0 -> addTab()
                1 -> { val url = current()?.url ?: return@setItems; prefs.edit().putString("bookmark", url).apply(); Toast.makeText(this, "Bookmark saved", Toast.LENGTH_SHORT).show() }
                2 -> { val url = prefs.getString("last_url", "No history yet") ?: "No history yet"; AlertDialog.Builder(this).setTitle("Recent page").setMessage(url).setPositiveButton("Open") { _, _ -> loadAddress(url) }.setNegativeButton("Close", null).show() }
                3 -> { val url = current()?.url ?: return@setItems; startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url), "Share page")) }
                4 -> current()?.reload()
                5 -> showSettings()
            }
        }.show()
    }

    private fun showSettings() {
        val options = arrayOf("Search engine: Google", "Clear browsing data", "About ST Browser")
        AlertDialog.Builder(this).setTitle("Settings").setItems(options) { _, which ->
            when (which) {
                0 -> AlertDialog.Builder(this).setTitle("Search engine").setItems(arrayOf("Google", "DuckDuckGo", "Bing")) { _, choice -> prefs.edit().putString("engine", arrayOf("Google", "DuckDuckGo", "Bing")[choice]).apply() }.show()
                1 -> AlertDialog.Builder(this).setMessage("Clear cookies, cache and form data?").setPositiveButton("Clear") { _, _ -> pages.forEach { it.clearCache(true); it.clearFormData(); it.clearHistory() }; android.webkit.CookieManager.getInstance().removeAllCookies(null); Toast.makeText(this, "Browsing data cleared", Toast.LENGTH_SHORT).show() }.setNegativeButton("Cancel", null).show()
                2 -> AlertDialog.Builder(this).setTitle("ST Browser").setMessage("Version 0.1.0\nA clean, glass-inspired Android browser.").setPositiveButton("OK", null).show()
            }
        }.show()
    }

    override fun onBackPressed() {
        val w = current()
        if (w != null && w.canGoBack()) w.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        pages.forEach { it.stopLoading(); it.destroy() }
        pages.clear()
        super.onDestroy()
    }
}
