package journeys;

import android.app.AlertDialog;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.widget.EditText;
import android.widget.PopupMenu;
import fake.Device;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.moqui.mrcode.MainActivity;

import static journeys.Journey.check;
import static journeys.Journey.same;

/**
 * The Owner's hands and eyes on the fake phone, for the released MainActivity: open the app, draw its first frame,
 * tap what a screen shows, type, press Back, read dialogs and toasts, and make the Workbench page navigate.
 * Each action ends with Device.settle(): the app's background work has ended or waits on a held server answer.
 */
public final class Phone {
    public static final String HOME = "file:///android_asset/index.html";
    public final Device device = Device.now;
    public MainActivity app;

    /** Opens the app (onCreate) without drawing its first frame. */
    public Phone launch() {
        app = new MainActivity();
        app.journeyCreate();
        return this;
    }

    /** Draws the first frame: the browser starts after it, and the automatic check with it. */
    public Phone draw() {
        app.content.getViewTreeObserver().dispatchOnPreDraw();
        device.settle();
        return this;
    }

    /** Opens the app and draws it. */
    public Phone open() { return launch().draw(); }

    public Phone settle() { device.settle(); return this; }

    public WebView web() {
        for (View v : all(app.content)) if (v instanceof WebView) return (WebView) v;
        return null;
    }

    public String page() { WebView w = web(); return w == null ? null : w.getUrl(); }

    public AlertDialog dialog() { return device.dialogs.isEmpty() ? null : device.dialogs.get(device.dialogs.size() - 1); }

    public String title() { AlertDialog d = dialog(); return d == null ? null : String.valueOf(d.title()); }

    public String message() { AlertDialog d = dialog(); return d == null || d.message() == null ? null : String.valueOf(d.message()); }

    public List<String> toasts() { synchronized (device.toasts) { return new ArrayList<>(device.toasts); } }

    public String toast() { List<String> t = toasts(); return t.isEmpty() ? null : t.get(t.size() - 1); }

    /** The words of the top dialog, or of the app's window when no dialog is open. */
    public String screen() {
        AlertDialog d = dialog();
        if (d == null) return app.content.words();
        StringBuilder b = new StringBuilder("[" + d.title() + "] " + (d.message() == null ? "" : d.message()));
        if (d.items() != null) b.append(" items ").append(Arrays.toString(d.items()));
        if (d.view() != null) b.append(" | ").append(d.view().words());
        for (int which : new int[]{AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL, AlertDialog.BUTTON_POSITIVE}) {
            android.widget.Button button = d.getButton(which);
            if (button != null) b.append(" (").append(button.getText()).append(button.isEnabled() ? "" : ", off").append(")");
        }
        return b.toString();
    }

    /** Taps what the screen shows with this text: a dialog button or item, a popup menu item, or a view. */
    public Phone tap(String text) {
        if (!device.menus.isEmpty()) {
            PopupMenu menu = device.menus.get(device.menus.size() - 1);
            for (MenuItem item : menu.getMenu().items) if (String.valueOf(item.title).equals(text)) {
                menu.dismiss();
                item.click();
                return settle();
            }
        }
        AlertDialog d = dialog();
        if (d != null) {
            for (int which : new int[]{AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL}) {
                android.widget.Button button = d.getButton(which);
                if (button != null && String.valueOf(button.getText()).equals(text)) {
                    check(button.isEnabled(), "\"" + text + "\" is off: " + screen());
                    button.performClick();
                    return settle();
                }
            }
            if (d.items() != null) for (int i = 0; i < d.items().length; i++) if (String.valueOf(d.items()[i]).equals(text)) {
                d.tapItem(i);
                return settle();
            }
            if (d.view() != null && click(d.view(), text)) return settle();
            throw new Journey.Failed("No \"" + text + "\" on the screen: " + screen());
        }
        if (click(app.content, text)) return settle();
        throw new Journey.Failed("No \"" + text + "\" on the screen: " + screen());
    }

    /** Taps the item of a list dialog that starts with this text. */
    public Phone tapItemStarting(String prefix) {
        AlertDialog d = dialog();
        check(d != null && d.items() != null, "a list is open: " + screen());
        for (int i = 0; i < d.items().length; i++) if (String.valueOf(d.items()[i]).startsWith(prefix)) { d.tapItem(i); return settle(); }
        throw new Journey.Failed("No item \"" + prefix + "…\": " + screen());
    }

    private boolean click(View root, String text) {
        for (View v : all(root)) {
            if (!v.isShown()) continue;
            String words = v instanceof android.widget.TextView ? String.valueOf(((android.widget.TextView) v).getText()) : "";
            String label = v.getContentDescription() == null ? "" : v.getContentDescription().toString();
            if (words.equals(text) || label.equals(text)) {
                check(v.isEnabled(), "\"" + text + "\" is off");
                check(v.performClick(), "\"" + text + "\" does nothing");
                return true;
            }
        }
        return false;
    }

    /** The view with this text or label in the top dialog (or the window). */
    public View find(String text) {
        AlertDialog d = dialog();
        View root = d != null && d.view() != null ? d.view() : app.content;
        for (View v : all(root)) {
            String words = v instanceof android.widget.TextView ? String.valueOf(((android.widget.TextView) v).getText()) : "";
            String label = v.getContentDescription() == null ? "" : v.getContentDescription().toString();
            if (words.equals(text) || label.equals(text)) return v;
        }
        throw new Journey.Failed("No \"" + text + "\" on the screen: " + screen());
    }

    /** The first text field of the top dialog. */
    public EditText field() {
        AlertDialog d = dialog();
        check(d != null && d.view() != null, "a dialog with a field is open: " + screen());
        for (View v : all(d.view())) if (v instanceof EditText) return (EditText) v;
        throw new Journey.Failed("No text field: " + screen());
    }

    public Phone type(String text) { field().type(text); return this; }

    /** Android Back: it closes the top dialog, or goes to the app. */
    public Phone back() {
        AlertDialog d = dialog();
        if (d != null) d.cancel(); else app.onBackPressed();
        return settle();
    }

    public void see(String... words) {
        String s = screen();
        for (String w : words) check(s.contains(w), "\"" + w + "\" on the screen: " + s);
    }

    public void sameTitle(String expected) { same(expected, title(), "the dialog title"); }

    static List<View> all(View root) {
        List<View> out = new ArrayList<>();
        out.add(root);
        if (root instanceof ViewGroup) for (View c : ((ViewGroup) root).children()) out.addAll(all(c));
        return out;
    }
}
