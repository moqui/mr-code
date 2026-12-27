package android.widget;
import android.view.Menu;
public class PopupMenu {
    final Menu menu = new Menu();
    public PopupMenu(android.content.Context c, android.view.View anchor, int gravity) {}
    public Menu getMenu() { return menu; }
    public void show() { fake.Device.now.menus.add(this); }
    public void dismiss() { fake.Device.now.menus.remove(this); }
}
