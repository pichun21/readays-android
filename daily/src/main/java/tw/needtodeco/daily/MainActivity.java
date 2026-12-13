package tw.needtodeco.daily;

import android.app.Activity;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.Toast;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import androidx.webkit.WebViewAssetLoader;

public class MainActivity extends Activity {
    private WebView web;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        // 當桌上日曆用：開著時螢幕不休眠、全螢幕
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        web = new WebView(this);
        web.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        setContentView(web);
        web.getSettings().setJavaScriptEnabled(true);
        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
            .addPathHandler("/", new WebViewAssetLoader.AssetsPathHandler(this)).build();
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return loader.shouldInterceptRequest(r.getUrl());
            }
        });
        // 每次打開也順便更新休眠圖片
        new Thread(() -> {
            String where = DailyImage.update(getApplicationContext());
            runOnUiThread(() -> Toast.makeText(this, where != null ? "休眠圖片已更新：" + where : "休眠圖片更新失敗", Toast.LENGTH_LONG).show());
        }).start();
        web.loadUrl("https://appassets.androidplatform.net/index.html");
    }

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        int c = e.getKeyCode();
        String key = null;
        if (c == KeyEvent.KEYCODE_VOLUME_DOWN || c == KeyEvent.KEYCODE_PAGE_DOWN) key = "VolumeDown";
        else if (c == KeyEvent.KEYCODE_VOLUME_UP || c == KeyEvent.KEYCODE_PAGE_UP) key = "VolumeUp";
        if (key != null) {
            if (e.getAction() == KeyEvent.ACTION_DOWN)
                web.evaluateJavascript("document.dispatchEvent(new KeyboardEvent('keydown',{key:'" + key + "'}))", null);
            return true;
        }
        return super.dispatchKeyEvent(e);
    }
}
