package journeys;

import fake.Network;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import org.json.JSONArray;
import org.json.JSONObject;

import static journeys.Journey.check;
import static journeys.Journey.same;

/** Shared set-ups of the client journeys: the test computer, a connected phone, the report service and exports. */
public final class Code {
    public static final String HOST = "example.org:8443";
    public static final String WORKBENCH = "https://" + HOST + "/qapps/code";
    public static final String ROUTE = "https://reports.example.test/org/team/mr-code/-/issues/report";
    public static final String SUBMIT = "https://reports.example.test/org/-/do/submitReport";

    /** The test computer and the report service on the network. */
    public static Network network() {
        return new Network().install();
    }

    /** The Owner submits the entry page with this address: connect.js sends the page to WORKBENCH (EntryPage.test.cjs). */
    public static boolean submit(Phone phone, String target) { return phone.web().navigate(target, true, true); }

    /** A first connection: the check, "Verify this computer", Connect. */
    public static Phone connected() {
        Phone phone = new Phone().open();
        submit(phone, WORKBENCH);
        phone.settle();
        phone.sameTitle("Verify this computer");
        phone.tap("Connect");
        same(WORKBENCH, phone.page(), "the Workbench loads");
        return phone;
    }

    /** The report service: it accepts each report and answers its operation id, unless told otherwise. */
    public static JSONObject packet(String body) {
        String v = body.substring(body.indexOf("packet=") + 7);
        return new JSONObject(URLDecoder.decode(v, StandardCharsets.UTF_8));
    }

    public static void acceptReports(Network net) {
        net.reports = body -> new String[]{"200", new JSONObject().put("accepted", true).put("operationId", packet(body).getString("operationId")).toString()};
    }

    /**
     * A project-history.v1 export with two projects, Alpha project and Beta project, of 5 threads and 250 messages
     * each. Messages 5, 10, 15, … hold a token or an address (50 omitted texts per project), and each message has one
     * attachment (250 skipped per project).
     */
    public static JSONObject export() {
        JSONArray projects = new JSONArray();
        for (String name : new String[]{"Alpha", "Beta"}) {
            JSONArray threads = new JSONArray();
            int n = 0;
            for (int t = 1; t <= 5; t++) {
                JSONArray messages = new JSONArray();
                for (int m = 1; m <= 50; m++) {
                    n++;
                    String text = n % 10 == 5 ? "Use token abc for the deploy" : n % 10 == 0 ? "See https://example.test/build" : name + " message " + n;
                    messages.put(new JSONObject().put("id", "m" + n).put("role", n % 2 == 1 ? "user" : "assistant").put("text", text)
                        .put("attachments", new JSONArray().put(new JSONObject().put("name", "shot" + n + ".png"))));
                }
                threads.put(new JSONObject().put("id", "t" + t).put("title", name + " thread " + t).put("messages", messages));
            }
            projects.put(new JSONObject().put("id", "p-" + name.toLowerCase()).put("name", name + " project").put("threads", threads));
        }
        return new JSONObject().put("format", "project-history.v1").put("sourceId", "source-1").put("projects", projects);
    }

    public static byte[] bytes(JSONObject o) { return o.toString().getBytes(StandardCharsets.UTF_8); }

    /** The Owner picks this document in the system picker the app opened. */
    public static void pick(Phone phone, String uri) {
        check(!phone.device.launches.isEmpty(), "the system picker opened");
        Object[] launch = phone.device.launches.remove(phone.device.launches.size() - 1);
        android.content.Intent result = new android.content.Intent((String) null).setData(android.net.Uri.parse(uri));
        phone.app.journeyResult((Integer) launch[1], android.app.Activity.RESULT_OK, result);
    }

    /** Open project → Import history → Choose export → the export → the project → Review text → Next to the end. */
    public static void importProject(Phone phone, String uri, String project) {
        phone.tap("Open project").tap("Import history").tap("Choose export");
        pick(phone, uri);
        phone.settle();
        phone.sameTitle("Choose a project");
        phone.tapItemStarting(project + " project · ");
        phone.tap("Review text");
        while (phone.title().matches(".*–\\d+ of \\d+") && phone.dialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE) != null
                && "Next".contentEquals(phone.dialog().getButton(android.app.AlertDialog.BUTTON_POSITIVE).getText())) phone.tap("Next");
        phone.tap("Save on device");
    }
}
