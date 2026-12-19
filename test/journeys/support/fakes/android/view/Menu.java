package android.view;
import java.util.ArrayList;
import java.util.List;
public class Menu {
    public final List<MenuItem> items = new ArrayList<>();
    public MenuItem add(CharSequence title) { MenuItem i = new MenuItem(title); items.add(i); return i; }
}
