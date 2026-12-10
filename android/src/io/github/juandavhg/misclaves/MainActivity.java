package io.github.juandavhg.misclaves;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONObject;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Mis Claves: muestra la app (assets/index.html) dentro de un WebView, sin internet.
 * Solo agrega lo que el WebView no trae solo: guardar/abrir el archivo de copia
 * y el botón "atrás".
 */
public class MainActivity extends Activity {
    private static final int REQ_SAVE = 1;
    private static final int REQ_OPEN = 2;

    private WebView web;
    private ValueCallback<Uri[]> fileCallback;
    private String pendingBackup;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        // Que no salgan las claves en capturas de pantalla ni en "apps recientes".
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setStatusBarColor(Color.parseColor("#0F5D5E"));
        getWindow().setNavigationBarColor(Color.parseColor("#F4F1EA"));
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setSaveFormData(false);
        s.setCacheMode(WebSettings.LOAD_NO_CACHE);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                return true; // nunca navegar a otro lado
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = cb;
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("*/*");
                try {
                    startActivityForResult(i, REQ_OPEN);
                } catch (Exception e) {
                    fileCallback = null;
                    return false;
                }
                return true;
            }
        });
        web.addJavascriptInterface(new Bridge(), "AndroidApp");
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
    }

    /** Lo que la página puede pedirle a Android. */
    private class Bridge {
        /** ¿El celular tiene huella (o rostro seguro) registrada? */
        @JavascriptInterface
        public boolean bioAvailable() {
            return Bio.available(MainActivity.this);
        }

        /** ¿Ya activó la entrada con huella? */
        @JavascriptInterface
        public boolean bioEnabled() {
            return Bio.enabled(MainActivity.this);
        }

        /** Guarda la clave maestra cifrada con una llave que solo se usa con la huella. */
        @JavascriptInterface
        public void bioEnable(final String masterPassword) {
            runOnUiThread(() -> Bio.enable(MainActivity.this, masterPassword, (ok, msg) ->
                    js("window.onBioEnabled && window.onBioEnabled(" + ok + "," + JSONObject.quote(msg) + ")")));
        }

        @JavascriptInterface
        public void bioDisable() {
            Bio.disable(MainActivity.this);
        }

        /** Pide la huella; si sale bien, le devuelve la clave maestra a la página. */
        @JavascriptInterface
        public void bioUnlock() {
            runOnUiThread(() -> Bio.unlock(MainActivity.this, (pw, msg) -> {
                if (pw != null) js("window.onBioResult && window.onBioResult(" + JSONObject.quote(pw) + ")");
                else js("window.onBioError && window.onBioError(" + JSONObject.quote(msg) + ")");
            }));
        }

        @JavascriptInterface
        public void saveBackup(final String fileName, final String content) {
            runOnUiThread(() -> {
                pendingBackup = content;
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("application/json");
                i.putExtra(Intent.EXTRA_TITLE, fileName);
                try {
                    startActivityForResult(i, REQ_SAVE);
                } catch (Exception e) {
                    pendingBackup = null;
                    notifyBackup(false);
                }
            });
        }
    }

    private void notifyBackup(boolean ok) {
        js("window.onBackupSaved && window.onBackupSaved(" + ok + ")");
    }

    private void js(final String code) {
        runOnUiThread(() -> web.evaluateJavascript(code, null));
    }

    @Override
    protected void onActivityResult(int req, int result, Intent data) {
        if (req == REQ_OPEN) {
            if (fileCallback != null) {
                fileCallback.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(result, data));
                fileCallback = null;
            }
            return;
        }
        if (req == REQ_SAVE) {
            boolean ok = false;
            if (result == RESULT_OK && data != null && data.getData() != null && pendingBackup != null) {
                try (OutputStream out = getContentResolver().openOutputStream(data.getData(), "wt")) {
                    out.write(pendingBackup.getBytes(StandardCharsets.UTF_8));
                    ok = true;
                } catch (Exception ignored) {
                }
            }
            pendingBackup = null;
            notifyBackup(ok);
            return;
        }
        super.onActivityResult(req, result, data);
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript("window.appBack ? window.appBack() : false", value -> {
            if (!"true".equals(value)) finish();
        });
    }

    @Override
    protected void onPause() {
        super.onPause();
        web.onPause(); // la página se entera (visibilitychange) para el cierre automático
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
    }

    @Override
    protected void onDestroy() {
        web.destroy();
        super.onDestroy();
    }
}
