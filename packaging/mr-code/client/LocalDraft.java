package org.moqui.mrcode;

import org.moqui.mrcode.StoryAttempts.Task;
import org.moqui.mrcode.StoryAttempts.Result;
import org.moqui.mrcode.StoryAttempts.Reason;

import android.app.Activity;
import android.app.AlertDialog;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.text.InputFilter;
import android.util.AtomicFile;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** One device-local draft. No JavaScript bridge, authenticated page data, or automatic send. */
final class LocalDraft {
    private static final String ALIAS = "local-task";
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();

    static void open(Activity activity) {
        StoryAttempts task = StoryAttempts.start(Task.DRAFT);
        AtomicFile file = new AtomicFile(new File(activity.getNoBackupFilesDir(), ALIAS));
        EditText editor = new EditText(activity);
        editor.setGravity(Gravity.TOP);
        editor.setMinLines(5);
        editor.setMaxLines(12);
        editor.setSaveEnabled(false);
        editor.setFilters(new InputFilter[]{new InputFilter.LengthFilter(32768)});
        editor.setEnabled(false);
        editor.setHint("What do you want to do?");
        AlertDialog dialog = new AlertDialog.Builder(activity).setTitle("Offline task")
            .setMessage("This draft stays on this device. Anyone who can open the app can read it. Copy the text when connected.")
            .setView(editor).setPositiveButton("Save", null).setNegativeButton("Cancel", (d,b) -> task.finish(Result.CANCEL, null))
            .setOnCancelListener(d -> task.finish(Result.CANCEL, null))
            .setNeutralButton("Delete", null).create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            task.finish(Result.CANCEL, null);
            IO.execute(file::delete);
            dialog.dismiss();
        });
        IO.execute(() -> {
            try {
                String text = file.getBaseFile().exists() ? read(file, ALIAS) : "";
                activity.runOnUiThread(() -> {
                    if (!dialog.isShowing() || activity.isDestroyed()) return;
                    task.ready();
                    editor.setText(text);
                    editor.setEnabled(true);
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                });
            } catch (Exception e) {
                task.finish(Result.FAILED, Reason.unlock);
                activity.runOnUiThread(() -> dialog.setMessage("Cannot unlock the draft. Cancel to keep it or delete it."));
            }
        });
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            task.submit();
            String text = editor.getText().toString();
            editor.setEnabled(false);
            v.setEnabled(false);
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(false);
            IO.execute(() -> {
                try {
                    write(file, ALIAS, text);
                    task.finish(Result.OK, null);
                    activity.runOnUiThread(() -> {
                        if (activity.isDestroyed()) return;
                        dialog.dismiss();
                        Toast.makeText(activity, "Draft saved on this device.", Toast.LENGTH_SHORT).show();
                    });
                } catch (Exception e) {
                    task.finish(Result.FAILED, Reason.storage);
                    activity.runOnUiThread(() -> {
                        if (!dialog.isShowing()) return;
                        editor.setEnabled(true);
                        v.setEnabled(true);
                        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(true);
                        dialog.setMessage("Could not save. Copy your text or try again.");
                    });
                }
            });
        });
    }

    private static SecretKey key(String alias, boolean create) throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (store.containsAlias(alias) || !create) return (SecretKey) store.getKey(alias, null);
        KeyGenerator generator = KeyGenerator.getInstance("AES", "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return generator.generateKey();
    }

    static String read(AtomicFile file, String alias) throws Exception {
        byte[] bytes = file.readFully();
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key(alias, false), new GCMParameterSpec(128, bytes, 0, 12));
        return new String(cipher.doFinal(bytes, 12, bytes.length - 12), StandardCharsets.UTF_8);
    }

    static void write(AtomicFile file, String alias, String text) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key(alias, true));
        byte[] sealed = cipher.doFinal(text.getBytes(StandardCharsets.UTF_8));
        if (cipher.getIV().length != 12) throw new IllegalStateException();
        FileOutputStream out = file.startWrite();
        try {
            out.write(cipher.getIV());
            out.write(sealed);
            file.finishWrite(out);
        } catch (Exception e) {
            file.failWrite(out);
            throw e;
        }
    }
}
