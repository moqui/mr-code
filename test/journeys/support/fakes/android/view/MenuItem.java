package android.view;
public class MenuItem {
    public interface OnMenuItemClickListener { boolean onMenuItemClick(MenuItem item); }
    public final CharSequence title; OnMenuItemClickListener listener;
    MenuItem(CharSequence t) { title = t; }
    public MenuItem setOnMenuItemClickListener(OnMenuItemClickListener l) { listener = l; return this; }
    public boolean click() { return listener != null && listener.onMenuItemClick(this); }
}
