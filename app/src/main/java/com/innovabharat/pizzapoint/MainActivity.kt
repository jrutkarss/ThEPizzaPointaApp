package com.innovabharat.pizzapoint

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.View
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout

class MainActivity : AppCompatActivity() {

    private var webview: WebView? = null
    private var mySwipeRefreshLayout: SwipeRefreshLayout? = null
    private var progressBar: ProgressBar? = null
    private var splashOverlay: LinearLayout? = null
    private var fullScreenContainer: FrameLayout? = null
    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var isNetworkDialogShowing = false
    private var isSplashHidden = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Enable edge-to-edge layout
        WindowCompat.setDecorFitsSystemWindows(window, false)

        setContentView(R.layout.activity_main)

        // Adjust light status bar icon appearance
        WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = true

        mySwipeRefreshLayout = findViewById(R.id.swipeContainer)
        webview = findViewById(R.id.webView)
        progressBar = findViewById(R.id.progressBar)
        splashOverlay = findViewById(R.id.splashOverlay)
        fullScreenContainer = findViewById(R.id.fullScreenContainer)

        // Apply Window Insets padding safely without layout recursion
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.rootView)) { _, insets ->
            val statusBarInset = insets.getInsets(WindowInsetsCompat.Type.statusBars())
            val navBarInset = insets.getInsets(WindowInsetsCompat.Type.navigationBars())

            if (mySwipeRefreshLayout?.paddingTop != statusBarInset.top ||
                mySwipeRefreshLayout?.paddingBottom != navBarInset.bottom) {
                mySwipeRefreshLayout?.setPadding(0, statusBarInset.top, 0, navBarInset.bottom)
            }
            if (progressBar?.paddingTop != statusBarInset.top) {
                progressBar?.setPadding(0, statusBarInset.top, 0, 0)
            }
            insets
        }

        // Only allow swipe refresh when webview is at the very top
        mySwipeRefreshLayout?.setOnChildScrollUpCallback { _, _ ->
            webview?.canScrollVertically(-1) == true
        }

        mySwipeRefreshLayout?.setOnRefreshListener {
            if (CheckNetwork.isInternetAvailable(this)) {
                webview?.reload()
            } else {
                mySwipeRefreshLayout?.isRefreshing = false
                showNoInternetDialog()
            }
        }

        setupWebView()
        setupBackPressed()
        checkNetworkAndLoad()

        // Safety timeout to dismiss splash overlay
        Handler(Looper.getMainLooper()).postDelayed({
            hideSplashOverlay()
        }, 3000)
    }

    private fun hideSplashOverlay() {
        if (isSplashHidden) return
        isSplashHidden = true
        splashOverlay?.visibility = View.GONE
    }

    private fun setupBackPressed() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (customView != null) {
                    // Exit full-screen video
                    (webview?.webChromeClient as? WebChromeClientDemo)?.onHideCustomView()
                } else if (webview?.canGoBack() == true) {
                    webview?.goBack()
                } else {
                    finish()
                }
            }
        })
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        webview?.apply {
            // Cookie Management
            val cookieManager = CookieManager.getInstance()
            cookieManager.setAcceptCookie(true)
            cookieManager.setAcceptThirdPartyCookies(this, true)

            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                useWideViewPort = true
                loadWithOverviewMode = true
                javaScriptCanOpenWindowsAutomatically = true
                allowFileAccess = true
                allowContentAccess = true
                loadsImagesAutomatically = true
                blockNetworkImage = false

                cacheMode = WebSettings.LOAD_DEFAULT
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                setGeolocationEnabled(false)

                // Clean User Agent for CDN fast cache
                val defaultUa = userAgentString
                if (defaultUa != null) {
                    userAgentString = defaultUa.replace("; wv", "")
                }
            }
            overScrollMode = WebView.OVER_SCROLL_NEVER
            webViewClient = WebViewClientDemo()
            webChromeClient = WebChromeClientDemo()
        } ?: Log.e("MainActivity", "WebView is null. Check activity_main.xml layout.")
    }

    private fun checkNetworkAndLoad() {
        if (!CheckNetwork.isInternetAvailable(this)) {
            showNoInternetDialog()
        } else {
            if (webview?.url.isNullOrEmpty() || webview?.url == "about:blank") {
                webview?.loadUrl(WEBSITE_URL)
            }
        }
    }

    private fun showNoInternetDialog() {
        if (isNetworkDialogShowing) return
        isNetworkDialogShowing = true

        AlertDialog.Builder(this)
            .setTitle("No Internet Connection")
            .setMessage("Please turn on Mobile Data or Wi-Fi to load The Pizza Point.")
            .setPositiveButton("Open Settings") { dialog, _ ->
                dialog.dismiss()
                isNetworkDialogShowing = false
                openNetworkSettings()
            }
            .setNeutralButton("Retry") { dialog, _ ->
                dialog.dismiss()
                isNetworkDialogShowing = false
                checkNetworkAndLoad()
            }
            .setNegativeButton("Exit") { _, _ ->
                isNetworkDialogShowing = false
                finish()
            }
            .setCancelable(false)
            .show()
    }

    private fun openNetworkSettings() {
        try {
            startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
        } catch (_: Exception) {
            try {
                startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
            } catch (_: Exception) {
                // Fallback
            }
        }
    }

    override fun onResume() {
        super.onResume()
        webview?.onResume()
    }

    override fun onPause() {
        super.onPause()
        webview?.onPause()
    }

    override fun onDestroy() {
        webview?.apply {
            loadUrl("about:blank")
            stopLoading()
            webChromeClient = null
            webViewClient = WebViewClient()
            destroy()
        }
        webview = null
        super.onDestroy()
    }

    private inner class WebViewClientDemo : WebViewClient() {

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val url = request.url.toString()
            return handleUrlLoading(url)
        }

        @Deprecated("Deprecated in Java")
        override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean {
            return handleUrlLoading(url)
        }

        private fun handleUrlLoading(url: String): Boolean {
            val uri = Uri.parse(url)
            val scheme = uri.scheme?.lowercase()

            if (scheme != null && scheme != "http" && scheme != "https") {
                openExternalApp(url)
                return true
            }

            return false
        }

        private fun openExternalApp(url: String) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                startActivity(intent)
            } catch (e: ActivityNotFoundException) {
                Log.e("MainActivity", "No app found to handle URL: $url", e)
            }
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            super.onPageFinished(view, url)
            mySwipeRefreshLayout?.isRefreshing = false
            progressBar?.visibility = View.GONE
            hideSplashOverlay()
        }

        override fun onReceivedError(
            view: WebView?,
            request: WebResourceRequest?,
            error: WebResourceError?
        ) {
            super.onReceivedError(view, request, error)
            mySwipeRefreshLayout?.isRefreshing = false
            progressBar?.visibility = View.GONE
            hideSplashOverlay()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && request?.isForMainFrame == true) {
                Log.e("MainActivity", "WebView error: ${error?.description} (${error?.errorCode})")
                if (!CheckNetwork.isInternetAvailable(this@MainActivity)) {
                    showNoInternetDialog()
                }
            }
        }

        @SuppressLint("WebViewClientOnReceivedSslError")
        override fun onReceivedSslError(
            view: WebView?,
            handler: SslErrorHandler?,
            error: SslError?
        ) {
            Log.w("MainActivity", "SSL error: $error")
            handler?.cancel()
        }
    }

    private inner class WebChromeClientDemo : WebChromeClient() {

        override fun onProgressChanged(view: WebView?, newProgress: Int) {
            if (newProgress >= 65) {
                hideSplashOverlay()
            }
            if (newProgress < 100) {
                progressBar?.visibility = View.VISIBLE
                progressBar?.progress = newProgress
            } else {
                progressBar?.visibility = View.GONE
                mySwipeRefreshLayout?.isRefreshing = false
            }
            super.onProgressChanged(view, newProgress)
        }

        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
            if (customView != null) {
                onHideCustomView()
                return
            }
            customView = view
            customViewCallback = callback
            fullScreenContainer?.addView(view)
            fullScreenContainer?.visibility = View.VISIBLE
            mySwipeRefreshLayout?.visibility = View.GONE
        }

        override fun onHideCustomView() {
            fullScreenContainer?.visibility = View.GONE
            fullScreenContainer?.removeAllViews()
            customView = null
            customViewCallback?.onCustomViewHidden()
            customViewCallback = null
            mySwipeRefreshLayout?.visibility = View.VISIBLE
        }
    }

    companion object {
        private const val WEBSITE_URL = "https://thepizzapoint.in/"
    }
}

internal object CheckNetwork {
    fun isInternetAvailable(context: Context): Boolean {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val network = connectivityManager.activeNetwork ?: return false
            val activeNetwork = connectivityManager.getNetworkCapabilities(network) ?: return false
            return when {
                activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> true
                activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> true
                activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> true
                else -> false
            }
        } else {
            @Suppress("DEPRECATION")
            val info = connectivityManager.activeNetworkInfo
            return info != null && info.isConnected
        }
    }
}