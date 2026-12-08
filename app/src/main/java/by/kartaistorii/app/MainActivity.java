package by.kartaistorii.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.JsResult;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;

public class MainActivity extends Activity {
    private WebView web;
    private ByteArrayOutputStream buf = new ByteArrayOutputStream();
    private String curName = "karta.png";
    private Uri lastUri;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        web = new WebView(this);
        web.setBackgroundColor(0xFF0D1118);
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);

        web.addJavascriptInterface(new Bridge(), "AndroidBridge");
        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onJsConfirm(WebView view, String url, String message, final JsResult result) {
                new AlertDialog.Builder(MainActivity.this)
                        .setMessage(message)
                        .setPositiveButton("OK", (d, w) -> result.confirm())
                        .setNegativeButton("Отмена", (d, w) -> result.cancel())
                        .setOnCancelListener(d -> result.cancel())
                        .show();
                return true;
            }
        });
        web.loadUrl("file:///android_asset/index.html");
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript("(window.appBack&&window.appBack())?'1':'0'", value -> {
            if (value == null || !value.contains("1")) {
                finish();
            }
        });
    }

    private void toast(final String m) {
        runOnUiThread(() -> Toast.makeText(MainActivity.this, m, Toast.LENGTH_LONG).show());
    }

    private class Bridge {
        @JavascriptInterface
        public void begin(String name) {
            buf = new ByteArrayOutputStream();
            curName = (name == null || name.isEmpty()) ? "karta.png" : name;
        }

        @JavascriptInterface
        public void chunk(String b64) {
            byte[] d = Base64.decode(b64, Base64.DEFAULT);
            buf.write(d, 0, d.length);
        }

        @JavascriptInterface
        public String end() {
            try {
                ContentValues v = new ContentValues();
                v.put(MediaStore.Images.Media.DISPLAY_NAME, curName);
                v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                v.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Карта истории");
                v.put(MediaStore.Images.Media.IS_PENDING, 1);
                ContentResolver r = getContentResolver();
                Uri u = r.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                OutputStream o = r.openOutputStream(u);
                o.write(buf.toByteArray());
                o.close();
                v.clear();
                v.put(MediaStore.Images.Media.IS_PENDING, 0);
                r.update(u, v, null, null);
                lastUri = u;
                toast("Сохранено в галерею: Pictures/Карта истории");
                return "ok";
            } catch (Exception e) {
                toast("Не удалось сохранить: " + e.getMessage());
                return "error";
            }
        }

        @JavascriptInterface
        public void share() {
            if (lastUri == null) return;
            runOnUiThread(() -> {
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("image/png");
                i.putExtra(Intent.EXTRA_STREAM, lastUri);
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(i, "Поделиться картой"));
            });
        }
    }
}
