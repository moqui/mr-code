package journeys;

import fake.Network;
import journeys.Journey.Step;

import static journeys.Journey.check;
import static journeys.Journey.same;

/** Story WorkOffline on the Android client: a server error or a lost network on a Workbench page, and the local tools offline. */
public final class WorkOffline {
    public static final Step[] STEPS = {
        new Step("cwo1s The server answers 503 for the Workbench: Server unavailable. You can draft a task offline. and the entry page", "cwo1s"),
        new Step("cwo2e The network fails on reload: a toast with the WebView error text and the entry page", "cwo2e"),
        new Step("cwo3d Offline, Offline draft and Read saved history both open", "cwo3d"),
        new Step("cwo7b The server is back: the app opens the Workbench by itself", "cwo7b"),
    };

    static void cwo1s() {
        Network net = Code.network();
        Phone phone = Code.connected();
        phone.web().httpError(503);
        same("Server unavailable. You can draft a task offline.", phone.toast(), "the message");
        same(Phone.HOME, phone.page(), "the entry page");
    }

    static void cwo2e() {
        Network net = Code.network();
        Phone phone = Code.connected();
        phone.web().error("net::ERR_INTERNET_DISCONNECTED");
        same("net::ERR_INTERNET_DISCONNECTED", phone.toast(), "the WebView error text");
        same(Phone.HOME, phone.page(), "the entry page");
    }

    static void cwo3d() {
        Phone phone = ReadSavedHistory.imported("Alpha");
        System.getProperties().remove("journey.net");
        phone.tap("Offline draft");
        phone.sameTitle("Offline task");
        phone.tap("Cancel");
        phone.tap("Open project").tap("Read saved history");
        phone.sameTitle("On this device");
    }

    static void cwo7b() throws Exception {
        Network net = Code.network();
        Journey.inNewProcess(ReturnToServer.class, "firstConnection");
        net.descriptor = null;
        System.getProperties().put("journey.expect", ConnectServer.UNREACHABLE);
        Journey.inNewProcess(ReturnToServer.class, "startFails");
        net.descriptor = new String[]{"200", Network.valid("env-alpha")};
        Phone phone = new Phone().open();
        same(Code.WORKBENCH, phone.page(), "the Workbench opens by itself");
        check(phone.dialog() == null, "no dialog");
    }
}
