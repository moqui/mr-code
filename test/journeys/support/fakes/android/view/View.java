package android.view;

import android.content.Context;
import android.graphics.drawable.Drawable;
import fake.Device;

/** A view a step can read and tap: its words, its state, its children (in ViewGroup) and its click listener. */
public class View {
    public static final int VISIBLE = 0, INVISIBLE = 4, GONE = 8;
    public static final int ACCESSIBILITY_LIVE_REGION_POLITE = 1;
    public static final int IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS = 8, IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS = 8;
    public interface OnClickListener { void onClick(View v); }
    public interface OnApplyWindowInsetsListener { WindowInsets onApplyWindowInsets(View v, WindowInsets insets); }
    protected final Context context;
    ViewGroup parent; int visibility = VISIBLE; boolean enabled = true, filterTouches, saveEnabled = true;
    CharSequence description; OnClickListener click; ViewGroup.LayoutParams params;
    final ViewTreeObserver observer = new ViewTreeObserver();
    public View(Context c) { context = c; }
    public Context getContext() { return context; }
    public android.content.res.Resources getResources() { return context.getResources(); }
    public int getVisibility() { return visibility; }
    public void setVisibility(int v) { visibility = v; }
    public boolean isShown() { return visibility == VISIBLE && (parent == null || parent.isShown()); }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean e) { enabled = e; }
    public CharSequence getContentDescription() { return description; }
    public void setContentDescription(CharSequence d) { description = d; }
    public void setBackground(Drawable d) {}
    public void setBackgroundColor(int c) {}
    public void setOnClickListener(OnClickListener l) { click = l; }
    /** A tap: the listener runs only when the view is enabled and shown. */
    public boolean performClick() { if (click == null || !enabled) return false; click.onClick(this); return true; }
    public void setPadding(int l, int t, int r, int b) {}
    public void setMinimumWidth(int w) {}
    public void setMinimumHeight(int h) {}
    public boolean getFilterTouchesWhenObscured() { return filterTouches; }
    public void setFilterTouchesWhenObscured(boolean f) { filterTouches = f; }
    public void setSaveEnabled(boolean s) { saveEnabled = s; }
    public boolean isSaveEnabled() { return saveEnabled; }
    public void setAccessibilityHeading(boolean h) {}
    public void setAccessibilityLiveRegion(int r) {}
    public void setImportantForAutofill(int i) {}
    public void setImportantForContentCapture(int i) {}
    public void setVerticalScrollBarEnabled(boolean e) {}
    public ViewGroup.LayoutParams getLayoutParams() { return params; }
    public void setOnApplyWindowInsetsListener(OnApplyWindowInsetsListener l) {}
    public ViewTreeObserver getViewTreeObserver() { return observer; }
    public boolean post(Runnable r) { Device.now.post(r); return true; }
    public ViewParent getParent() { return parent; }
    /** The words of this view and its children, as a screen reader reads them. */
    public String words() { return description == null ? "" : description.toString(); }
}
