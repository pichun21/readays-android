package tw.readays.app;

import android.content.Context;
import android.view.ActionMode;
import android.view.Menu;
import android.view.MenuItem;
import android.webkit.WebView;

/** 選取文字時不顯示系統的「複製／分享／全部選取」工具列，讓讀日子自己的劃線工具露出來 */
public class QuietWebView extends WebView {
    public QuietWebView(Context c) { super(c); }

    private ActionMode.Callback wrap(final ActionMode.Callback cb) {
        return new ActionMode.Callback2() {
            @Override public boolean onCreateActionMode(ActionMode m, Menu menu) { cb.onCreateActionMode(m, menu); menu.clear(); return true; }
            @Override public boolean onPrepareActionMode(ActionMode m, Menu menu) { cb.onPrepareActionMode(m, menu); menu.clear(); return true; }
            @Override public boolean onActionItemClicked(ActionMode m, MenuItem i) { return false; }
            @Override public void onDestroyActionMode(ActionMode m) { cb.onDestroyActionMode(m); }
        };
    }

    @Override public ActionMode startActionMode(ActionMode.Callback cb) { return super.startActionMode(wrap(cb)); }
    @Override public ActionMode startActionMode(ActionMode.Callback cb, int type) { return super.startActionMode(wrap(cb), type); }
}
