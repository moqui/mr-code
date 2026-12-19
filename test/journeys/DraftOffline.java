package journeys;

import fake.Network;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import journeys.Journey.Step;

import static journeys.Journey.check;
import static journeys.Journey.same;

/**
 * Story DraftOffline on the Android client: the offline draft of the top bar (LocalDraft.open). The draft is sealed
 * with a Keystore key in the app's no-backup storage, outlives the app process and is never sent anywhere.
 */
public final class DraftOffline {
    public static final Step[] STEPS = {
        new Step("cdo1o Offline draft before the entry page shows: Offline task, its note and What do you want to do?", "cdo1o"),
        new Step("cdo2t Save: Draft saved on this device.; of 32769 typed characters 32768 are kept", "cdo2t"),
        new Step("cdo3r A saved draft survives the end of the app process and a restart; the file holds no plain text", "cdo3r"),
        new Step("cdo4n A saved draft is never sent: connecting and signing in send no request with its text", "cdo4n"),
        new Step("cdo5l A deleted Keystore key: Cannot unlock the draft. Cancel to keep it or delete it. and Save off", "cdo5l"),
        new Step("cdo6f A full storage: Could not save. Copy your text or try again. and the text stays in the field", "cdo6f"),
        new Step("cdo7c Cancel keeps the earlier saved text; Delete empties the draft", "cdo7c"),
    };

    static final String TASK = "Add a test for total() in cart.js";

    static void cdo1o() {
        Network net = Code.network();
        Phone phone = new Phone().launch();
        check(phone.web() == null, "the browser has not started");
        phone.tap("Offline draft");
        phone.sameTitle("Offline task");
        same("This draft stays on this device. Anyone who can open the app can read it. Copy the text when connected.", phone.message(), "the note");
        same("What do you want to do?", String.valueOf(phone.field().getHint()), "the field");
        same("", phone.field().getText().toString(), "an empty draft");
        check(phone.field().isEnabled(), "the field is on");
        phone.draw();
        phone.sameTitle("Offline task");
        check(net.requests.isEmpty(), "no request: " + net.requests);
    }

    static Phone save(String text) {
        Phone phone = new Phone().open();
        phone.tap("Offline draft");
        phone.field().getText().clear();
        phone.type(text);
        phone.tap("Save");
        return phone;
    }

    static String reopen(Phone phone) {
        phone.tap("Offline draft");
        phone.sameTitle("Offline task");
        return phone.field().getText().toString();
    }

    static void cdo2t() {
        Code.network();
        Phone phone = save(TASK);
        same("Draft saved on this device.", phone.toast(), "the message");
        check(phone.dialog() == null, "the dialog closes");
        same(TASK, reopen(phone), "the saved text");
        phone.tap("Cancel");
        String longText = "a".repeat(32769);
        phone.tap("Offline draft");
        phone.field().getText().clear();
        phone.type(longText);
        same(32768, phone.field().getText().length(), "the characters kept in the field");
        phone.tap("Save");
        same(32768, reopen(phone).length(), "the characters saved");
    }

    static void cdo3r() throws Exception {
        Code.network();
        save(TASK);
        Journey.inNewProcess(DraftOffline.class, "afterRestart");
        Journey.inNewProcess(DraftOffline.class, "afterRestart");
        byte[] stored = Files.readAllBytes(new java.io.File(System.getProperty("journey.device"), "no_backup/local-task").toPath());
        check(!new String(stored, StandardCharsets.ISO_8859_1).contains("cart.js"), "the stored draft is sealed");
    }

    static void afterRestart() { same(TASK, reopen(new Phone().open()), "the saved text after a restart"); }

    static void cdo4n() throws Exception {
        Network net = Code.network();
        save(TASK);
        Journey.inNewProcess(DraftOffline.class, "connectAndSignIn");
        check(!net.requests.isEmpty(), "the phone talked to the computer");
        synchronized (net.requests) {
            for (Network.Request r : net.requests) check(!r.url.contains("cart.js") && !r.body.contains("cart.js"), "no request carries the draft: " + r);
        }
    }

    static void connectAndSignIn() {
        Phone phone = Code.connected();
        phone.web().navigate("https://example.org:8443/Login?next=/qapps/code", true, false);
        phone.web().navigate(Code.WORKBENCH, true, false);
        for (String load : phone.web().loads) check(!load.contains("cart.js"), "no page load carries the draft: " + load);
        check(phone.web().interfaces.keySet().equals(java.util.Collections.singleton("moquiIssueReport")),
            "the page gets no bridge to the draft: " + phone.web().interfaces.keySet());
    }

    static void cdo5l() {
        Code.network();
        Phone phone = save(TASK);
        fake.AndroidKeyStore.delete("local-task");
        phone.tap("Offline draft");
        same("Cannot unlock the draft. Cancel to keep it or delete it.", phone.message(), "the message");
        phone.see("(Save, off)");
        check(!phone.field().isEnabled(), "the field stays off");
    }

    static void cdo6f() {
        Code.network();
        Phone phone = new Phone().open();
        phone.tap("Offline draft");
        phone.type(TASK);
        phone.device.full = true;
        phone.tap("Save");
        same("Could not save. Copy your text or try again.", phone.message(), "the message");
        same(TASK, phone.field().getText().toString(), "the text stays");
        check(phone.field().isEnabled(), "the field is on again");
        phone.see("(Save)", "(Delete)");
    }

    static void cdo7c() {
        Code.network();
        Phone phone = save(TASK);
        phone.tap("Offline draft");
        phone.field().getText().clear();
        phone.type("Something else");
        phone.tap("Cancel");
        same(TASK, reopen(phone), "the earlier saved text");
        phone.tap("Delete");
        same("", reopen(phone), "an empty field after Delete");
    }
}
