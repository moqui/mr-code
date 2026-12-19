package journeys;

import fake.Network;
import journeys.Journey.Step;

import static journeys.Journey.check;
import static journeys.Journey.same;

/**
 * Story ReturnToServer on the Android client: the automatic check at start, "Environment changed", the failure
 * messages at start, and Back or another control during the check (MainActivity.startBrowser, checkServer,
 * onBackPressed). The verified address and environment live in the app's private preferences, which outlive the process.
 */
public final class ReturnToServer {
    public static final Step[] STEPS = {
        new Step("crt1s Open the app after a connection: the Workbench of the same computer and environment opens with no dialog", "crt1s"),
        new Step("crt2e A new environment id: Environment changed with the new environment; Connect opens the Workbench", "crt2e"),
        new Step("crt3f 403, no network, then 404 at start: the entry page and the specific message each time", "crt3f"),
        new Step("crt4n Cancel in Environment changed: the next start shows the entry page and sends no descriptor request", "crt4n"),
        new Step("crt5b Back during a slow check: Automatic connection stopped., no Workbench when the answer comes, no check next start", "crt5b"),
        new Step("crt6o Offline draft or Open project during a slow check: the dialog stays open when the answer comes", "crt6o"),
    };

    static void firstConnection() { Code.connected(); }

    static Network network() { return Code.network(); }

    static void crt1s() throws Exception {
        Network net = network();
        Journey.inNewProcess(ReturnToServer.class, "firstConnection");
        Phone phone = new Phone().open();
        check(phone.dialog() == null, "no dialog: " + phone.screen());
        same(Code.WORKBENCH, phone.page(), "the Workbench opens");
        same(2, net.to(Network.DESCRIPTOR).size(), "one check at each start");
    }

    static void crt2e() throws Exception {
        Network net = network();
        Journey.inNewProcess(ReturnToServer.class, "firstConnection");
        net.descriptor = new String[]{"200", Network.valid("env-beta")};
        Phone phone = new Phone().open();
        phone.sameTitle("Environment changed");
        check(phone.message().startsWith("https://example.org:8443\nEnvironment env-beta\n"), "the new environment: " + phone.message());
        same(Phone.HOME, phone.page(), "nothing loads before Connect");
        phone.tap("Connect");
        same(Code.WORKBENCH, phone.page(), "the Workbench opens");
    }

    static void crt3f() throws Exception {
        Network net = network();
        Object[][] cases = {
            {new String[]{"403", ""}, ConnectServer.DENIED},
            {null, ConnectServer.UNREACHABLE},
            {new String[]{"404", ""}, ConnectServer.INCOMPATIBLE},
        };
        Journey.inNewProcess(ReturnToServer.class, "firstConnection");
        for (Object[] c : cases) {
            net.descriptor = (String[]) c[0];
            net.failure = "unreachable";
            System.getProperties().put("journey.expect", c[1]);
            Journey.inNewProcess(ReturnToServer.class, "startFails");
        }
    }

    static void startFails() {
        Phone phone = new Phone().open();
        same(System.getProperty("journey.expect"), phone.toast(), "the message at start");
        same(Phone.HOME, phone.page(), "the entry page");
        check(phone.dialog() == null, "no dialog");
    }

    static void crt4n() throws Exception {
        Network net = network();
        Journey.inNewProcess(ReturnToServer.class, "firstConnection");
        net.descriptor = new String[]{"200", Network.valid("env-beta")};
        Journey.inNewProcess(ReturnToServer.class, "cancelChanged");
        int checks = net.to(Network.DESCRIPTOR).size();
        Phone phone = new Phone().open();
        same(Phone.HOME, phone.page(), "the entry page");
        same(checks, net.to(Network.DESCRIPTOR).size(), "no descriptor request");
    }

    static void cancelChanged() {
        Phone phone = new Phone().open();
        phone.sameTitle("Environment changed");
        phone.tap("Cancel");
        same(Phone.HOME, phone.page(), "nothing loads");
    }

    static void crt5b() throws Exception {
        Network net = network();
        Journey.inNewProcess(ReturnToServer.class, "firstConnection");
        net.hold();
        Phone phone = new Phone().open();
        same(2, net.to(Network.DESCRIPTOR).size(), "the check started");
        phone.back();
        same("Automatic connection stopped.", phone.toast(), "the message");
        check(!phone.app.isFinishing(), "Back stops the check and keeps the app open");
        net.release();
        phone.settle();
        same(Phone.HOME, phone.page(), "no Workbench opens when the answer comes");
        check(phone.dialog() == null, "no dialog when the answer comes: " + phone.screen());
        Journey.inNewProcess(ReturnToServer.class, "noCheckAtStart");
        same(2, net.to(Network.DESCRIPTOR).size(), "no check on the next start");
    }

    static void noCheckAtStart() {
        Phone phone = new Phone().open();
        same(Phone.HOME, phone.page(), "the entry page");
        check(phone.dialog() == null, "no dialog");
    }

    static void crt6o() throws Exception {
        Network net = network();
        Journey.inNewProcess(ReturnToServer.class, "firstConnection");
        for (String control : new String[]{"Offline draft", "Open project"}) {
            System.getProperties().put("journey.expect", control);
            Journey.inNewProcess(ReturnToServer.class, "controlDuringCheck");
        }
    }

    static void controlDuringCheck() {
        String control = System.getProperty("journey.expect");
        String title = control.equals("Offline draft") ? "Offline task" : "Open a project";
        Network.holdNow();
        Phone phone = new Phone().open();
        phone.tap(control);
        phone.sameTitle(title);
        Network.releaseNow();
        phone.settle();
        phone.sameTitle(title);
        same(Phone.HOME, phone.page(), "no Workbench opens behind the dialog");
    }
}
