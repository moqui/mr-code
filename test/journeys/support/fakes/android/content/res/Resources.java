package android.content.res;
import android.util.DisplayMetrics;
public class Resources {
    public static final Resources INSTANCE = new Resources();
    final DisplayMetrics metrics = new DisplayMetrics();
    final Configuration configuration = new Configuration();
    public DisplayMetrics getDisplayMetrics() { return metrics; }
    public Configuration getConfiguration() { return configuration; }
}
