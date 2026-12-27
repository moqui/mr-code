package journeys;

import fake.Network;
import java.util.List;
import journeys.Journey.Step;
import org.json.JSONObject;

import static journeys.Journey.check;
import static journeys.Journey.expectFailure;
import static journeys.Journey.same;

/**
 * Story ReportIssue on the Android client: the native report editor (org.moqui.mobile.IssueReport, compiled as
 * released) with the bundled report route and a fake report service. The packet and receipt rules have their own
 * contract in tests/report.
 */
public final class ReportIssue {
    public static final Step[] STEPS = {
        new Step("cre1o Report an issue from More options, from Open a project and from Report in Verify this computer: the heading and the note", "cre1o"),
        new Step("cre2u No report route and no directory app: Issue service unavailable. Update your apps and reopen this form. and Send off", "cre2u"),
        new Step("cre3t Anonymous report to the service host; of 4001 typed characters 4000 are kept", "cre3t"),
        new Step("cre4a After a folder preview, Show details lists the actions and no folder name; the switch off: Include actions in future reports", "cre4a"),
        new Step("cre5e Send with no text: Describe the problem and no request", "cre5e"),
        new Step("cre6s Send two lines: Sending…, one request with the first line as title, Report submitted after the receipt; reopened empty", "cre6s"),
        new Step("cre7n No receipt, then a wrong operation id: No confirmation. Check your connection and retry.; Retry keeps the operation id", "cre7n"),
        new Step("cre8f Cancel: nothing is sent and the field is empty on reopen", "cre8f"),
        new Step("crebx Include recent app actions is off by default (phase next)", "crebx"),
        new Step("crecb The Workbench page's report button opens the native editor; another origin cannot (phase next)", "crecb"),
    };

    static final String NOTE = "Leave out personal details and passwords.";

    static Phone editor(Phone phone) {
        phone.tap("More options").tap("Report an issue");
        return phone;
    }

    static void seeEditor(Phone phone) {
        check(phone.dialog() != null && phone.dialog().view() != null, "the editor is open: " + phone.screen());
        phone.see("Report an issue | " + NOTE + " | [What went wrong?]");
    }

    static void cre1o() {
        Network net = Code.network();
        Phone phone = new Phone().open();
        editor(phone);
        seeEditor(phone);
        phone.tap("Cancel");
        phone.tap("Open project").tap("Report an issue");
        seeEditor(phone);
        phone.tap("Cancel");
        Code.submit(phone, Code.WORKBENCH);
        phone.settle();
        phone.sameTitle("Verify this computer");
        phone.tap("Report");
        seeEditor(phone);
    }

    static void cre2u() {
        Code.network();
        Phone phone = new Phone().open();
        phone.device.assets.clear();
        editor(phone);
        phone.see("Issue service unavailable. Update your apps and reopen this form.");
        check(!phone.find("Send").isEnabled(), "Send is off");
    }

    static void cre3t() {
        Code.network();
        Phone phone = editor(new Phone().open());
        phone.see("Anonymous report to reports.example.test");
        phone.type("b".repeat(4001));
        same(4000, phone.field().getText().length(), "the characters kept");
    }

    static void cre4a() {
        Code.network();
        Phone phone = new Phone().open();
        String tree = phone.device.documents.tree("cart", InspectFolder.testFolder(0));
        phone.tap("Open project").tap("Inspect a folder").tap("Choose folder");
        Code.pick(phone, tree);
        phone.settle().tap("Close");
        editor(phone);
        phone.tap("Show details");
        String s = phone.screen();
        check(s.contains("workspace.import.open · input · unknown") && s.contains("workspace.import.open · data · ok")
            && s.contains("workspace.import.open · ui · ok"), "the actions of the preview (I00, D01, U01): " + s);
        check(!s.contains("cart") && !s.contains("README"), "no folder or file name: " + s);
        phone.tap("Include recent app actions");
        phone.see("Include actions in future reports");
    }

    static void cre5e() {
        Network net = Code.network();
        Phone phone = editor(new Phone().open());
        phone.tap("Send");
        same("Describe the problem", String.valueOf(phone.field().getError()), "the field error");
        check(net.to("/org/-/do/submitReport").isEmpty(), "no request");
    }

    static void cre6s() {
        Network net = Code.network();
        Code.acceptReports(net);
        Phone phone = editor(new Phone().open());
        phone.type("The diff stays blank\nIt opens after a reload.");
        net.hold();
        phone.tap("Send");
        check(phone.find("Sending…") != null && !phone.field().isEnabled(), "Sending… while the service answers");
        check(phone.toasts().isEmpty(), "no Report submitted before the receipt");
        net.release();
        phone.settle();
        same("Report submitted", phone.toast(), "the receipt");
        check(phone.dialog() == null, "the editor closes");
        List<Network.Request> sent = net.to("/org/-/do/submitReport");
        same(1, sent.size(), "one request");
        same(Code.SUBMIT, sent.get(0).url, "the service route");
        JSONObject p = Code.packet(sent.get(0).body);
        same("The diff stays blank", p.getString("title"), "the title");
        same("The diff stays blank\nIt opens after a reload.", p.getString("body"), "the text");
        same("team/mr-code", p.getString("project"), "the project");
        check(p.getString("operationId").matches("[0-9a-f-]{36}"), "an operation id");
        editor(phone);
        same("", phone.field().getText().toString(), "an empty field on reopen");
    }

    static void cre7n() {
        Network net = Code.network();
        net.reports = body -> new String[]{"200", "{\"accepted\":true}"};
        Phone phone = editor(new Phone().open());
        phone.type("The diff stays blank");
        phone.tap("Send");
        phone.see("No confirmation. Check your connection and retry.", "Retry");
        net.reports = body -> new String[]{"200", "{\"accepted\":true,\"operationId\":\"another\"}"};
        phone.tap("Retry");
        phone.see("No confirmation. Check your connection and retry.");
        Code.acceptReports(net);
        phone.tap("Retry");
        same("Report submitted", phone.toast(), "submitted on the last retry");
        List<Network.Request> sent = net.to("/org/-/do/submitReport");
        same(3, sent.size(), "three tries");
        String id = Code.packet(sent.get(0).body).getString("operationId");
        for (Network.Request r : sent) same(id, Code.packet(r.body).getString("operationId"), "the same operation id");
    }

    static void cre8f() {
        Network net = Code.network();
        Phone phone = editor(new Phone().open());
        phone.type("Not sent");
        phone.tap("Cancel");
        check(net.to("/org/-/do/submitReport").isEmpty(), "nothing is sent");
        editor(phone);
        same("", phone.field().getText().toString(), "an empty field on reopen");
    }

    static void crebx() throws Exception {
        Code.network();
        Phone phone = new Phone().open();
        phone.tap("Open project").tap("Try an offline sample").tap("Close");
        editor(phone);
        android.widget.Switch actions = null;
        for (android.view.View v : Phone.all(phone.dialog().view())) if (v instanceof android.widget.Switch) actions = (android.widget.Switch) v;
        check(actions != null, "the editor has the app actions switch");
        android.widget.Switch shown = actions;
        expectFailure("crebx", "the release records and attaches recent app actions by default; open PR #9 turns the switch off by default",
            () -> check(!shown.isChecked(), "Include recent app actions is off by default"));
    }

    static void crecb() throws Exception {
        Network net = Code.network();
        Phone phone = Code.connected();
        expectFailure("crecb", "the release WebView has no moquiIssueReport bridge, so the Workbench report button does nothing; open PR #11 adds it", () -> {
            Object bridge = phone.web().interfaces.get("moquiIssueReport");
            check(bridge != null, "the Workbench page has the moquiIssueReport bridge");
            java.lang.reflect.Method post = bridge.getClass().getMethod("postMessage", String.class);
            post.setAccessible(true);
            post.invoke(bridge, "open");
            phone.settle();
            check(phone.dialog() != null && phone.screen().contains(NOTE), "the native editor opens: " + phone.screen());
            phone.tap("Cancel");
            phone.web().navigate("https://other.example/", true, true);
            check(!phone.web().navigate("https://other.example/", true, true), "another origin does not open");
        });
    }
}
