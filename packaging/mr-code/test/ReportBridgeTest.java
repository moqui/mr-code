package org.moqui.mrcode;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

/** Run: java org.moqui.mrcode.ReportBridgeTest path/to/MainActivity.java */
public final class ReportBridgeTest {
    private static int failures;

    private static void check(String name, ReportBridge.Action expected, ReportBridge.Action actual) {
        if (expected == actual) System.out.println("ok   " + name);
        else { failures++; System.out.println("FAIL " + name + ": expected " + expected + ", got " + actual); }
    }

    public static void main(String[] args) throws Exception {
        String server = "code.example:8443";
        String page = "https://code.example:8443/qapps/code";
        check("open from the connected Workbench", ReportBridge.Action.OPEN, ReportBridge.decide("open", page, server, true));
        check("event code from the connected Workbench", ReportBridge.Action.TRACE, ReportBridge.decide("A01", page, server, true));
        check("error code from the connected Workbench", ReportBridge.Action.TRACE, ReportBridge.decide("E02", page, server, true));
        check("no server connected", ReportBridge.Action.NONE, ReportBridge.decide("open", "file:///android_asset/index.html", null, true));
        check("another origin", ReportBridge.Action.NONE, ReportBridge.decide("open", "https://other.example/qapps/code", server, true));
        check("origin prefix trick", ReportBridge.Action.NONE, ReportBridge.decide("open", "https://code.example:8443.other.example/", server, true));
        check("plain http", ReportBridge.Action.NONE, ReportBridge.decide("open", "http://code.example:8443/qapps/code", server, true));
        check("app without focus", ReportBridge.Action.NONE, ReportBridge.decide("open", page, server, false));
        check("free text", ReportBridge.Action.NONE, ReportBridge.decide("my password", page, server, true));
        check("lower-case code", ReportBridge.Action.NONE, ReportBridge.decide("a01", page, server, true));
        check("null message", ReportBridge.Action.NONE, ReportBridge.decide(null, page, server, true));

        String main = new String(Files.readAllBytes(Paths.get(args[0])), StandardCharsets.UTF_8);
        boolean registered = main.contains("addJavascriptInterface(") && main.contains("\"moquiIssueReport\")")
                && main.contains("ReportBridge.decide(");
        if (registered) System.out.println("ok   MainActivity registers moquiIssueReport through ReportBridge");
        else { failures++; System.out.println("FAIL MainActivity does not register moquiIssueReport through ReportBridge"); }

        if (failures > 0) { System.out.println(failures + " failed"); System.exit(1); }
        System.out.println("all passed");
    }
}
