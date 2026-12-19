package journeys;

import fake.Network;
import journeys.Journey.Step;

import static journeys.Journey.check;
import static journeys.Journey.same;

/**
 * Story MrCode (the whole app) on the Android client: the top bar, connect and sign in, the automatic connection and
 * Back, the local tools with no network, the offline draft across a process end, and a report.
 * The Workbench steps (cmr4a to cmr8o) run in the web app: test/journeys/workbench and the web app's own tests.
 */
public final class MrCode {
    public static final Step[] STEPS = {
        new Step("cmr1i The top bar: Open project, Offline draft and More options", "cmr1i"),
        new Step("cmr2c Continue to sign in, Verify this computer with the address and environment, Connect, sign in on the same origin", "cmr2c"),
        new Step("cmr3r Open again: the Workbench opens with no dialog; Back during the check: Automatic connection stopped.", "cmr3r"),
        new Step("cmr9f No network: Inspect a folder, Import history and Read saved history each open and send nothing", "cmr9f"),
        new Step("cmrad Offline draft saved, the process ended: the text is back and nothing was sent to the Workbench", "cmrad"),
        new Step("cmrcr More options, Report an issue, Send: Report submitted", "cmrcr"),
    };

    static void cmr1i() {
        Code.network();
        Phone phone = new Phone().open();
        same("Open project | Offline draft | ⋮ (More options)", phone.app.content.words(), "the top bar");
        same(Phone.HOME, phone.page(), "the entry page");
    }

    static void cmr2c() {
        Network net = Code.network();
        Phone phone = new Phone().open();
        Code.submit(phone, Code.WORKBENCH);
        phone.settle();
        phone.sameTitle("Verify this computer");
        check(phone.message().startsWith("https://example.org:8443\nEnvironment env-alpha\n"), "the address and environment: " + phone.message());
        phone.tap("Connect");
        same(Code.WORKBENCH, phone.page(), "the server's page loads");
        check(phone.web().navigate("https://example.org:8443/Login", true, false), "the sign-in page of the same origin");
        check(phone.web().navigate(Code.WORKBENCH, true, false), "the Workbench after sign-in");
    }

    static void cmr3r() throws Exception {
        Network net = Code.network();
        Journey.inNewProcess(ReturnToServer.class, "firstConnection");
        Journey.inNewProcess(ConnectServer.class, "restartSameEnvironment");
        net.hold();
        Phone phone = new Phone().open();
        phone.back();
        same("Automatic connection stopped.", phone.toast(), "the message");
        net.release();
        phone.settle();
        same(Phone.HOME, phone.page(), "the entry page");
        check(phone.dialog() == null, "no dialog when the stopped check answers: " + phone.screen());
    }

    static void cmr9f() {
        Network net = Code.network();
        net.descriptor = null;
        Phone phone = new Phone().open();
        String tree = phone.device.documents.tree("cart", InspectFolder.testFolder(0));
        phone.tap("Open project").tap("Inspect a folder").tap("Choose folder");
        Code.pick(phone, tree);
        phone.settle();
        phone.sameTitle("Read-only preview");
        phone.dialog().dismiss();
        String uri = phone.device.documents.file("history.json", Code.bytes(Code.export()));
        Code.importProject(phone, uri, "Alpha");
        phone.settle();
        same("250 imported · 0 already present", phone.toast(), "the import");
        phone.tap("Open project").tap("Read saved history");
        phone.sameTitle("On this device");
        check(net.requests.isEmpty(), "nothing goes to the network: " + net.requests);
    }

    static void cmrad() throws Exception {
        Network net = Code.network();
        net.descriptor = null;
        DraftOffline.save(DraftOffline.TASK);
        Journey.inNewProcess(DraftOffline.class, "afterRestart");
        net.descriptor = new String[]{"200", Network.valid("env-alpha")};
        Journey.inNewProcess(DraftOffline.class, "connectAndSignIn");
        synchronized (net.requests) {
            for (Network.Request r : net.requests) check(!r.body.contains("cart.js") && !r.url.contains("cart.js"), "nothing carries the draft: " + r);
        }
    }

    static void cmrcr() {
        Network net = Code.network();
        Code.acceptReports(net);
        Phone phone = ReportIssue.editor(new Phone().open());
        phone.type("The diff stays blank");
        phone.tap("Send");
        same("Report submitted", phone.toast(), "the receipt");
    }
}
