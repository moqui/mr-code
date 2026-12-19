package journeys;

import fake.Network;
import journeys.Journey.Step;

import static journeys.Journey.check;
import static journeys.Journey.same;

/**
 * Story ConnectServer on the Android client: the descriptor check, "Verify this computer", each failure message, the
 * origin lock of the WebView and Back (MainActivity.shouldOverrideUrlLoading, connect, checkServer, onBackPressed).
 * The address rules of the entry page (connect.js) are in EntryPage.test.cjs.
 */
public final class ConnectServer {
    public static final Step[] STEPS = {
        new Step("ccn1a Continue to sign in with example.org:8443: the check reads https://example.org:8443/.well-known/moqui/agent-code with no redirects and 10 s limits", "ccn1a"),
        new Step("ccn3l http://127.0.0.1:8080 on Android: nothing opens and no request", "ccn3l"),
        new Step("ccn4v A valid descriptor: Verify this computer with the address, Environment … and the note; nothing loads yet", "ccn4v"),
        new Step("ccn5d The descriptor answers 401, then 403: This server denied access. Check your permissions.", "ccn5d"),
        new Step("ccn6n No network, a slow reply, 302, then 500: Cannot reach this computer. Check the connection or use Open project.", "ccn6n"),
        new Step("ccn7c 404, protocol 2, an empty environmentId, moquiNativeEngine false: This server does not offer a compatible Workbench.", "ccn7c"),
        new Step("ccn8k Connect loads the sign-in page; after a restart the same environment opens with no dialog", "ccn8k"),
        new Step("ccn9x Cancel: nothing loads and no automatic check on the next start; Report opens the report editor", "ccn9x"),
        new Step("ccnas Sign-in on the same origin opens; a redirect to another host, plain http or user info does not", "ccnas"),
        new Step("ccnbb Back on a Workbench page shows the entry page; Back again closes the app", "ccnbb"),
        new Step("ccnco Open older node: its own web client opens with no descriptor request", "ccnco"),
        new Step("ccndf A failed check keeps the entry page and opens no older node", "ccndf"),
        new Step("ccnv2 A V2 descriptor with workbenchPath /agent-code/ opens /agent-code/, remembers it on restart, and Back steps inside the server before returning home", "ccnv2"),
    };

    static void ccn1a() {
        Network net = Code.network();
        Phone phone = new Phone().open();
        same(Phone.HOME, phone.page(), "the entry page");
        check(net.requests.isEmpty(), "no request before Continue to sign in");
        check(!Code.submit(phone, "https://example.org:8443/qapps/code"), "the app checks first and does not load the Workbench");
        phone.settle();
        same(1, net.requests.size(), "one request");
        Network.Request r = net.requests.get(0);
        same("https://example.org:8443/.well-known/moqui/agent-code", r.url, "the descriptor address");
        same("GET", r.method, "the method");
        same(false, r.redirects, "redirects followed");
        same(10000, r.connectTimeout, "the connect limit");
        same(10000, r.readTimeout, "the read limit");
    }

    static void ccn3l() {
        Network net = Code.network();
        Phone phone = new Phone().open();
        check(!Code.submit(phone, "http://127.0.0.1:8080/qapps/code"), "a loopback http page does not open");
        phone.settle();
        same(Phone.HOME, phone.page(), "the entry page stays");
        check(net.requests.isEmpty(), "no request: " + net.requests);
        check(phone.dialog() == null && phone.toasts().isEmpty(), "nothing shows: " + phone.screen() + " " + phone.toasts());
    }

    static void ccn4v() {
        Network net = Code.network();
        Phone phone = new Phone().open();
        Code.submit(phone, Code.WORKBENCH);
        phone.settle();
        phone.sameTitle("Verify this computer");
        same("https://example.org:8443\nEnvironment env-alpha\n\nThe server offers the Workbench. Check the address and environment before signing in. Local files stay on your device.",
            phone.message(), "the dialog text");
        phone.see("(Cancel)", "(Report)", "(Connect)");
        same(Phone.HOME, phone.page(), "nothing loads before Connect");
    }

    static void failure(Network net, String[] answer, String failure, String message) {
        Phone phone = new Phone().open();
        net.descriptor = answer;
        net.failure = failure;
        Code.submit(phone, Code.WORKBENCH);
        phone.settle();
        same(message, phone.toast(), "the message for " + (answer == null ? failure : answer[0] + " " + answer[1]));
        check(phone.dialog() == null, "no dialog: " + phone.screen());
        same(Phone.HOME, phone.page(), "the entry page stays");
    }

    static final String DENIED = "This server denied access. Check your permissions.";
    static final String UNREACHABLE = "Cannot reach this computer. Check the connection or use Open project.";
    static final String INCOMPATIBLE = "This server does not offer a compatible Workbench.";

    static void ccn5d() {
        Network net = Code.network();
        failure(net, new String[]{"401", ""}, null, DENIED);
        failure(net, new String[]{"403", ""}, null, DENIED);
    }

    static void ccn6n() {
        Network net = Code.network();
        failure(net, null, "unreachable", UNREACHABLE);
        failure(net, null, "timeout", UNREACHABLE);
        failure(net, new String[]{"302", ""}, null, UNREACHABLE);
        failure(net, new String[]{"500", ""}, null, UNREACHABLE);
    }

    static void ccn7c() {
        Network net = Code.network();
        failure(net, new String[]{"404", ""}, null, INCOMPATIBLE);
        failure(net, new String[]{"200", "{\"protocol\":2,\"environmentId\":\"env-alpha\",\"capabilities\":{\"moquiNativeEngine\":true}}"}, null, INCOMPATIBLE);
        failure(net, new String[]{"200", "{\"protocol\":1,\"environmentId\":\"\",\"capabilities\":{\"moquiNativeEngine\":true}}"}, null, INCOMPATIBLE);
        failure(net, new String[]{"200", "{\"protocol\":1,\"environmentId\":\"env-alpha\",\"capabilities\":{\"moquiNativeEngine\":false}}"}, null, INCOMPATIBLE);
        failure(net, new String[]{"200", "<html>sign in</html>"}, null, INCOMPATIBLE);
    }

    static void ccn8k() throws Exception {
        Network net = Code.network();
        Code.connected();
        same(1, net.to(Network.DESCRIPTOR).size(), "one check");
        Journey.inNewProcess(ConnectServer.class, "restartSameEnvironment");
        same(2, net.to(Network.DESCRIPTOR).size(), "a new check at start");
    }

    static void restartSameEnvironment() {
        Phone phone = new Phone().open();
        check(phone.dialog() == null, "no dialog for the same environment: " + phone.screen());
        same(Code.WORKBENCH, phone.page(), "the Workbench opens");
    }

    static void ccn9x() throws Exception {
        Network net = Code.network();
        Phone phone = new Phone().open();
        Code.submit(phone, Code.WORKBENCH);
        phone.settle();
        phone.tap("Cancel");
        same(Phone.HOME, phone.page(), "nothing loads");
        same(1, phone.web().loads.size(), "only the entry page loaded");
        Journey.inNewProcess(ConnectServer.class, "noAutomaticCheck");
        same(1, net.to(Network.DESCRIPTOR).size(), "no check on the next start");
        Code.submit(phone, Code.WORKBENCH);
        phone.settle();
        phone.tap("Report");
        phone.see("Report an issue", "Leave out personal details and passwords.");
    }

    static void noAutomaticCheck() {
        Phone phone = new Phone().open();
        same(Phone.HOME, phone.page(), "the entry page");
        check(phone.dialog() == null, "no dialog");
    }

    static void ccnas() {
        Network net = Code.network();
        Phone phone = Code.connected();
        check(phone.web().navigate("https://example.org:8443/Login?next=/qapps/code", true, false), "the sign-in page of the same origin opens");
        check(phone.web().navigate(Code.WORKBENCH, true, false), "the Workbench after sign-in opens");
        check(!phone.web().navigate("https://login.other.example/authorize", true, false), "a sign-in redirect to another host does not open");
        check(!phone.web().navigate("https://other.example/qapps/code", true, true), "a link to another host does not open");
        check(!phone.web().navigate("http://example.org:8443/qapps/code", true, true), "plain http does not open");
        check(!phone.web().navigate("https://owner@example.org:8443/qapps/code", true, true), "user info does not open");
        same(Code.WORKBENCH, phone.page(), "the WebView stays on the connected server");
    }

    static void ccnbb() {
        Network net = Code.network();
        Phone phone = Code.connected();
        phone.back();
        same(Phone.HOME, phone.page(), "the entry page");
        check(!phone.app.isFinishing(), "the app stays open");
        phone.back();
        check(phone.app.isFinishing(), "Back on the entry page closes the app");
    }

    static void ccnco() {
        Network net = Code.network();
        Phone phone = new Phone().open();
        check(Code.submit(phone, "https://old.example.org/"), "the older node's own web client opens");
        same("https://old.example.org/", phone.page(), "its page");
        phone.settle();
        check(net.to(Network.DESCRIPTOR).isEmpty(), "no descriptor request");
        check(phone.dialog() == null, "no dialog");
    }

    static void ccndf() {
        Network net = Code.network();
        net.descriptor = new String[]{"404", ""};
        Phone phone = new Phone().open();
        Code.submit(phone, Code.WORKBENCH);
        phone.settle();
        same(Phone.HOME, phone.page(), "the entry page stays");
        same(java.util.List.of(Phone.HOME), phone.web().loads, "no older node or other page loads");
    }

    static void ccnv2() throws Exception {
        Network net = Code.network();
        net.descriptor = new String[]{"200", "{\"protocol\":1,\"environmentId\":\"env-v2\",\"workbenchPath\":\"/agent-code/\",\"capabilities\":{\"moquiNativeEngine\":true}}"};
        Phone phone = new Phone().open();
        Code.submit(phone, Code.WORKBENCH);
        phone.settle();
        phone.sameTitle("Verify this computer");
        phone.tap("Connect");
        String v2Root = "https://" + Code.HOST + "/agent-code/";
        same(v2Root, phone.page(), "V2 descriptor routes to /agent-code/");
        check(phone.web().navigate(v2Root + "thread-1", true, true), "same-origin thread route opens");
        same(v2Root + "thread-1", phone.page(), "thread route is loaded");
        phone.back();
        same(v2Root, phone.page(), "Back steps to previous same-origin server page");
        phone.back();
        same(Phone.HOME, phone.page(), "Back at server root returns to entry page");
        Journey.inNewProcess(ConnectServer.class, "restartV2Environment");
        same(2, net.to(Network.DESCRIPTOR).size(), "one check per start");
    }

    static void restartV2Environment() {
        Phone phone = new Phone().open();
        check(phone.dialog() == null, "no dialog for the same V2 environment: " + phone.screen());
        same("https://" + Code.HOST + "/agent-code/", phone.page(), "the V2 workbench opens directly on restart");
    }
}
