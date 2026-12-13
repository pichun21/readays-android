package tw.needtodeco.daily;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** 半夜的鬧鐘、開機、改時間時：重畫今天的圖 */
public class DailyReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context ctx, Intent i) {
        final PendingResult r = goAsync();
        final Context app = ctx.getApplicationContext();
        new Thread(() -> { DailyImage.update(app); r.finish(); }).start();
    }
}
