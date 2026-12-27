package journeys;

import fake.Device;
import java.util.Arrays;
import journeys.Journey.Step;
import org.json.JSONObject;

import static journeys.Journey.check;
import static journeys.Journey.same;

/**
 * Story ImportHistory on the Android client: the history preview, review and the resumable import into encrypted
 * local storage (ProjectPreview.inspect, select, page, save; ProjectHistory.parse, merge) with the export of
 * Code.export(): two projects of 250 messages each.
 */
public final class ImportHistory {
    public static final Step[] STEPS = {
        new Step("cih1e Open project, Import history: History preview and its note", "cih1e"),
        new Step("cih2p Choose export and the test export: Choose a project with two projects of 250 messages", "cih2p"),
        new Step("cih3b format v2, an export over 1 MB, a duplicate message id: Cannot read this export. Choose a project-history.v1 JSON file up to 1 MB.", "cih3b"),
        new Step("cih4r A project: Review before saving with 50 content fields omitted · 250 attachments skipped and the warning", "cih4r"),
        new Step("cih5t Review text: 1–20 of 250, [content omitted] for token and address texts, Next and Previous", "cih5t"),
        new Step("cih6s Save on device on the last page: 250 imported · 0 already present", "cih6s"),
        new Step("cih7f A full storage: Import stopped. Retry the same export to resume. Check storage or changed messages.", "cih7f"),
        new Step("cih8i The import stops after the second checkpoint and the app ends; the same export again: 150 imported · 100 already present", "cih8i"),
        new Step("cih9c Message 4 changed in the export: Import stopped. … and the saved text of message 4 unchanged", "cih9c"),
    };

    static final String STOPPED = "Import stopped. Retry the same export to resume. Check storage or changed messages.";
    static final String UNREADABLE = "Cannot read this export. Choose a project-history.v1 JSON file up to 1 MB.";

    static Phone chooseExport(String uri) {
        Phone phone = new Phone().open();
        phone.tap("Open project").tap("Import history").tap("Choose export");
        Code.pick(phone, uri);
        return phone.settle();
    }

    static String export() { return Device.now.documents.file("history.json", Code.bytes(Code.export())); }

    static void cih1e() {
        Code.network();
        Phone phone = new Phone().open().tap("Open project").tap("Import history");
        phone.sameTitle("History preview");
        same("Choose a project-history.v1 JSON export up to 1 MB. Select a project to review before saving. Live databases and sign-in files are unsupported."
            + "\n\nYour selection stays on this device. No upload, execution or saved access. A cloud provider may fetch files.", phone.message(), "the note");
        phone.tap("Choose export");
        android.content.Intent picker = (android.content.Intent) phone.device.launches.get(0)[0];
        same(android.content.Intent.ACTION_OPEN_DOCUMENT, picker.getAction(), "the system document picker");
        same("application/json", picker.getType(), "JSON files");
    }

    static void cih2p() {
        Code.network();
        Phone phone = chooseExport(export());
        phone.sameTitle("Choose a project");
        CharSequence[] items = phone.dialog().items();
        same(2, items.length, "two projects: " + Arrays.toString(items));
        check(items[0].toString().matches("Alpha project · [0-9a-f]{8} · 250 messages"), "Alpha: " + items[0]);
        check(items[1].toString().matches("Beta project · [0-9a-f]{8} · 250 messages"), "Beta: " + items[1]);
    }

    static void unreadable(byte[] content) {
        Phone phone = chooseExport(Device.now.documents.file("bad" + Device.now.documents.files.size() + ".json", content));
        phone.sameTitle("Preview unavailable");
        same(UNREADABLE, phone.message(), "the message");
        phone.tap("Close");
    }

    static void cih3b() {
        Code.network();
        unreadable(Code.bytes(Code.export().put("format", "project-history.v2")));
        JSONObject big = Code.export();
        big.getJSONArray("projects").getJSONObject(0).put("name", "x".repeat(1024 * 1024));
        unreadable(Code.bytes(big));
        JSONObject dup = Code.export();
        dup.getJSONArray("projects").getJSONObject(0).getJSONArray("threads").getJSONObject(0).getJSONArray("messages").getJSONObject(1).put("id", "m1");
        unreadable(Code.bytes(dup));
    }

    static Phone review() {
        Phone phone = chooseExport(export());
        phone.tapItemStarting("Alpha project · ");
        return phone;
    }

    static void cih4r() {
        Code.network();
        Phone phone = review();
        phone.sameTitle("Review before saving");
        same("Alpha project\n5 threads · 250 messages\n50 content fields omitted · 250 attachments skipped\n\n"
            + "Save read-only messages on this device. Anyone who can open this app can read them. Review the text first. "
            + "Automatic filtering can miss secrets. Settings, attachments and schedules stay out.", phone.message(), "the review");
        phone.see("(Cancel)", "(Report)", "(Review text)");
    }

    static void cih5t() {
        Code.network();
        Phone phone = review().tap("Review text");
        phone.sameTitle("1–20 of 250");
        String m = phone.message();
        check(m.startsWith("● Alpha thread 1\n\nuser\nAlpha message 1\n\n"), "the first thread and message: " + m.substring(0, 60));
        check(m.contains("user\n[content omitted]\n\n") && m.contains("assistant\n[content omitted]\n\n"), "the token and address texts are omitted: " + m);
        check(!m.contains("token") && !m.contains("https://"), "no token or address: " + m);
        phone.tap("Next");
        phone.sameTitle("21–40 of 250");
        phone.tap("Previous");
        phone.sameTitle("1–20 of 250");
    }

    static void cih6s() {
        Code.network();
        Phone phone = new Phone().open();
        Code.importProject(phone, export(), "Alpha");
        phone.settle();
        same("250 imported · 0 already present", phone.toast(), "the result");
    }

    static void cih7f() {
        Code.network();
        Phone phone = new Phone().open();
        phone.device.full = true;
        Code.importProject(phone, export(), "Alpha");
        phone.settle();
        same(STOPPED, phone.toast(), "the message");
    }

    static void cih8i() throws Exception {
        Code.network();
        Phone phone = new Phone().open();
        String uri = export();
        phone.device.writesLeft = 2;
        Code.importProject(phone, uri, "Alpha");
        phone.settle();
        same(STOPPED, phone.toast(), "the import stops after the second checkpoint");
        System.setProperty("journey.export", uri);
        Journey.inNewProcess(ImportHistory.class, "resume");
    }

    static void resume() {
        Phone phone = new Phone().open();
        phone.device.documents.files.put("history.json", Code.bytes(Code.export()));
        Code.importProject(phone, System.getProperty("journey.export"), "Alpha");
        phone.settle();
        same("150 imported · 100 already present", phone.toast(), "the import resumes");
        phone.tap("Open project").tap("Read saved history").tapItemStarting("Alpha project · ");
        same("250 saved messages", phone.message(), "all 250 saved");
    }

    static void cih9c() {
        Code.network();
        Phone phone = new Phone().open();
        Code.importProject(phone, export(), "Alpha");
        phone.settle();
        JSONObject changed = Code.export();
        changed.getJSONArray("projects").getJSONObject(0).getJSONArray("threads").getJSONObject(0).getJSONArray("messages").getJSONObject(3).put("text", "Edited message four");
        String uri = phone.device.documents.file("changed.json", Code.bytes(changed));
        Code.importProject(phone, uri, "Alpha");
        phone.settle();
        same(STOPPED, phone.toast(), "a changed history is refused");
        phone.tap("Open project").tap("Read saved history").tapItemStarting("Alpha project · ");
        same("250 saved messages", phone.message(), "the saved project");
        phone.tap("Read");
        String m = phone.message();
        check(m.contains("assistant\nAlpha message 4\n\n") && !m.contains("Edited message four"), "message 4 is unchanged: " + m);
    }
}
