package tw.needtodeco.daily;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.icu.util.ChineseCalendar;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import org.json.JSONArray;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import androidx.webkit.WebViewAssetLoader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.List;

/** 把當天的日曆頁畫成一張圖，存成 Pictures/每日一頁/daily.png（每天覆蓋同一個檔案） */
public class DailyImage {
    static final String FOLDER = "Pictures/每日一頁";
    static final String NAME = "daily.png";
    static final String[] WK = {"星期日","星期一","星期二","星期三","星期四","星期五","星期六"};
    static final String[] NUM = {"","一","二","三","四","五","六","七","八","九","十","十一","十二"};

    static String lunar(Calendar c) {
        try {
            ChineseCalendar cc = new ChineseCalendar(c.getTime());
            int m = cc.get(ChineseCalendar.MONTH) + 1, d = cc.get(ChineseCalendar.DAY_OF_MONTH);
            boolean leap = cc.get(ChineseCalendar.IS_LEAP_MONTH) == 1;
            String ms = (leap ? "閏" : "") + (m == 1 ? "正" : NUM[m]) + "月";
            String ds = d == 10 ? "初十" : d == 20 ? "二十" : d == 30 ? "三十"
                : new String[]{"初","十","廿","三"}[d / 10] + NUM[d % 10 == 0 ? 10 : d % 10];
            return "農曆 " + ms + ds;
        } catch (Throwable t) { return ""; }
    }

    static String quote(Context ctx, Calendar c) throws Exception {
        InputStream in = ctx.getAssets().open("quotes.json");
        byte[] b = new byte[in.available()]; int n = 0; while (n < b.length) n += in.read(b, n, b.length - n); in.close();
        JSONArray a = new JSONArray(new String(b, "UTF-8"));
        // 和網頁版一樣：用 2000 年（閏年）的第幾天當索引，2/29 也有自己的一句
        int idx = new GregorianCalendar(2000, c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).get(Calendar.DAY_OF_YEAR) - 1;
        return a.getString(idx);
    }

    static Bitmap render(Context ctx, Calendar c, int W, int H) throws Exception {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(bmp);
        cv.drawColor(Color.WHITE);
        float u = W / 390f, pad = 30 * u;
        Typeface reg = Typeface.createFromAsset(ctx.getAssets(), "serif-regular.otf");
        Typeface bold = Typeface.createFromAsset(ctx.getAssets(), "serif-bold.otf");
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setColor(Color.BLACK);
        Paint line = new Paint(); line.setColor(Color.BLACK); line.setStrokeWidth(Math.max(2, u));

        // 年月
        p.setTypeface(bold); p.setTextSize(16 * u); p.setLetterSpacing(.12f);
        cv.drawText(c.get(Calendar.YEAR) + " 年 " + (c.get(Calendar.MONTH) + 1) + " 月", pad, 40 * u, p);
        cv.drawLine(pad, 56 * u, W - pad, 56 * u, line);

        // 大日期＋星期＋農曆
        p.setTextSize(104 * u); p.setLetterSpacing(-.04f);
        String day = String.valueOf(c.get(Calendar.DAY_OF_MONTH));
        cv.drawText(day, pad - 4 * u, 176 * u, p);
        float sx = pad + p.measureText(day) + 14 * u;
        p.setTextSize(24 * u); p.setLetterSpacing(.12f);
        cv.drawText(WK[c.get(Calendar.DAY_OF_WEEK) - 1], sx, 138 * u, p);
        p.setTypeface(reg); p.setTextSize(14 * u); p.setLetterSpacing(.14f);
        cv.drawText(lunar(c), sx, 166 * u, p);
        cv.drawLine(pad, 192 * u, W - pad, 192 * u, line);

        // 每日一句：逗號後換行，太長再依寬度切
        float top = 192 * u, bottom = H - 60 * u, maxW = W - pad * 2 - 20 * u;
        p.setTextSize(25 * u); p.setLetterSpacing(.12f);
        List<String> lines = new ArrayList<>();
        for (String part : quote(ctx, c).split("(?<=，)")) {
            String cur = "";
            for (int i = 0; i < part.length(); i++) {
                String t = cur + part.charAt(i);
                if (p.measureText(t) > maxW && cur.length() > 0) { lines.add(cur); cur = "" + part.charAt(i); } else cur = t;
            }
            if (cur.length() > 0) lines.add(cur);
        }
        float lh = 25 * u * 1.8f, block = lines.size() * lh + 24 * u;
        float y = (top + bottom) / 2 - block / 2;
        cv.drawLine(W / 2f - 28 * u, y, W / 2f + 28 * u, y, line);
        y += 24 * u;
        for (String l : lines) { cv.drawText(l, (W - p.measureText(l)) / 2, y + lh * .72f, p); y += lh; }

        // 頁尾
        cv.drawLine(pad, bottom, W - pad, bottom, line);
        int doy = c.get(Calendar.DAY_OF_YEAR), total = c.getActualMaximum(Calendar.DAY_OF_YEAR);
        p.setTextSize(13 * u); p.setLetterSpacing(.1f);
        cv.drawText("今年第 " + doy + " 天・還剩 " + (total - doy) + " 天", pad, bottom + 26 * u, p);
        p.setTypeface(Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)); p.setTextSize(15 * u); p.setLetterSpacing(0);
        String brand = "need to deco.";
        cv.drawText(brand, W - pad - p.measureText(brand), bottom + 26 * u, p);
        return bmp;
    }

    interface Done { void done(String where); }

    /** 在主執行緒呼叫：把每日一頁的網頁拍成圖（含插畫、節日、節氣），失敗就退回純文字版 */
    static void updateFromPage(final Context ctx, final Done cb) {
        final Context app = ctx.getApplicationContext();
        try {
            android.util.DisplayMetrics dm = app.getResources().getDisplayMetrics();
            int w0 = Math.min(dm.widthPixels, dm.heightPixels), h0 = Math.max(dm.widthPixels, dm.heightPixels);
            if (w0 < 600) { w0 = 824; h0 = 1648; }
            final int W = w0, H = h0;
            final float density = dm.density > 0 ? dm.density : 2f;
            WebView.enableSlowWholeDocumentDraw();
            final WebView wv = new WebView(app);
            wv.getSettings().setJavaScriptEnabled(true);
            wv.setLayerType(View.LAYER_TYPE_SOFTWARE, null);
            final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .addPathHandler("/", new WebViewAssetLoader.AssetsPathHandler(app)).build();
            final Handler h = new Handler(Looper.getMainLooper());
            final boolean[] fired = {false};
            final Runnable shoot = () -> {
                if (fired[0]) return; fired[0] = true;
                try {
                    wv.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
                    wv.layout(0, 0, W, H);
                    final Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
                    Canvas c = new Canvas(bmp); c.drawColor(Color.WHITE); wv.draw(c);
                    wv.destroy();
                    new Thread(() -> { String r = save(app, bmp); schedule(app); h.post(() -> cb.done(r)); }).start();
                } catch (Throwable t) { fallback(app, h, cb); }
            };
            wv.setWebViewClient(new WebViewClient() {
                @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) { return loader.shouldInterceptRequest(r.getUrl()); }
                @Override public void onPageFinished(WebView v, String url) { h.postDelayed(shoot, 2500); }
            });
            wv.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY));
            wv.layout(0, 0, W, H);
            wv.loadUrl("https://appassets.androidplatform.net/index.html#shot");
            h.postDelayed(shoot, 9000);   // 保險：最多等 9 秒
        } catch (Throwable t) { fallback(app, new Handler(Looper.getMainLooper()), cb); }
    }

    static void fallback(Context app, Handler h, Done cb) {
        new Thread(() -> { String r = update(app); h.post(() -> cb.done(r)); }).start();
    }

    static String save(Context ctx, Bitmap bmp) {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentResolver cr = ctx.getContentResolver();
                Uri col = MediaStore.Images.Media.EXTERNAL_CONTENT_URI, uri = null;
                Cursor cur = cr.query(col, new String[]{MediaStore.Images.Media._ID},
                    MediaStore.Images.Media.DISPLAY_NAME + "=? AND " + MediaStore.Images.Media.RELATIVE_PATH + "=?",
                    new String[]{NAME, FOLDER + "/"}, null);
                if (cur != null) { if (cur.moveToFirst()) uri = Uri.withAppendedPath(col, String.valueOf(cur.getLong(0))); cur.close(); }
                if (uri == null) {
                    ContentValues v = new ContentValues();
                    v.put(MediaStore.Images.Media.DISPLAY_NAME, NAME);
                    v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                    v.put(MediaStore.Images.Media.RELATIVE_PATH, FOLDER);
                    uri = cr.insert(col, v);
                }
                OutputStream os = cr.openOutputStream(uri, "wt");
                bmp.compress(Bitmap.CompressFormat.PNG, 100, os); os.close();
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "每日一頁");
                dir.mkdirs();
                FileOutputStream os = new FileOutputStream(new File(dir, NAME));
                bmp.compress(Bitmap.CompressFormat.PNG, 100, os); os.close();
            }
            return FOLDER + "/" + NAME;
        } catch (Exception e) { return null; }
    }

    /** 純文字備用版：產生今天的圖並存檔，回傳存放位置的說明 */
    static String update(Context ctx) {
        try {
            android.util.DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
            int W = Math.min(dm.widthPixels, dm.heightPixels), H = Math.max(dm.widthPixels, dm.heightPixels);
            if (W < 600) { W = 824; H = 1648; }   // 小白馬 2 的解析度
            Bitmap bmp = render(ctx, Calendar.getInstance(), W, H);
            if (Build.VERSION.SDK_INT >= 29) {
                ContentResolver cr = ctx.getContentResolver();
                Uri col = MediaStore.Images.Media.EXTERNAL_CONTENT_URI, uri = null;
                Cursor cur = cr.query(col, new String[]{MediaStore.Images.Media._ID},
                    MediaStore.Images.Media.DISPLAY_NAME + "=? AND " + MediaStore.Images.Media.RELATIVE_PATH + "=?",
                    new String[]{NAME, FOLDER + "/"}, null);
                if (cur != null) { if (cur.moveToFirst()) uri = Uri.withAppendedPath(col, String.valueOf(cur.getLong(0))); cur.close(); }
                if (uri == null) {
                    ContentValues v = new ContentValues();
                    v.put(MediaStore.Images.Media.DISPLAY_NAME, NAME);
                    v.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                    v.put(MediaStore.Images.Media.RELATIVE_PATH, FOLDER);
                    uri = cr.insert(col, v);
                }
                OutputStream os = cr.openOutputStream(uri, "wt");
                bmp.compress(Bitmap.CompressFormat.PNG, 100, os); os.close();
            } else {
                File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "每日一頁");
                dir.mkdirs();
                FileOutputStream os = new FileOutputStream(new File(dir, NAME));
                bmp.compress(Bitmap.CompressFormat.PNG, 100, os); os.close();
            }
            return FOLDER + "/" + NAME;
        } catch (Exception e) { return null; }
        finally { schedule(ctx); }
    }

    /** 排下一次：明天 00:01 */
    static void schedule(Context ctx) {
        Calendar n = Calendar.getInstance();
        n.add(Calendar.DAY_OF_MONTH, 1);
        n.set(Calendar.HOUR_OF_DAY, 0); n.set(Calendar.MINUTE, 1); n.set(Calendar.SECOND, 0); n.set(Calendar.MILLISECOND, 0);
        PendingIntent pi = PendingIntent.getBroadcast(ctx, 0, new Intent(ctx, DailyReceiver.class),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, n.getTimeInMillis(), pi);
    }
}
