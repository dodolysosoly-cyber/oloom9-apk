package com.oloom9.app;

import android.content.ContentValues;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import com.getcapacitor.BridgeActivity;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

public class MainActivity extends BridgeActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        WebView webView = getBridge().getWebView();
        webView.addJavascriptInterface(new GalleryBridge(), "AndroidBridge");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                injectGalleryScript(view);
            }
        });
    }

    private void injectGalleryScript(WebView view) {
        String js = "(function(){" +
                "if(window.__galleryHooked) return; window.__galleryHooked = true;" +
                "function sendToGallery(dataUrl, fileName){" +
                "  var name = fileName || ('Karnameh-Oloom9-' + Date.now() + '.png');" +
                "  if(window.AndroidBridge && window.AndroidBridge.saveImage){" +
                "    window.AndroidBridge.saveImage(dataUrl, name); return true;" +
                "  } return false;" +
                "}" +
                "document.addEventListener('click', function(e){" +
                "  var a = e.target.closest('a[download]');" +
                "  if(a && a.href && a.href.startsWith('data:image')){" +
                "    if(sendToGallery(a.href, a.getAttribute('download'))){" +
                "      e.preventDefault(); e.stopPropagation();" +
                "    }" +
                "  }" +
                "}, true);" +
                "var origCreate = document.createElement.bind(document);" +
                "document.createElement = function(tag){" +
                "  var el = origCreate(tag);" +
                "  if(tag && tag.toLowerCase() === 'a'){" +
                "    var origClick = el.click.bind(el);" +
                "    el.click = function(){" +
                "      if(el.href && el.href.startsWith('data:image')){" +
                "        if(sendToGallery(el.href, el.download)) return;" +
                "      }" +
                "      origClick();" +
                "    };" +
                "  }" +
                "  return el;" +
                "};" +
                "window.print = function(){" +
                "  var sheet = document.getElementById('reportSheet');" +
                "  if(sheet && typeof html2canvas === 'function'){" +
                "    html2canvas(sheet, {scale:2, useCORS:true, backgroundColor:'#0f172a'}).then(function(canvas){" +
                "      sendToGallery(canvas.toDataURL('image/png'), 'Karnameh-Oloom9-' + Date.now() + '.png');" +
                "    });" +
                "  }" +
                "};" +
                "})();";
        view.evaluateJavascript(js, null);
    }

    public class GalleryBridge {
        @JavascriptInterface
        public void saveImage(String base64Data, String fileName) {
            try {
                String pureBase64 = base64Data.contains(",") ? base64Data.split(",")[1] : base64Data;
                byte[] imageBytes = Base64.decode(pureBase64, Base64.DEFAULT);

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContentValues values = new ContentValues();
                    values.put(MediaStore.Images.Media.DISPLAY_NAME, fileName);
                    values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                    values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Oloom9");

                    Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                    if (uri != null) {
                        try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                            out.write(imageBytes);
                        }
                    }
                } else {
                    File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Oloom9");
                    if (!dir.exists()) dir.mkdirs();
                    File file = new File(dir, fileName);
                    try (FileOutputStream fos = new FileOutputStream(file)) {
                        fos.write(imageBytes);
                    }
                }

                runOnUiThread(() -> Toast.makeText(MainActivity.this, "کارنامه در گالری ذخیره شد ✅", Toast.LENGTH_LONG).show());
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "خطا در ذخیره کارنامه: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }
    }
}
