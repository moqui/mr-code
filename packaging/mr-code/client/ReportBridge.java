package org.moqui.mrcode;

/** Decides what a message from the Workbench page may do. Pure logic so a JVM test can check it. */
final class ReportBridge {
    enum Action { NONE, OPEN, TRACE }

    private ReportBridge() {}

    /**
     * Only the connected server's top-level page, while the app has focus, may open the native report
     * editor or add a fixed event code. The page cannot set, send or read report data.
     */
    static Action decide(String message, String pageUrl, String server, boolean focused) {
        if (message == null || pageUrl == null || server == null || server.isEmpty() || !focused) return Action.NONE;
        if (!pageUrl.startsWith("https://" + server + "/")) return Action.NONE;
        if ("open".equals(message)) return Action.OPEN;
        if (message.length() == 3 && message.matches("[A-Z][0-9]{2}")) return Action.TRACE;
        return Action.NONE;
    }
}
