package android.widget;

import android.content.Context;
import android.text.Editable;
import android.text.InputFilter;
import android.text.Spanned;

/** A text field. Typed and set text pass the field's input filters, as on Android. */
public class EditText extends TextView {
    final StringBuilder b = new StringBuilder();
    final class Text implements Editable, Spanned {
        public int length() { return b.length(); }
        public char charAt(int i) { return b.charAt(i); }
        public CharSequence subSequence(int s, int e) { return b.subSequence(s, e); }
        @Override public String toString() { return b.toString(); }
        public void clear() { b.setLength(0); }
    }
    final Text editable = new Text();
    public EditText(Context c) { super(c); }
    @Override public Editable getText() { return editable; }
    @Override public void setText(CharSequence t) { b.setLength(0); if (t != null) insert(t); }
    /** The Owner types at the end of the field. */
    public void type(CharSequence t) { insert(t); }
    private void insert(CharSequence t) {
        CharSequence in = t;
        for (InputFilter f : filters) {
            CharSequence out = f.filter(in, 0, in.length(), editable, b.length(), b.length());
            if (out != null) in = out;
        }
        b.append(in);
    }
    @Override public String words() { String t = b.toString(); return t.isEmpty() && hint != null ? "[" + hint + "]" : t; }
}
