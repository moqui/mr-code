package journeys;

import fake.Documents;
import fake.Documents.Entry;
import java.util.ArrayList;
import java.util.List;
import journeys.Journey.Step;

import static journeys.Journey.check;
import static journeys.Journey.same;

/**
 * Story InspectFolder on the Android client: "Open project", the read-only folder preview and the offline sample
 * (ProjectPreview.choose, explain, inspect, folder, sample) against the fake document provider.
 */
public final class InspectFolder {
    public static final Step[] STEPS = {
        new Step("cif1o Open project: Open a project with its five choices", "cif1o"),
        new Step("cif2e Inspect a folder: Read-only folder and both notes", "cif2e"),
        new Step("cif3p Choose folder and the test folder: Inspecting on device and Reading your selection…", "cif3p"),
        new Step("cif4n No system document picker: No system file picker available.", "cif4n"),
        new Step("cif5b Back from the picker shows no dialog; Cancel while a cloud folder reads shows no preview", "cif5b"),
        new Step("cif6v The test folder: Read-only preview, partial entries, 6 excluded, 1 over 1 MB, Git metadata, no secrets, the README", "cif6v"),
        new Step("cif7r A 17 KB README: README inaccessible or larger than 16 KB.", "cif7r"),
        new Step("cif8u Access revoked during a read: Preview unavailable; Choose again shows Read-only folder", "cif8u"),
        new Step("cif9s Try an offline sample: Fail · got 1, Try change: Pass · got 5, Undo demo: Fail · got 1", "cif9s"),
    };

    static final String FOLDER_NOTE = "Browse up to 200 entries per folder. Read text files up to 64 KB. Android may offer broader access.\n\n"
        + "Your selection stays on this device. No upload, execution or saved access. A cloud provider may fetch files.";

    /** 205 entries: .git, .env, credentials.json, node_modules, id_rsa, deploy.pem (excluded), a 2 MB file, a README. */
    static List<Entry> testFolder(int readme) {
        List<Entry> e = new ArrayList<>();
        e.add(new Entry("d1", ".git", Documents.DIR, null, null));
        e.add(new Entry("f1", ".env", "text/plain", 20L, new byte[20]));
        e.add(new Entry("f2", "credentials.json", "application/json", 30L, new byte[30]));
        e.add(new Entry("d2", "node_modules", Documents.DIR, null, null));
        e.add(new Entry("f3", "id_rsa", "application/octet-stream", 40L, new byte[40]));
        e.add(new Entry("f4", "deploy.pem", "application/octet-stream", 50L, new byte[50]));
        e.add(new Entry("f5", "video.bin", "application/octet-stream", 2L * 1024 * 1024, null));
        byte[] text = readme <= 0 ? "# Cart\nA small shop cart.".getBytes() : "x".repeat(readme).getBytes();
        e.add(new Entry("f6", "README.md", "text/markdown", (long) text.length, text));
        e.add(new Entry("d3", "src", Documents.DIR, null, null));
        for (int i = 0; e.size() < 205; i++) e.add(new Entry("g" + i, "file" + i + ".js", "text/javascript", 100L, new byte[100]));
        return e;
    }

    static Phone chooseFolder(String tree) {
        Phone phone = new Phone().open();
        phone.tap("Open project").tap("Inspect a folder").tap("Choose folder");
        Code.pick(phone, tree);
        return phone;
    }

    static void cif1o() {
        Code.network();
        Phone phone = new Phone().open().tap("Open project");
        phone.sameTitle("Open a project");
        same("[Inspect a folder, Try an offline sample, Import history, Read saved history, Report an issue]",
            java.util.Arrays.toString(phone.dialog().items()), "the five choices");
        phone.see("(Close)");
    }

    static void cif2e() {
        Code.network();
        Phone phone = new Phone().open().tap("Open project").tap("Inspect a folder");
        phone.sameTitle("Read-only folder");
        same(FOLDER_NOTE, phone.message(), "both notes");
        phone.see("(Cancel)", "(Report)", "(Choose folder)");
        phone.tap("Choose folder");
        android.content.Intent picker = (android.content.Intent) phone.device.launches.get(0)[0];
        same(android.content.Intent.ACTION_OPEN_DOCUMENT_TREE, picker.getAction(), "the system folder picker");
    }

    static void cif3p() {
        Code.network();
        String tree = Device().documents.tree("cart", testFolder(0));
        Phone phone = chooseFolder(tree);
        phone.sameTitle("Inspecting on device");
        same("Reading your selection…", phone.message(), "the reading note");
        phone.settle();
        phone.sameTitle("Read-only preview");
    }

    static void cif4n() {
        Code.network();
        Phone phone = new Phone().open();
        phone.device.pickers = false;
        phone.tap("Open project").tap("Inspect a folder").tap("Choose folder");
        same("No system file picker available.", phone.toast(), "the message");
    }

    static void cif5b() {
        Code.network();
        Phone phone = new Phone().open();
        phone.tap("Open project").tap("Inspect a folder").tap("Choose folder");
        Object[] launch = phone.device.launches.remove(0);
        phone.app.journeyResult((Integer) launch[1], android.app.Activity.RESULT_CANCELED, null);
        phone.settle();
        check(phone.dialog() == null, "no dialog after Back from the picker: " + phone.screen());
        String tree = phone.device.documents.tree("cloud", testFolder(0));
        phone.device.documents.loading.add("cloud");
        phone.tap("Open project").tap("Inspect a folder").tap("Choose folder");
        Code.pick(phone, tree);
        phone.sameTitle("Inspecting on device");
        phone.dialog().getButton(android.app.AlertDialog.BUTTON_NEGATIVE).performClick();
        phone.settle();
        check(phone.dialog() == null, "no preview after Cancel: " + phone.screen());
    }

    static void cif6v() {
        Code.network();
        String tree = Device().documents.tree("cart", testFolder(0));
        Phone phone = chooseFolder(tree).settle();
        phone.sameTitle("Read-only preview");
        String m = phone.message();
        check(m.startsWith("Root only · 200+ entries (partial)\n6 excluded · 1 over 1 MB · 0 unknown sizes\n"), "the counts: " + m);
        check(m.contains("Git metadata present"), "Git metadata: " + m);
        check(m.contains("Branch, revision and local edits are unverified."), "the unverified note");
        check(!m.contains(".env") && !m.contains("credentials.json") && !m.contains("id_rsa") && !m.contains("deploy.pem"), "no secret file in the list: " + m);
        check(m.contains("▸ src/") && m.contains("   video.bin"), "folders and files: " + m);
        check(m.endsWith("\nREADME · plain text\n# Cart\nA small shop cart."), "the README: " + m.substring(Math.max(0, m.length() - 80)));
    }

    static fake.Device Device() { return fake.Device.now; }

    static void cif7r() {
        Code.network();
        String tree = Device().documents.tree("cart", testFolder(17 * 1024));
        Phone phone = chooseFolder(tree).settle();
        check(phone.message().endsWith("\nREADME inaccessible or larger than 16 KB."), "the README note: " + phone.message());
    }

    static void cif8u() {
        Code.network();
        String tree = Device().documents.tree("cart", testFolder(0));
        Device().documents.revoked.add("cart");
        Phone phone = chooseFolder(tree).settle();
        phone.sameTitle("Preview unavailable");
        same("Cannot read this folder. Choose another folder or check access.", phone.message(), "the message");
        phone.tap("Choose again");
        phone.sameTitle("Read-only folder");
    }

    static void cif9s() {
        Code.network();
        Phone phone = new Phone().open().tap("Open project").tap("Try an offline sample");
        phone.sameTitle("Sample · simulated");
        check(phone.message().contains("Fail · got 1"), "the failing sample: " + phone.message());
        phone.tap("Try change");
        check(phone.message().contains("Pass · got 5") && phone.message().contains("const total = (a, b) => a + b;"), "the change: " + phone.message());
        phone.tap("Undo demo");
        check(phone.message().contains("Fail · got 1"), "undone: " + phone.message());
        check(phone.message().contains("No commands or files are changed."), "the note");
    }
}
