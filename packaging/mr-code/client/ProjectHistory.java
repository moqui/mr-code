package org.moqui.mrcode;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

/** Import plain conversation content only. Never retain the source document or its connection fields. */
final class ProjectHistory {
    private static final Pattern PRIVATE = Pattern.compile(
        "(?i)pass(word|phrase|wd)?|credential|secret|cookie|token|auth(entication|orization)?|bearer|api[ _-]?key|"
        + "private[ _-]?key|ssh-|BEGIN [A-Z ]*KEY|://|www\\.|[a-z0-9_+/-]{24}|[a-z0-9._-]+@|"
        + "gh[pousr]_|sk-|AKIA|[\\p{Cc}&&[^\\n\\t]]|\\p{Cf}");
    private static final int CHUNK = 50;
    static final int MAX_STORED = 4 * 1024 * 1024;
    static final String REDACTED = "[content omitted]";

    interface Checkpoint { void write(String state) throws Exception; }

    static final class Selection {
        final String id;
        final String title;
        final JSONArray rows = new JSONArray();
        int threads, attachments, omitted;
        Selection(String id, String title) { this.id = id; this.title = title; }
        String summary() {
            return title + "\n" + threads + " threads · " + rows.length() + " messages\n" +
                omitted + " content fields omitted · " + attachments + " attachments skipped";
        }
    }

    static final class Result {
        int added, skipped;
        String summary() { return added + " imported · " + skipped + " already present"; }
    }

    private static String hash(String input) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
        StringBuilder hex = new StringBuilder();
        for (byte b : digest) hex.append(Integer.toHexString((b & 255) | 256).substring(1));
        return hex.toString();
    }

    private static String id(JSONObject value, String key) throws Exception {
        Object raw = value.get(key);
        if (!(raw instanceof String) || ((String) raw).trim().isEmpty() || ((String) raw).length() > 256)
            throw new IOException("Missing stable ID");
        return hash((String) raw);
    }

    private static String safe(Object value, int limit) {
        if (!(value instanceof String)) return REDACTED;
        String text = ((String)value).trim();
        return text.isEmpty() || text.length() > limit || PRIVATE.matcher(text).find() ? REDACTED : text;
    }

    static List<Selection> parse(String text) throws Exception {
        if (text.length() > ProjectSummary.MAX_HISTORY) throw new IOException("Export too large");
        JSONObject data = new JSONObject(text);
        if (!"project-history.v1".equals(data.getString("format"))) throw new IOException("Wrong format");
        String source = id(data, "sourceId");
        List<Selection> available = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        JSONArray projects = data.getJSONArray("projects");
        if (projects.length() == 0 || projects.length() > 100) throw new IOException("Project count");
        int total = 0;
        for (int i = 0; i < projects.length(); i++) {
            JSONObject project = projects.getJSONObject(i);
            String key = hash(source + id(project, "id"));
            if (!seen.add(key)) throw new IOException("Duplicate project");
            Selection selected = new Selection(key, safe(project.opt("name"), 100));
            if (selected.title.equals(REDACTED)) selected.omitted++;
            JSONArray threads = project.getJSONArray("threads");
            selected.threads = threads.length();
            for (int j = 0; j < threads.length(); j++) {
                JSONObject thread = threads.getJSONObject(j);
                String threadId = hash(key + id(thread, "id"));
                if (!seen.add(threadId)) throw new IOException("Duplicate thread");
                String title = safe(thread.opt("title"), 120);
                if (title.equals(REDACTED)) selected.omitted++;
                JSONArray messages = thread.getJSONArray("messages");
                for (int k = 0; k < messages.length(); k++) {
                    if (++total > 5000) throw new IOException("Message count");
                    JSONObject message = messages.getJSONObject(k);
                    String messageId = hash(threadId + id(message, "id"));
                    if (!seen.add(messageId)) throw new IOException("Duplicate message");
                    String role = message.optString("role", "");
                    boolean allowed = role.equals("user") || role.equals("assistant");
                    String body = allowed ? safe(message.opt("text"), 8192) : REDACTED;
                    if (body.equals(REDACTED)) selected.omitted++;
                    if (message.has("attachments")) selected.attachments += message.getJSONArray("attachments").length();
                    selected.rows.put(new JSONObject().put("id", messageId).put("threadId", threadId)
                        .put("title", title).put("role", allowed ? role : "omitted").put("text", body));
                }
            }
            if (selected.rows.length() > 0) available.add(selected);
        }
        if (available.isEmpty()) throw new IOException("No messages");
        return available;
    }

    // Each checkpoint commits a complete prefix. A changed source must never overwrite the saved prefix.
    static Result merge(JSONObject archive, Selection project, Checkpoint checkpoint) throws Exception {
        // Modify a private copy. Failed writes must not appear committed on an in-memory retry.
        JSONObject staged = new JSONObject(archive.toString());
        JSONObject saved = staged.optJSONObject(project.id);
        if (saved == null) {
            saved = new JSONObject().put("title", project.title).put("rows", new JSONArray());
            staged.put(project.id, saved);
        }
        JSONArray prior = saved.getJSONArray("rows");
        Result result = new Result();
        if (!saved.getString("title").equals(project.title) || prior.length() > project.rows.length())
            throw new IOException("History changed");
        for (int i = 0; i < prior.length(); i++) {
            JSONObject previous = prior.getJSONObject(i), next = project.rows.getJSONObject(i);
            for (String key : new String[]{"id","threadId","title","role","text"})
                if (!previous.getString(key).equals(next.getString(key))) throw new IOException("History changed");
            result.skipped++;
        }
        for (int i = prior.length(); i < project.rows.length(); i++) {
            prior.put(project.rows.get(i));
            result.added++;
            if (result.added % CHUNK == 0 || i + 1 == project.rows.length()) {
                String encoded = staged.toString();
                if (encoded.getBytes(StandardCharsets.UTF_8).length > MAX_STORED) throw new IOException("Archive full");
                checkpoint.write(encoded);
                archive.put(project.id, new JSONObject(saved.toString()));
            }
        }
        return result;
    }
}
