package android.content;

import android.content.res.AssetManager;
import android.content.res.Resources;
import fake.Device;
import java.io.File;

/** A context of the fake phone: its storage, preferences, assets, documents and installed apps. */
public class Context {
    public static final int MODE_PRIVATE = 0;
    public Context getApplicationContext() { return this; }
    public String getPackageName() { return "org.moqui.mrcode"; }
    public SharedPreferences getSharedPreferences(String name, int mode) { return fake.Prefs.open(name); }
    public Resources getResources() { return Resources.INSTANCE; }
    public AssetManager getAssets() { return new AssetManager(); }
    public ContentResolver getContentResolver() { return new ContentResolver(); }
    public android.content.pm.PackageManager getPackageManager() { return new android.content.pm.PackageManager(); }
    public File getNoBackupFilesDir() { File f = new File(Device.now.storage(), "no_backup"); f.mkdirs(); return f; }
    public File getFilesDir() { File f = new File(Device.now.storage(), "files"); f.mkdirs(); return f; }
}
