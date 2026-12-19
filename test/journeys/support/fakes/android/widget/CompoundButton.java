package android.widget;
public class CompoundButton extends Button {
    public interface OnCheckedChangeListener { void onCheckedChanged(CompoundButton b, boolean checked); }
    boolean checked; OnCheckedChangeListener listener;
    public CompoundButton(android.content.Context c) { super(c); }
    public boolean isChecked() { return checked; }
    public void setChecked(boolean c) { if (c == checked) return; checked = c; if (listener != null) listener.onCheckedChanged(this, c); }
    public void setOnCheckedChangeListener(OnCheckedChangeListener l) { listener = l; }
    @Override public boolean performClick() { if (!isEnabled()) return false; setChecked(!checked); return true; }
    @Override public String words() { return (checked ? "[x] " : "[ ] ") + super.words(); }
}
