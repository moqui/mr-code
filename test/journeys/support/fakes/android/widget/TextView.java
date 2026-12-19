package android.widget;

import android.content.Context;
import android.text.InputFilter;

public class TextView extends android.view.View {
    CharSequence text = "", hint, error; InputFilter[] filters = new InputFilter[0]; int minLines, maxLines;
    public TextView(Context c) { super(c); }
    public CharSequence getText() { return text; }
    public void setText(CharSequence t) { text = t == null ? "" : t; }
    public void setTextSize(float s) {}
    public void setTextColor(int c) {}
    public void setHintTextColor(int c) {}
    public void setGravity(int g) {}
    public void setTypeface(android.graphics.Typeface t) {}
    public void setHint(CharSequence h) { hint = h; }
    public CharSequence getHint() { return hint; }
    public void setError(CharSequence e) { error = e; }
    public CharSequence getError() { return error; }
    public void setAllCaps(boolean b) {}
    public void setMinLines(int m) { minLines = m; }
    public void setMaxLines(int m) { maxLines = m; }
    public void setMinWidth(int w) {}
    public void setMinHeight(int h) {}
    public void setInputType(int t) {}
    public void setImeOptions(int o) {}
    public void setFilters(InputFilter[] f) { filters = f; }
    public InputFilter[] getFilters() { return filters; }
    @Override public String words() {
        String t = text == null ? "" : text.toString();
        String d = super.words();
        return d.isEmpty() || d.equals(t) ? t : (t.isEmpty() ? d : t + " (" + d + ")");
    }
}
