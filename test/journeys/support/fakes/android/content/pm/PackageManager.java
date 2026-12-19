package android.content.pm;
import java.util.*;
public class PackageManager {
    public static final int GET_META_DATA = 128;
    public List<ResolveInfo> queryIntentActivities(android.content.Intent intent, int flags) {
        List<ResolveInfo> out = new ArrayList<>();
        for (android.os.Bundle b : fake.Device.now.directories) { ResolveInfo r = new ResolveInfo(); r.activityInfo = new ActivityInfo(); r.activityInfo.metaData = b; out.add(r); }
        return out;
    }
}
