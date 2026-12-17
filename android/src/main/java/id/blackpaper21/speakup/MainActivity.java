package id.blackpaper21.speakup;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.webkit.*;
import android.widget.Toast;
import androidx.webkit.*;
import java.io.*;
import java.util.*;

public final class MainActivity extends Activity {
    private static final String ORIGIN = "https://appassets.androidplatform.net";
    private WebView web;
    private PermissionRequest capture;
    private ValueCallback<Uri[]> picker;
    private String exportJson;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        setContentView(web);
        web.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
            .addPathHandler("/", new WebViewAssetLoader.AssetsPathHandler(this)).build();
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest req) {
                WebResourceResponse res = loader.shouldInterceptRequest(req.getUrl());
                if (res != null) {
                    String path = req.getUrl().getPath();
                    if (path.endsWith(".js") || path.endsWith(".mjs")) res.setMimeType("text/javascript");
                    if (path.endsWith(".css")) res.setMimeType("text/css");
                }
                return res;
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                Uri uri = req.getUrl();
                if (req.isForMainFrame() && req.hasGesture() && "https".equals(uri.getScheme())
                        && "aistudio.google.com".equals(uri.getHost())) {
                    try { startActivity(new Intent(Intent.ACTION_VIEW, uri)); }
                    catch (ActivityNotFoundException e) { notifyUser("Browser tidak ditemukan."); }
                }
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onPermissionRequest(PermissionRequest req) {
                if (capture != null || !ORIGIN.equals(req.getOrigin().toString().replaceFirst("/$", ""))) {
                    req.deny();
                    return;
                }
                List<String> missing = new ArrayList<>();
                for (String resource : req.getResources()) {
                    String permission;
                    if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(resource)) permission = Manifest.permission.RECORD_AUDIO;
                    else if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(resource)) permission = Manifest.permission.CAMERA;
                    else { req.deny(); return; }
                    if (checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED) missing.add(permission);
                }
                if (missing.isEmpty()) req.grant(req.getResources());
                else {
                    capture = req;
                    requestPermissions(missing.toArray(new String[0]), 1);
                }
            }
            @Override public void onPermissionRequestCanceled(PermissionRequest req) {
                if (capture == req) capture = null;
            }
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> callback, FileChooserParams params) {
                if (picker != null) picker.onReceiveValue(null);
                picker = callback;
                try {
                    startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                        .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 2);
                } catch (ActivityNotFoundException e) {
                    picker = null;
                    callback.onReceiveValue(null);
                }
                return true;
            }
        });
        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
            WebViewCompat.addWebMessageListener(web, "SpeakUpExport", Collections.singleton(ORIGIN),
                (view, message, source, main, reply) -> {
                    if (!main || exportJson != null) return;
                    String data = message.getData();
                    if (data == null || !data.startsWith("{\"app\":\"speakup\"")) return;
                    exportJson = data;
                    try {
                        startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                            .addCategory(Intent.CATEGORY_OPENABLE).setType("application/json")
                            .putExtra(Intent.EXTRA_TITLE, "speakup-" + System.currentTimeMillis() + ".json"), 3);
                    } catch (ActivityNotFoundException e) {
                        exportJson = null;
                        notifyUser("Penyimpanan tidak tersedia.");
                    }
                });
        }
        web.loadUrl(ORIGIN + "/index.html");
    }

    @Override public void onRequestPermissionsResult(int code, String[] names, int[] results) {
        super.onRequestPermissionsResult(code, names, results);
        if (code != 1 || capture == null) return;
        PermissionRequest req = capture;
        capture = null;
        for (int result : results) {
            if (result != PackageManager.PERMISSION_GRANTED) { req.deny(); return; }
        }
        if (results.length > 0) req.grant(req.getResources()); else req.deny();
    }

    @Override protected void onActivityResult(int code, int result, Intent intent) {
        super.onActivityResult(code, result, intent);
        Uri uri = result == RESULT_OK && intent != null ? intent.getData() : null;
        if (uri != null && !"content".equals(uri.getScheme())) uri = null;
        if (code == 2 && picker != null) {
            picker.onReceiveValue(uri == null ? null : new Uri[]{uri});
            picker = null;
        }
        if (code == 3) {
            String data = exportJson;
            exportJson = null;
            if (uri == null || data == null) return;
            Uri dest = uri;
            new Thread(() -> {
                try (OutputStream out = getContentResolver().openOutputStream(dest, "wt")) {
                    if (out == null) throw new IOException();
                    out.write(data.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                } catch (IOException | SecurityException e) {
                    runOnUiThread(() -> notifyUser("Ekspor gagal. Periksa penyimpanan."));
                }
            }).start();
        }
    }
    private void notifyUser(String text) {
        Toast.makeText(this, text, Toast.LENGTH_LONG).show();
    }
    @Override protected void onDestroy() {
        web.destroy();
        super.onDestroy();
    }
}
