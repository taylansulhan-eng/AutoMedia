package com.automedia.app

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.switchmaterial.SwitchMaterial
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var leftSidebar: LinearLayout
    private lateinit var browserContainer: LinearLayout
    private lateinit var addressBarLayout: LinearLayout
    private lateinit var mirrorContainer: LinearLayout
    private lateinit var shortcutsContainer: ScrollView
    private lateinit var shortcutsList: LinearLayout
    private lateinit var etUrl: EditText
    private lateinit var btnExitFullscreen: ImageButton
    private lateinit var switchDimScreen: SwitchMaterial
    private lateinit var tvMirrorStatus: TextView

    private lateinit var projectionManager: MediaProjectionManager
    private lateinit var mediaSession: MediaSessionCompat
    private var originalBrightness: Float = -1f

    private val screenCaptureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK && result.data != null) {
            val serviceIntent = Intent(this, ScreenMirrorService::class.java).apply {
                putExtra("RESULT_CODE", result.resultCode)
                putExtra("DATA", result.data)
            }
            startForegroundService(serviceIntent)
            tvMirrorStatus.text = "Durum: Ekran Yansıtma Aktif • Direksiyon Kumandası: Aktif"
            if (switchDimScreen.isChecked) {
                setScreenDimmed(true)
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        projectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager

        bindViews()
        setupWebView()
        setupMediaSession()
        setupListeners()
        loadShortcuts()

        // Başlangıçta YouTube Premium açılır
        showBrowserMode(showAddressBar = false)
        webView.loadUrl("https://m.youtube.com")
    }

    private fun bindViews() {
        webView = findViewById(R.id.webView)
        leftSidebar = findViewById(R.id.leftSidebar)
        browserContainer = findViewById(R.id.browserContainer)
        addressBarLayout = findViewById(R.id.addressBarLayout)
        mirrorContainer = findViewById(R.id.mirrorContainer)
        shortcutsContainer = findViewById(R.id.shortcutsContainer)
        shortcutsList = findViewById(R.id.shortcutsList)
        etUrl = findViewById(R.id.etUrl)
        btnExitFullscreen = findViewById(R.id.btnExitFullscreen)
        switchDimScreen = findViewById(R.id.switchDimScreen)
        tvMirrorStatus = findViewById(R.id.tvMirrorStatus)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        // YouTube Premium ve site oturumlarını kalıcı sakla
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            useWideViewPort = true
            loadWithOverviewMode = true
        }
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                if (!url.isNullOrEmpty()) {
                    etUrl.setText(url)
                }
            }
        }
        webView.webChromeClient = WebChromeClient()
    }

    // Direksiyon kumandası desteği (MediaSessionCompat)
    private fun setupMediaSession() {
        mediaSession = MediaSessionCompat(this, "AutoMediaSession").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() {
                    webView.evaluateJavascript("document.querySelector('video')?.play();", null)
                }

                override fun onPause() {
                    webView.evaluateJavascript("document.querySelector('video')?.pause();", null)
                }

                override fun onSkipToNext() {
                    webView.evaluateJavascript("document.querySelector('.ytm-next-button, .ytp-next-button')?.click();", null)
                }

                override fun onSkipToPrevious() {
                    webView.evaluateJavascript("document.querySelector('.ytm-prev-button, .ytp-prev-button')?.click();", null)
                }
            })
            val state = PlaybackStateCompat.Builder()
                .setActions(
                    PlaybackStateCompat.ACTION_PLAY or
                        PlaybackStateCompat.ACTION_PAUSE or
                        PlaybackStateCompat.ACTION_PLAY_PAUSE or
                        PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
                        PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS
                )
                .setState(PlaybackStateCompat.STATE_PLAYING, 0, 1.0f)
                .build()
            setPlaybackState(state)
            isActive = true
        }
    }

    private fun setupListeners() {
        findViewById<Button>(R.id.btnYoutube).setOnClickListener {
            setScreenDimmed(false)
            showBrowserMode(showAddressBar = false)
            webView.loadUrl("https://m.youtube.com")
        }

        findViewById<Button>(R.id.btnWeb).setOnClickListener {
            setScreenDimmed(false)
            showBrowserMode(showAddressBar = true)
            if (webView.url.isNullOrEmpty() || webView.url!!.contains("youtube.com")) {
                webView.loadUrl("https://www.google.com")
            }
        }

        findViewById<Button>(R.id.btnMirror).setOnClickListener {
            browserContainer.visibility = View.GONE
            shortcutsContainer.visibility = View.GONE
            mirrorContainer.visibility = View.VISIBLE
        }

        findViewById<Button>(R.id.btnShortcuts).setOnClickListener {
            setScreenDimmed(false)
            browserContainer.visibility = View.GONE
            mirrorContainer.visibility = View.GONE
            shortcutsContainer.visibility = View.VISIBLE
            loadShortcuts()
        }

        findViewById<Button>(R.id.btnStartMirror).setOnClickListener {
            screenCaptureLauncher.launch(projectionManager.createScreenCaptureIntent())
        }

        switchDimScreen.setOnCheckedChangeListener { _, isChecked ->
            setScreenDimmed(isChecked)
        }

        findViewById<ImageButton>(R.id.btnBack).setOnClickListener {
            if (webView.canGoBack()) webView.goBack()
        }

        findViewById<ImageButton>(R.id.btnForward).setOnClickListener {
            if (webView.canGoForward()) webView.goForward()
        }

        findViewById<ImageButton>(R.id.btnRefresh).setOnClickListener {
            webView.reload()
        }

        findViewById<ImageButton>(R.id.btnFullscreen).setOnClickListener {
            leftSidebar.visibility = View.GONE
            addressBarLayout.visibility = View.GONE
            btnExitFullscreen.visibility = View.VISIBLE
        }

        btnExitFullscreen.setOnClickListener {
            leftSidebar.visibility = View.VISIBLE
            btnExitFullscreen.visibility = View.GONE
        }

        findViewById<Button>(R.id.btnGoUrl).setOnClickListener { navigateToUrl() }
        etUrl.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO) {
                navigateToUrl()
                true
            } else false
        }

        findViewById<Button>(R.id.btnAddShortcut).setOnClickListener {
            showAddShortcutDialog()
        }
    }

    private fun showBrowserMode(showAddressBar: Boolean) {
        mirrorContainer.visibility = View.GONE
        shortcutsContainer.visibility = View.GONE
        browserContainer.visibility = View.VISIBLE
        addressBarLayout.visibility = if (showAddressBar) View.VISIBLE else View.GONE
    }

    private fun navigateToUrl() {
        var url = etUrl.text.toString().trim()
        if (url.isEmpty()) return
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            url = "https://$url"
        }
        webView.loadUrl(url)
    }

    private fun setScreenDimmed(dim: Boolean) {
        val params = window.attributes
        if (dim) {
            if (originalBrightness < 0f) originalBrightness = params.screenBrightness
            params.screenBrightness = 0.01f
        } else {
            params.screenBrightness = originalBrightness
        }
        window.attributes = params
    }

    private fun showAddShortcutDialog() {
        val currentUrl = webView.url ?: "https://www.google.com"
        val currentTitle = webView.title ?: "Kısayol"

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 0)
        }
        val inputName = EditText(this).apply {
            hint = "Kısayol Adı"
            setText(currentTitle)
        }
        val inputUrl = EditText(this).apply {
            hint = "https://..."
            setText(currentUrl)
        }
        layout.addView(inputName)
        layout.addView(inputUrl)

        AlertDialog.Builder(this)
            .setTitle("Kısayol Ekle")
            .setView(layout)
            .setPositiveButton("Kaydet") { _, _ ->
                saveShortcut(inputName.text.toString().trim(), inputUrl.text.toString().trim())
            }
            .setNegativeButton("İptal", null)
            .show()
    }

    private fun saveShortcut(name: String, url: String) {
        if (name.isEmpty() || url.isEmpty()) return
        val prefs = getSharedPreferences("automedia_prefs", Context.MODE_PRIVATE)
        val array = JSONArray(prefs.getString("shortcuts", "[]"))
        val obj = JSONObject().apply {
            put("name", name)
            put("url", if (url.startsWith("http")) url else "https://$url")
        }
        array.put(obj)
        prefs.edit().putString("shortcuts", array.toString()).apply()
        Toast.makeText(this, "Kısayol eklendi", Toast.LENGTH_SHORT).show()
    }

    private fun deleteShortcut(index: Int) {
        val prefs = getSharedPreferences("automedia_prefs", Context.MODE_PRIVATE)
        val array = JSONArray(prefs.getString("shortcuts", "[]"))
        val newArray = JSONArray()
        for (i in 0 until array.length()) {
            if (i != index) newArray.put(array.get(i))
        }
        prefs.edit().putString("shortcuts", newArray.toString()).apply()
        loadShortcuts()
    }

    private fun loadShortcuts() {
        shortcutsList.removeAllViews()
        val prefs = getSharedPreferences("automedia_prefs", Context.MODE_PRIVATE)
        val array = JSONArray(prefs.getString("shortcuts", "[]"))

        if (array.length() == 0) {
            val emptyText = TextView(this).apply {
                text = "Henüz kısayol eklenmedi. Web Tarayıcı'da '+ Kısayol' butonunu kullanabilirsiniz."
                setTextColor(0xFFAAAAAA.toInt())
                textSize = 16f
            }
            shortcutsList.addView(emptyText)
            return
        }

        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val name = obj.getString("name")
            val url = obj.getString("url")

            val btn = MaterialButton(this).apply {
                text = "$name\n$url"
                isAllCaps = false
                setOnClickListener {
                    showBrowserMode(showAddressBar = true)
                    webView.loadUrl(url)
                }
                setOnLongClickListener {
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("Kısayolu Sil")
                        .setMessage("'$name' kısayolu silinsin mi?")
                        .setPositiveButton("Sil") { _, _ -> deleteShortcut(i) }
                        .setNegativeButton("İptal", null)
                        .show()
                    true
                }
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 16
            }
            shortcutsList.addView(btn, lp)
        }
    }

    override fun onDestroy() {
        mediaSession.release()
        super.onDestroy()
    }
}
