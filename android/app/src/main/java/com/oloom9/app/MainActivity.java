package com.oloom9.app;

import android.Manifest;
import android.app.DownloadManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.Base64;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.URLUtil;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

/**
 * WebView host for علوم‌یار نهم
 * بهبودها برای ورود گوگل داخل APK:
 * - کوکی شخص‌ثالث فعال
 * - User-Agent شبیه کروم (کاهش خطای disallowed_useragent)
 * - دامنههای گوگل/OAuth داخل خود WebView باز می‌شوند
 * - برگشت redirect با id_token به سایت اپ
 */
public class MainActivity extends AppCompatActivity {
    private WebView w;
    private WebView popupWebView;
    private ImageView splash;
    private FrameLayout root;
    private boolean splashHidden = false;
    private static final int REQ_NOTIFICATION_PERMISSION = 101;
    private static final String APP_URL = "https://my-ai-app.dodolysosoly.workers.dev/";

    public class WebAppInterface {
        @JavascriptInterface
        public void saveImage(String base64Data, String fileName) {
            try {
                String name = (fileName != null && !fileName.isEmpty())
                        ? fileName
                        : ("Karnameh-Oloom9-" + System.currentTimeMillis() + ".png");
                String pureBase64 = base64Data.contains(",") ? base64Data.split(",")[1] : base64Data;
                byte[] imageBytes = Base64.decode(pureBase64, Base64.DEFAULT);

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContentValues values = new ContentValues();
                    values.put(MediaStore.Images.Media.DISPLAY_NAME, name);
                    values.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                    values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Oloom9");
                    Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                    if (uri != null) {
                        try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                            if (out != null) out.write(imageBytes);
                        }
                    }
                } else {
                    File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Oloom9");
                    if (!dir.exists()) dir.mkdirs();
                    File file = new File(dir, name);
                    try (FileOutputStream fos = new FileOutputStream(file)) {
                        fos.write(imageBytes);
                    }
                }
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "✅ عکس کارنامه در گالری ذخیره شد!", Toast.LENGTH_LONG).show());
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(MainActivity.this, "خطا در ذخیره: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }
    }

    private void openExternal(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Toast.makeText(this, "برنامه‌ای برای باز کردن لینک یافت نشد", Toast.LENGTH_SHORT).show();
        }
    }

    /** دامنههایی که باید داخل خود اپ (WebView) بمانند — مخصوص ورود گوگل */
    private boolean isAllowedInAppUrl(String url) {
        if (url == null) return false;
        String u = url.toLowerCase();
        return u.contains("dodolysosoly.workers.dev")
                || u.contains("oly.workers.dev")
                || u.contains("accounts.google.com")
                || u.contains("google.com")
                || u.contains("googleapis.com")
                || u.contains("gstatic.com")
                || u.contains("googleusercontent.com")
                || u.contains("gvt1.com")
                || u.contains("gvt2.com")
                || u.contains("youtube.com")
                || u.contains("ggpht.com");
    }

    private void configureWebSettings(WebSettings s) {
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setSupportMultipleWindows(true);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setLoadsImagesAutomatically(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        }
        // User-Agent شبیه کروم موبایل — جلوی خطای disallowed_useragent گوگل را می‌گیرد
        String ua = s.getUserAgentString();
        if (ua == null) ua = "";
        ua = ua.replace("; wv", "").replace("Version/4.0 ", "");
        if (!ua.contains("Chrome/")) {
            ua = "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36";
        }
        s.setUserAgentString(ua);
    }

    private void injectGalleryHook(WebView view) {
        String js = "(function(){if(window.__galleryHooked)return;window.__galleryHooked=true;"
                + "function sendToGallery(d,f){var n=f||('Karnameh-Oloom9-'+Date.now()+'.png');"
                + "if(window.AndroidBridge&&window.AndroidBridge.saveImage){window.AndroidBridge.saveImage(d,n);return true;}return false;}"
                + "document.addEventListener('click',function(e){var a=e.target.closest('a[download]');"
                + "if(a&&a.href&&a.href.startsWith('data:image')){if(sendToGallery(a.href,a.getAttribute('download'))){e.preventDefault();e.stopPropagation();}}},true);"
                + "var oc=document.createElement.bind(document);document.createElement=function(t){var el=oc(t);"
                + "if(t&&t.toLowerCase()==='a'){var ok=el.click.bind(el);el.click=function(){"
                + "if(el.href&&el.href.startsWith('data:image')){if(sendToGallery(el.href,el.download))return;}ok();};}return el;};"
                + "window.print=function(){var s=document.getElementById('reportSheet');"
                + "if(s&&typeof html2canvas==='function'){html2canvas(s,{scale:2,useCORS:true,backgroundColor:'#0f172a'}).then(function(c){"
                + "sendToGallery(c.toDataURL('image/png'),'Karnameh-Oloom9-'+Date.now()+'.png');});}};})();";
        view.evaluateJavascript(js, null);
    }

    /** اگر از گوگل با id_token برگشتیم، مطمئن شو JS مصرف‌کننده اجرا شود */
    private void injectGoogleRedirectConsumer(WebView view, String url) {
        if (url == null) return;
        if (!(url.contains("workers.dev") || url.contains("oly.workers.dev"))) return;
        String js = "(function(){try{if(typeof consumeGoogleRedirectIfAny==='function'){consumeGoogleRedirectIfAny();}}catch(e){}})();";
        view.evaluateJavascript(js, null);
    }

    private void hideSplashAndStart() {
        if (splashHidden) return;
        splashHidden = true;
        if (splash != null) {
            splash.animate().alpha(0f).setDuration(300).withEndAction(() -> {
                splash.setVisibility(View.GONE);
                if (root != null) root.removeView(splash);
                checkAndRequestPermissions();
            }).start();
        } else {
            checkAndRequestPermissions();
        }
    }

    private void checkAndRequestPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFICATION_PERMISSION);
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
                if (am != null && !am.canScheduleExactAlarms()) {
                    Intent i = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
                    i.setData(Uri.parse("package:" + getPackageName()));
                    startActivity(i);
                }
            } catch (Exception ignored) {}
        }
        try {
            Intent boot = new Intent(this, StudyReminderReceiver.class);
            boot.setAction(StudyReminderReceiver.ACTION_REMIND);
            sendBroadcast(boot);
        } catch (Exception ignored) {}
    }

    private WebViewClient buildClient() {
        return new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                String url = req.getUrl().toString();
                // PDF را بیرون باز کن؛ بقیه گوگل/سایت داخل اپ
                if (url.toLowerCase().contains(".pdf")) {
                    openExternal(url);
                    return true;
                }
                if (isAllowedInAppUrl(url)) {
                    return false; // داخل WebView بمان
                }
                openExternal(url);
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                CookieManager.getInstance().flush();
                injectGalleryHook(view);
                injectGoogleRedirectConsumer(view, url);
                hideSplashAndStart();
            }
        };
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#0F172A"));

        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);

        w = new WebView(this);
        w.setBackgroundColor(Color.parseColor("#0F172A"));
        w.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            cookieManager.setAcceptThirdPartyCookies(w, true);
        }
        configureWebSettings(w.getSettings());
        w.addJavascriptInterface(new WebAppInterface(), "AndroidBridge");

        w.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
                popupWebView = new WebView(MainActivity.this);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    CookieManager.getInstance().setAcceptThirdPartyCookies(popupWebView, true);
                }
                configureWebSettings(popupWebView.getSettings());
                popupWebView.setWebChromeClient(new WebChromeClient() {
                    @Override
                    public void onCloseWindow(WebView window) {
                        if (popupWebView != null) {
                            root.removeView(popupWebView);
                            popupWebView.destroy();
                            popupWebView = null;
                        }
                    }
                });
                popupWebView.setWebViewClient(buildClient());
                root.addView(popupWebView, new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT));
                WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
                transport.setWebView(popupWebView);
                resultMsg.sendToTarget();
                return true;
            }
        });

        w.setWebViewClient(buildClient());

        w.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String userAgent, String contentDisposition, String mimeType, long contentLength) {
                if (url.startsWith("data:image")) {
                    new WebAppInterface().saveImage(url, "Karnameh-Oloom9-" + System.currentTimeMillis() + ".png");
                } else if (url.startsWith("http")) {
                    try {
                        DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url));
                        String fileName = URLUtil.guessFileName(url, contentDisposition, mimeType);
                        req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                        req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName);
                        DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
                        if (dm != null) dm.enqueue(req);
                        Toast.makeText(MainActivity.this, "📥 دانلود جزوه آغاز شد: " + fileName, Toast.LENGTH_LONG).show();
                    } catch (Exception e) {
                        openExternal(url);
                    }
                } else {
                    openExternal(url);
                }
            }
        });

        w.loadUrl(APP_URL);

        splash = new ImageView(this);
        splash.setImageResource(R.drawable.splash_img);
        splash.setScaleType(ImageView.ScaleType.CENTER_CROP);

        root.addView(w);
        root.addView(splash);
        setContentView(root);

        new Handler(Looper.getMainLooper()).postDelayed(this::hideSplashAndStart, 4500);
    }

    @Override
    public void onBackPressed() {
        if (popupWebView != null) {
            root.removeView(popupWebView);
            popupWebView.destroy();
            popupWebView = null;
        } else if (w != null && w.canGoBack()) {
            w.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
