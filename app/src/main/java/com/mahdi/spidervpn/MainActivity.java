package com.mahdi.spidervpn;

import android.app.Activity;
import android.content.Intent;
import android.net.VpnService;
import android.os.Build;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebChromeClient;
import android.webkit.ConsoleMessage;
import android.util.Log;

public class MainActivity extends Activity {

    private static final int VPN_REQUEST_CODE = 4109;
    private WebView webView;
    private String pendingConfig;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        webView = new WebView(this);
        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);
        webView.addJavascriptInterface(new SpiderBridge(), "SpiderNative");
        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onConsoleMessage(ConsoleMessage message) {
                Log.d("SpiderVPN", message.message());
                return true;
            }
        });

        setContentView(webView);
        webView.loadUrl("file:///android_asset/index.html");
    }

    private void requestVpnPermission(String shareLink) {
        if (shareLink == null || shareLink.trim().isEmpty()) {
            setNativeStatus("error", "Configuration is empty");
            return;
        }

        Intent permissionIntent = VpnService.prepare(this);
        if (permissionIntent != null) {
            pendingConfig = shareLink;
            startActivityForResult(permissionIntent, VPN_REQUEST_CODE);
        } else {
            startVpnService(shareLink);
        }
    }

    private void startVpnService(String shareLink) {
        Intent service = new Intent(this, SpiderVpnService.class);
        service.setAction(SpiderVpnService.ACTION_CONNECT);
        service.putExtra(SpiderVpnService.EXTRA_CONFIG, shareLink);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(service);
        } else {
            startService(service);
        }
    }

    private void setNativeStatus(String status, String error) {
        getSharedPreferences(SpiderVpnService.PREFS, MODE_PRIVATE).edit()
                .putString("status", status)
                .putString("error", error == null ? "" : error)
                .apply();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != VPN_REQUEST_CODE) return;

        String config = pendingConfig;
        pendingConfig = null;
        if (resultCode == RESULT_OK && config != null) {
            startVpnService(config);
        } else {
            setNativeStatus("disconnected", "VPN permission was not granted");
        }
    }

    private class SpiderBridge {
        @JavascriptInterface
        public void connect(String shareLink) {
            runOnUiThread(() -> requestVpnPermission(shareLink));
        }

        @JavascriptInterface
        public void disconnect() {
            runOnUiThread(() -> {
                Intent service = new Intent(MainActivity.this, SpiderVpnService.class);
                service.setAction(SpiderVpnService.ACTION_DISCONNECT);
                startService(service);
            });
        }

        @JavascriptInterface
        public String getStatus() {
            return getSharedPreferences(SpiderVpnService.PREFS, MODE_PRIVATE)
                    .getString("status", "disconnected");
        }

        @JavascriptInterface
        public String getError() {
            return getSharedPreferences(SpiderVpnService.PREFS, MODE_PRIVATE)
                    .getString("error", "");
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
