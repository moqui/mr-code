package android.view;
import java.util.ArrayList;
import java.util.List;
/** The first frame: a step draws the window (Phone.draw), which runs the pre-draw listeners. */
public final class ViewTreeObserver {
    public interface OnPreDrawListener { boolean onPreDraw(); }
    final List<OnPreDrawListener> preDraw = new ArrayList<>();
    public void addOnPreDrawListener(OnPreDrawListener l) { preDraw.add(l); }
    public void removeOnPreDrawListener(OnPreDrawListener l) { preDraw.remove(l); }
    public void dispatchOnPreDraw() { for (OnPreDrawListener l : new ArrayList<>(preDraw)) l.onPreDraw(); }
}
