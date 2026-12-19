package android.app;

import android.content.ContextWrapper;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import fake.Device;

/** An activity on the fake phone: its content, its result launches, Back, and the main thread. */
public class Activity extends ContextWrapper {
    public static final int RESULT_OK = -1, RESULT_CANCELED = 0;
    private final Window window = new Window();
    public View content; public boolean finished, destroyed;
    protected void onCreate(Bundle saved) {}
    protected void onPause() {}
    protected void onDestroy() { destroyed = true; }
    protected void onActivityResult(int request, int result, Intent data) {}
    public void onBackPressed() { finish(); }
    public Window getWindow() { return window; }
    public void setContentView(View v) { content = v; }
    public void finish() { finished = true; }
    public boolean isFinishing() { return finished; }
    public boolean isDestroyed() { return destroyed; }
    public android.content.SharedPreferences getPreferences(int mode) { return getSharedPreferences(getClass().getSimpleName(), mode); }
    public void startActivityForResult(Intent intent, int request) {
        if (!Device.now.pickers) throw new android.content.ActivityNotFoundException("No activity for " + intent.getAction());
        Device.now.launches.add(new Object[]{intent, request});
    }
    public void runOnUiThread(Runnable r) {
        if (Thread.currentThread() == Device.now.main) r.run(); else Device.now.post(r);
    }
    /** The journey's way to call the protected lifecycle methods. */
    public final void journeyCreate() { onCreate(null); }
    public final void journeyDestroy() { onDestroy(); }
    public final void journeyResult(int request, int result, Intent data) { onActivityResult(request, result, data); }
}
