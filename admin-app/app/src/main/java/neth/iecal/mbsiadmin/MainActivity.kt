package neth.iecal.mbsiadmin

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout

/**
 * MBSI Admin: a thin wrapper that opens the Curbox/MBSI admin web panel on a phone,
 * so the admin can manage devices from a phone as well. All management logic stays on
 * the server; this app only shows its page. The server address is asked once and saved.
 */
class MainActivity : Activity() {

    private lateinit var webView: WebView
    private var loaded = false

    private val prefs by lazy { getSharedPreferences(PREFS, Context.MODE_PRIVATE) }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = FrameLayout(this)
        root.layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        webView = WebView(this)
        root.addView(webView)
        setContentView(root)

        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.settings.databaseEnabled = true
        webView.webChromeClient = WebChromeClient()
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                loaded = true
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (request?.isForMainFrame == true) askForAddress(showError = true)
            }
        }

        val saved = savedUrl()
        if (saved.isEmpty()) {
            askForAddress(showError = false)
        } else {
            webView.loadUrl(saved)
        }
    }

    private fun savedUrl(): String = prefs.getString(KEY_URL, "").orEmpty()

    private fun askForAddress(showError: Boolean) {
        if (isFinishing) return
        val input = EditText(this).apply {
            setText(savedUrl().ifEmpty { DEFAULT_URL })
            setSelection(text.length)
            val pad = (16 * resources.displayMetrics.density).toInt()
            setPadding(pad, pad, pad, pad)
        }
        val message = if (showError) getString(R.string.unreachable)
        else getString(R.string.address_message)

        AlertDialog.Builder(this)
            .setTitle(R.string.address_title)
            .setMessage(message)
            .setView(input)
            .setCancelable(loaded)
            .setPositiveButton(R.string.open) { _, _ ->
                val url = normalizeUrl(input.text?.toString().orEmpty())
                if (url.isEmpty()) {
                    askForAddress(showError = true)
                } else {
                    prefs.edit().putString(KEY_URL, url).apply()
                    loaded = false
                    webView.loadUrl(url)
                }
            }
            .setNegativeButton(android.R.string.cancel) { _, _ ->
                if (!loaded) finish()
            }
            .show()
    }

    /** Accepts "host", "host:port" or a full URL; defaults to https for a domain name. */
    private fun normalizeUrl(raw: String): String {
        var s = raw.trim()
        if (s.isEmpty()) return ""
        if (!s.startsWith("http://") && !s.startsWith("https://")) {
            s = "https://$s"
        }
        while (s.endsWith("/")) s = s.dropLast(1)
        return s
    }

    @Deprecated("Deprecated in Java")
    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (webView.canGoBack()) webView.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        if (this::webView.isInitialized) webView.destroy()
        super.onDestroy()
    }

    companion object {
        private const val PREFS = "mbsi_admin"
        private const val KEY_URL = "server_url"
        const val DEFAULT_URL = "https://mbsi-server.onrender.com"
    }
}
