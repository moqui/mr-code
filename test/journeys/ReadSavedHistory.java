package journeys;

import fake.Device;
import java.util.Arrays;
import journeys.Journey.Step;

import static journeys.Journey.check;
import static journeys.Journey.same;

/** Story ReadSavedHistory on the Android client: the saved history list, reading and removing (ProjectPreview.savedHistory, remove). */
public final class ReadSavedHistory {
    public static final Step[] STEPS = {
        new Step("csh1n Read saved history on a clean install: No saved history on this device.", "csh1n"),
        new Step("csh2l An imported project with no network: On this device with the project", "csh2l"),
        new Step("csh3o The project: 250 saved messages; Read and page to the end: Done", "csh3o"),
        new Step("csh4u A deleted Keystore key: Cannot unlock saved history.", "csh4u"),
        new Step("csh5r Remove: Remove local history? and The original export stays unchanged.; Removed from this device.", "csh5r"),
        new Step("csh6f A read-only storage: Could not remove this project.", "csh6f"),
    };

    static Phone imported(String... projects) {
        Phone phone = new Phone().open();
        String uri = Device.now.documents.file("history.json", Code.bytes(Code.export()));
        for (String p : projects) { Code.importProject(phone, uri, p); phone.settle(); }
        return phone;
    }

    static Phone saved(Phone phone) { return phone.tap("Open project").tap("Read saved history"); }

    static void csh1n() {
        Code.network();
        Phone phone = saved(new Phone().open());
        same("No saved history on this device.", phone.toast(), "the message");
        check(phone.dialog() == null, "no list: " + phone.screen());
    }

    static void csh2l() {
        Phone phone = imported("Alpha");
        System.getProperties().remove("journey.net");
        saved(phone);
        phone.sameTitle("On this device");
        CharSequence[] items = phone.dialog().items();
        check(items.length == 1 && items[0].toString().matches("Alpha project · [0-9a-f]{8}"), "the project: " + Arrays.toString(items));
    }

    static void csh3o() {
        Code.network();
        Phone phone = saved(imported("Alpha")).tapItemStarting("Alpha project · ");
        same("250 saved messages", phone.message(), "the count");
        phone.tap("Read");
        phone.sameTitle("1–20 of 250");
        while (!phone.title().equals("241–250 of 250")) phone.tap("Next");
        phone.see("(Previous)", "(Done)");
        phone.tap("Done");
        check(phone.dialog() == null, "the reader closes");
    }

    static void csh4u() {
        Code.network();
        Phone phone = imported("Alpha");
        fake.AndroidKeyStore.delete("project-history-v1");
        saved(phone);
        same("Cannot unlock saved history.", phone.toast(), "the message");
    }

    static void csh5r() {
        Code.network();
        Phone phone = imported("Alpha");
        byte[] before = phone.device.documents.files.get("history.json").clone();
        saved(phone).tapItemStarting("Alpha project · ").tap("Remove");
        phone.sameTitle("Remove local history?");
        check(phone.message().matches("Alpha project · [0-9a-f]{8}\nThe original export stays unchanged."), "the question: " + phone.message());
        phone.tap("Remove");
        same("Removed from this device.", phone.toast(), "the message");
        check(Arrays.equals(before, phone.device.documents.files.get("history.json")), "the export file is unchanged");
        saved(phone);
        same("No saved history on this device.", phone.toast(), "nothing saved now");
    }

    static void csh6f() {
        Code.network();
        Phone phone = imported("Alpha", "Beta");
        phone.device.full = true;
        saved(phone).tapItemStarting("Alpha project · ").tap("Remove").tap("Remove");
        same("Could not remove this project.", phone.toast(), "the message");
    }
}
