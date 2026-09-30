package com.android.innovabharat

import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout

class MainActivity : AppCompatActivity() {

    private var webview: WebView? = null
    private var mySwipeRefreshLayout: SwipeRefreshLayout? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        mySwipeRefreshLayout = findViewById(R.id.swipeContainer)
        webview = findViewById(R.id.webView)

        mySwipeRefreshLayout?.setOnRefreshListener {
            webview?.reload()
        }

        setupWebView()
        setupBackPressed()
        checkNetworkAndLoad()
    }

    private fun setupBackPressed() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webview?.canGoBack() == true) {
                    webview?.goBack()
                } else {
                    finish()
                }
            }
        })
    }

    private fun setupWebView() {
        webview?.apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            overScrollMode = WebView.OVER_SCROLL_NEVER
            webViewClient = WebViewClientDemo()
        } ?: Log.e("MainActivity", "WebView is null. Check activity_main.xml layout.")
    }

    private fun checkNetworkAndLoad() {
        if (!CheckNetwork.isInternetAvailable(this)) {
            AlertDialog.Builder(this)
                .setTitle("No internet connection")
                .setMessage("Please check your Mobile data or Wi-Fi network and try again.")
                .setPositiveButton("Retry") { dialog, _ ->
                    dialog.dismiss()
                    checkNetworkAndLoad()
                }
                .setNegativeButton("Exit") { _, _ ->
                    finish()
                }
                .setCancelable(false)
                .show()
        } else {
            webview?.loadUrl(WEBSITE_URL)
        }
    }

    private inner class WebViewClientDemo : WebViewClient() {

        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val url = request.url.toString()
            return handleUrlLoading(view, url)
        }

        @Deprecated("Deprecated in Java")
        override fun shouldOverrideUrlLoading(view: WebView, url: String): Boolean {
            return handleUrlLoading(view, url)
        }

        private fun handleUrlLoading(view: WebView, url: String): Boolean {
            return if (shouldOpenInExternalBrowser(url)) {
                openInExternalBrowser(url)
                true
            } else {
                showRedirectToast(url)
                view.loadUrl(url)
                true
            }
        }

        private fun shouldOpenInExternalBrowser(url: String): Boolean {
            return !url.startsWith(WEBSITE_URL)
        }

        private fun openInExternalBrowser(url: String) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            try {
                intent.setPackage("com.android.chrome")
                startActivity(intent)
            } catch (e: ActivityNotFoundException) {
                intent.setPackage(null)
                startActivity(intent)
            }
        }

        override fun onPageFinished(view: WebView?, url: String?) {
            super.onPageFinished(view, url)
            mySwipeRefreshLayout?.isRefreshing = false
        }

        private fun showRedirectToast(url: String) {
            Toast.makeText(this@MainActivity, "Opening: $url", Toast.LENGTH_SHORT).show()
        }
    }

    companion object {
        private const val WEBSITE_URL = "https://innovabharat.com"
    }
}

// Re-engineered CheckNetwork to support Modern API 23+ constraints alongside backwards compatibility
internal object CheckNetwork {
    private val TAG: String = CheckNetwork::class.java.simpleName

    @Suppress("DEPRECATION")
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
            val info = connectivityManager.activeNetworkInfo
            return info != null && info.isConnected
        }
    }
}
