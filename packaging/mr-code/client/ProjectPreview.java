package org.moqui.mrcode;

import org.moqui.mrcode.StoryAttempts.Task;
import org.moqui.mrcode.StoryAttempts.Result;
import org.moqui.mrcode.StoryAttempts.Reason;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentResolver;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.CancellationSignal;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import android.widget.Toast;
import java.io.IOException;
import android.util.AtomicFile;
import java.io.File;
import java.util.List;
import java.util.ArrayList;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.JSONArray;
import org.json.JSONObject;
import org.moqui.mobile.IssueReport;

/** Android Storage Access Framework. No persisted grants, write operations, WebView bridge or network. */
final class ProjectPreview {
    static final int FOLDER = 811, HISTORY = 812;
    private static final ExecutorService IO = Executors.newFixedThreadPool(2);
    private static final ExecutorService ARCHIVE = Executors.newSingleThreadExecutor();
    private static final String STORE = "project-history-v1";
    private final Activity host;
    private CancellationSignal active;
    private StoryAttempts selection;

    ProjectPreview(Activity activity) { host = activity; }

    void choose() {
        new AlertDialog.Builder(host).setTitle("Open a project")
            .setItems(new String[]{"Inspect a folder", "Try an offline sample", "Import history", "Read saved history", "Report an issue"},
            (dialog, option) -> {
                if (option == 1) sample(false);
                else if (option == 4) report();
                else if (option == 3) savedHistory();
                else explain(option == 0 ? FOLDER : HISTORY);
            }).setNegativeButton("Close", null).show();
    }

    private void explain(int request) {
        boolean folder = request == FOLDER;
        new AlertDialog.Builder(host).setTitle(folder ? "Read-only folder" : "History preview")
            .setMessage((folder ? "Browse up to 200 entries per folder. Read text files up to 64 KB. Android may offer broader access."
                : "Choose a project-history.v1 JSON export up to 1 MB. Select a project to review before saving. Live databases and sign-in files are unsupported.") +
                "\n\nYour selection stays on this device. No upload, execution or saved access. A cloud provider may fetch files.")
            .setPositiveButton(folder ? "Choose folder" : "Choose export", (dialog, button) -> {
                Intent picker = new Intent(folder ? Intent.ACTION_OPEN_DOCUMENT_TREE : Intent.ACTION_OPEN_DOCUMENT);
                if (!folder) picker.addCategory(Intent.CATEGORY_OPENABLE).setType("application/json");
                picker.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                IssueReport.trace("I00");
                cancel();
                selection = StoryAttempts.start(folder ? Task.FOLDER : Task.PREVIEW);
                selection.ready();
                try { host.startActivityForResult(picker, request); }
                catch (android.content.ActivityNotFoundException denied) {
                    selection.finish(Result.FAILED, Reason.picker_missing);
                    IssueReport.trace("D02");
                    Toast.makeText(host, "No system file picker available.", Toast.LENGTH_LONG).show();
                }
            }).setNeutralButton("Report", (d,b) -> report()).setNegativeButton("Cancel", null).show();
    }

    void cancel() {
        if (selection != null) selection.finish(Result.CANCEL, Reason.picker_cancelled);
        selection = null;
        if (active != null) active.cancel();
        active = null;
    }

    void inspect(int request, Uri uri) {
        if (active != null) cancel();
        if (selection == null) selection = StoryAttempts.start(request == FOLDER ? Task.FOLDER : Task.PREVIEW);
        StoryAttempts task = selection;
        task.submit();
        if (uri == null || !"content".equals(uri.getScheme())) {
            task.finish(Result.FAILED, Reason.preview_unavailable);
            IssueReport.trace("D02"); return;
        }
        CancellationSignal token = new CancellationSignal();
        active = token;
        AlertDialog loading = new AlertDialog.Builder(host).setTitle("Inspecting on device")
            .setMessage("Reading your selection…").setNegativeButton("Cancel", (d,b) -> token.cancel())
            .setOnCancelListener(d -> token.cancel()).show();
        IO.execute(() -> {
            String summary;
            List<ProjectHistory.Selection> preview = null;
            boolean success;
            try {
                if (request == FOLDER) summary = folder(uri, token);
                else {
                    preview = ProjectHistory.parse(read(uri, ProjectSummary.MAX_HISTORY, token));
                    summary = "";
                }
                success = true;
            } catch (Exception | StackOverflowError error) {
                success = false;
                summary = request == FOLDER ? "Cannot read this folder. Choose another folder or check access."
                    : "Cannot read this export. Choose a project-history.v1 JSON file up to 1 MB.";
            }
            final List<ProjectHistory.Selection> choices = preview;
            final String result = summary;
            final boolean ok = success;
            host.runOnUiThread(() -> {
                if (host.isDestroyed() || host.isFinishing() || token != active) return;
                active = null;
                loading.dismiss();
                if (token.isCanceled()) { task.finish(Result.CANCEL, null); return; }
                task.finish(ok ? Result.OK : Result.FAILED, ok ? null : Reason.preview_unavailable);
                IssueReport.trace(ok ? "D01" : "D02");
                if (choices != null) {
                    select(choices);
                    IssueReport.trace("U01");
                    return;
                }
                AlertDialog.Builder summaryDialog = new AlertDialog.Builder(host).setTitle(ok ? "Read-only preview" : "Preview unavailable")
                    .setMessage(result).setPositiveButton("Close", null)
                    .setNeutralButton("Report", (d,b) -> report())
                    .setNegativeButton("Choose again", (d,b) -> explain(request));
                if(ok && request==FOLDER)summaryDialog.setPositiveButton("Browse files",(d,b)->
                    browse(uri,java.util.Collections.singletonList(DocumentsContract.getTreeDocumentId(uri)),null));
                summaryDialog.show();
                if (ok) IssueReport.trace("U01");
            });
        });
    }

    private void report() { IssueReport.show(host); }

    private void browse(Uri tree, List<String> trail, String file) {
        cancel();
        CancellationSignal token = new CancellationSignal();
        active = token;
        AlertDialog loading = new AlertDialog.Builder(host).setTitle("Opening read-only")
            .setNegativeButton("Cancel", (d,b) -> token.cancel()).setOnCancelListener(d -> token.cancel()).show();
        IO.execute(() -> {
            List<String> names = new ArrayList<>(), ids = new ArrayList<>();
            List<Boolean> folders = new ArrayList<>();
            String body = null;
            boolean partial = false;
            try {
                String id = trail.get(trail.size()-1);
                if (file != null) {
                    body = read(DocumentsContract.buildDocumentUriUsingTree(tree,id),65536,token);
                    if (body.indexOf(0)>=0) throw new IOException();
                } else {
                    Uri uri = DocumentsContract.buildChildDocumentsUriUsingTree(tree,id);
                    try (Cursor c = host.getContentResolver().query(uri,new String[]{Document.COLUMN_DOCUMENT_ID,
                            Document.COLUMN_DISPLAY_NAME,Document.COLUMN_MIME_TYPE},null,null,null,token)) {
                        if(c==null) throw new IOException();
                        ProjectSummary summary = new ProjectSummary();
                        while(c.moveToNext()){
                            token.throwIfCanceled();
                            String name=c.getString(1), child=c.getString(0);
                            boolean folder=Document.MIME_TYPE_DIR.equals(c.getString(2));
                            if(summary.count>=ProjectSummary.MAX_ENTRIES){ partial=true; break; }
                            if(!summary.canOpen(name,folder) || child==null || trail.contains(child)) continue;
                            names.add((folder ? "▸  " : "    ")+ProjectSummary.safe(name));
                            ids.add(child);
                            folders.add(folder);
                        }
                        partial |= c.getExtras().getBoolean(DocumentsContract.EXTRA_LOADING);
                    }
                }
            } catch(Exception unavailable){
                body="Cannot preview this selection. Choose a text file up to 64 KB.";
            }
            String text=body;
            boolean truncated=partial;
            host.runOnUiThread(() -> {
                if(host.isFinishing() || host.isDestroyed() || active!=token) return;
                active=null;
                loading.dismiss();
                if(token.isCanceled())return;
                AlertDialog.Builder ui=new AlertDialog.Builder(host).setTitle(file!=null?file:
                    (truncated?"Project files · partial":"Project files · read only"));
                if(text!=null)ui.setMessage(text);
                else if(names.isEmpty())ui.setMessage("No supported files here.");
                else ui.setItems(names.toArray(new String[0]),(d,i)->{
                    List<String> next=new ArrayList<>(trail);
                    next.add(ids.get(i));
                    browse(tree,next,folders.get(i)?null:names.get(i).trim());
                });
                if(trail.size()>1)ui.setNegativeButton("Up",(d,b)->browse(tree,new ArrayList<>(trail.subList(0,trail.size()-1)),null));
                ui.setPositiveButton("Close",null).setNeutralButton("Report",(d,b)->report()).show();
            });
        });
    }

    private String folder(Uri tree, CancellationSignal token) throws Exception {
        ContentResolver resolver = host.getContentResolver();
        String root = DocumentsContract.getTreeDocumentId(tree);
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, root);
        ProjectSummary result = new ProjectSummary();
        Uri readme = null;
        try (Cursor rows = resolver.query(children, new String[]{Document.COLUMN_DOCUMENT_ID,
                Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE}, null, null, null, token)) {
            if (rows == null) throw new IOException();
            while (rows.moveToNext()) {
                token.throwIfCanceled();
                if (result.add(rows.getString(1), Document.MIME_TYPE_DIR.equals(rows.getString(2)),
                        rows.isNull(3) ? -1 : rows.getLong(3)) && readme == null)
                    readme = DocumentsContract.buildDocumentUriUsingTree(tree, rows.getString(0));
                if (result.partial) break;
            }
            if (rows.getExtras().getBoolean(DocumentsContract.EXTRA_LOADING)) result.partial = true;
        }
        String text = result.describe();
        if (readme != null) {
            try { text += "\nREADME · plain text\n" + read(readme, ProjectSummary.MAX_README, token); }
            catch (IOException | SecurityException e) { text += "\nREADME inaccessible or larger than 16 KB."; }
        }
        return text;
    }

    private String read(Uri document, int limit, CancellationSignal token) throws IOException {
        token.throwIfCanceled();
        try (android.content.res.AssetFileDescriptor file = host.getContentResolver().openAssetFileDescriptor(document, "r", token)) {
            if (file == null || file.getLength() > limit) throw new IOException();
            try (InputStream in = file.createInputStream()) { return ProjectSummary.read(in, limit); }
        }
    }

    private void select(List<ProjectHistory.Selection> choices) {
        String[] labels = new String[choices.size()];
        for (int i = 0; i < choices.size(); i++) {
            ProjectHistory.Selection item = choices.get(i);
            labels[i] = item.title + " · " + item.id.substring(0, 8) + " · " + item.rows.length() + " messages";
        }
        new AlertDialog.Builder(host).setTitle("Choose a project").setItems(labels, (d,i) -> {
            ProjectHistory.Selection item = choices.get(i);
            new AlertDialog.Builder(host).setTitle("Review before saving")
                .setMessage(item.summary() + "\n\nSave read-only messages on this device. Anyone who can open this app can read them. " +
                    "Review the text first. Automatic filtering can miss secrets. Settings, attachments and schedules stay out.")
                .setPositiveButton("Review text", (dialog,b) -> page(item.rows, 0, item))
                .setNegativeButton("Cancel", null).setNeutralButton("Report", (dialog,b) -> report()).show();
        }).setNegativeButton("Cancel", null).setNeutralButton("Report", (d,b) -> report()).show();
    }

    private void page(JSONArray rows, int start, ProjectHistory.Selection selection) {
        int end = Math.min(rows.length(), start + 20);
        StringBuilder text = new StringBuilder();
        String thread = "";
        for (int i = start; i < end; i++) {
            JSONObject row = rows.optJSONObject(i);
            if (!thread.equals(row.optString("threadId"))) {
                thread = row.optString("threadId");
                text.append("● ").append(row.optString("title")).append("\n\n");
            }
            text.append(row.optString("role")).append("\n").append(row.optString("text")).append("\n\n");
        }
        AlertDialog.Builder view = new AlertDialog.Builder(host).setTitle((start+1) + "–" + end + " of " + rows.length())
            .setMessage(text.toString()).setNeutralButton("Report", (d,b) -> report());
        if (start > 0) view.setNegativeButton("Previous", (d,b) -> page(rows, start-20, selection));
        else view.setNegativeButton("Cancel", null);
        if (end < rows.length()) view.setPositiveButton("Next", (d,b) -> page(rows, end, selection));
        else if (selection != null) view.setPositiveButton("Save on device", (d,b) -> save(selection));
        else view.setPositiveButton("Done", null);
        view.show();
    }

    private AtomicFile archive() { return new AtomicFile(new File(host.getNoBackupFilesDir(), STORE)); }

    private JSONObject load(AtomicFile file) throws Exception {
        return file.getBaseFile().exists() ? new JSONObject(LocalDraft.read(file, STORE)) : new JSONObject();
    }

    private void announce(String text) {
        host.runOnUiThread(() -> {
            if (!host.isDestroyed() && !host.isFinishing()) Toast.makeText(host, text, Toast.LENGTH_LONG).show();
        });
    }

    private void save(ProjectHistory.Selection item) {
        StoryAttempts task = StoryAttempts.start(Task.IMPORT);
        IssueReport.trace("W00");
        ARCHIVE.execute(() -> {
            try {
                AtomicFile file = archive();
                ProjectHistory.Result result = ProjectHistory.merge(load(file), item, state -> LocalDraft.write(file, STORE, state));
                IssueReport.trace("W01");
                task.finish(Result.OK, null);
                announce(result.summary());
            } catch (Exception error) {
                IssueReport.trace("W02");
                task.finish(Result.FAILED, Reason.import_stopped);
                announce("Import stopped. Retry the same export to resume. Check storage or changed messages.");
            }
        });
    }

    private void savedHistory() {
        IssueReport.trace("L00");
        ARCHIVE.execute(() -> {
            try {
                JSONObject data = load(archive());
                List<String> ids = new ArrayList<>();
                data.keys().forEachRemaining(ids::add);
                String[] labels = new String[ids.size()];
                for (int i = 0; i < ids.size(); i++) {
                    String key = ids.get(i);
                    labels[i] = data.getJSONObject(key).getString("title") + " · " + key.substring(0, 8);
                }
                IssueReport.trace("L01");
                if (ids.isEmpty()) { announce("No saved history on this device."); return; }
                host.runOnUiThread(() -> {
                    if (host.isDestroyed() || host.isFinishing()) return;
                    new AlertDialog.Builder(host).setTitle("On this device").setItems(labels, (d,i) -> {
                        String key = ids.get(i);
                        JSONArray rows = data.optJSONObject(key).optJSONArray("rows");
                        new AlertDialog.Builder(host).setTitle(labels[i]).setMessage(rows.length() + " saved messages")
                            .setPositiveButton("Read", (dialog,b) -> page(rows, 0, null))
                            .setNeutralButton("Report", (dialog,b) -> report())
                            .setNegativeButton("Remove", (dialog,b) -> remove(key, labels[i])).show();
                    }).setNeutralButton("Report", (d,b) -> report()).setNegativeButton("Close", null).show();
                });
            } catch (Exception error) { IssueReport.trace("L02"); announce("Cannot unlock saved history."); }
        });
    }

    private void remove(String key, String title) {
        new AlertDialog.Builder(host).setTitle("Remove local history?").setMessage(title + "\nThe original export stays unchanged.")
            .setPositiveButton("Remove", (d,b) -> ARCHIVE.execute(() -> {
                try {
                    AtomicFile file = archive();
                    IssueReport.trace("W00");
                    JSONObject current = load(file);
                    current.remove(key);
                    if (current.length() == 0) file.delete();
                    else LocalDraft.write(file, STORE, current.toString());
                    IssueReport.trace("W01");
                    announce("Removed from this device.");
                } catch (Exception error) { IssueReport.trace("W02"); announce("Could not remove this project."); }
            })).setNeutralButton("Report", (d,b) -> report()).setNegativeButton("Cancel", null).show();
    }

    private void sample(boolean fixed) {
        AlertDialog.Builder demo = new AlertDialog.Builder(host).setTitle("Sample · simulated")
            .setMessage("cart.js · line 1\n" + (fixed ? "const total = (a, b) => a + b;" : "const total = (a, b) => a - b;") +
                "\n\ncart.test.js\ntotal(3, 2) === 5\n" + (fixed ? "Pass · got 5" : "Fail · got 1") +
                "\n\nProposed change\n− a - b\n+ a + b\n\nNo commands or files are changed.")
            .setNeutralButton("Report", (d,b) -> report())
            .setNegativeButton("Close", null);
        demo.setPositiveButton(fixed ? "Undo demo" : "Try change", (d,b) -> sample(!fixed)).show();
    }
}
