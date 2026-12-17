package org.moqui.mrcode;

import java.io.IOException;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

public final class ProjectHistoryTest {
    static void require(boolean value) { if (!value) throw new AssertionError(); }

    static JSONObject export() throws Exception {
        JSONArray projects = new JSONArray();
        for (int p = 0; p < 2; p++) {
            JSONArray threads = new JSONArray();
            projects.put(new JSONObject().put("id","p"+p).put("name","Same title")
                .put("threads",threads).put("settings","private-canary").put("schedules","private-canary"));
            for (int t = 0; t < 25; t++) {
                JSONArray messages = new JSONArray();
                threads.put(new JSONObject().put("id","t"+t).put("title","Thread "+t).put("messages",messages));
                for (int m = 0; m < 10; m++) {
                    String text = m == 0 ? "token=private-canary" : m == 1 ? "https://private-canary" : "Message "+m;
                    messages.put(new JSONObject().put("id","m"+m).put("role","user").put("text",text)
                        .put("attachments",new JSONArray().put("private-canary")).put("cookie","private-canary"));
                }
            }
        }
        return new JSONObject().put("format","project-history.v1").put("sourceId","sample").put("projects",projects);
    }

    public static void main(String[] args) throws Exception {
        JSONObject original = export();
        String raw = original.toString();
        List<ProjectHistory.Selection> projects = ProjectHistory.parse(raw);
        require(projects.size() == 2 && !projects.get(0).id.equals(projects.get(1).id));
        JSONObject retained = new JSONObject();
        try {
            ProjectHistory.merge(retained, projects.get(0), state -> { throw new IOException("storage full"); });
            throw new AssertionError();
        } catch (IOException expected) { require(retained.length()==0); }
        ProjectHistory.Result retrySame = ProjectHistory.merge(retained, projects.get(0), state -> {});
        require(retrySame.added==250 && retrySame.skipped==0);
        String[] disk = {"{}"};
        int[] writes = {0};
        try {
            ProjectHistory.merge(new JSONObject(), projects.get(0), state -> {
                if (++writes[0] == 3) throw new IOException("simulated interruption");
                disk[0] = state;
            });
            throw new AssertionError();
        } catch (IOException expected) { require(expected.getMessage().contains("interruption")); }
        require(new JSONObject(disk[0]).length() == 1);
        ProjectHistory.Result resumed = ProjectHistory.merge(new JSONObject(disk[0]), projects.get(0), state -> disk[0]=state);
        require(resumed.added == 150 && resumed.skipped == 100);
        for (int i = 0; i < 2; i++) {
            ProjectHistory.Result retry = ProjectHistory.merge(new JSONObject(disk[0]), projects.get(0), state -> { throw new AssertionError(); });
            require(retry.added == 0 && retry.skipped == 250);
        }
        ProjectHistory.merge(new JSONObject(disk[0]), projects.get(1), state -> disk[0]=state);
        JSONObject store = new JSONObject(disk[0]);
        require(store.length() == 2 && !disk[0].contains("private-canary"));
        for (ProjectHistory.Selection project : projects) {
            require(project.threads == 25 && project.attachments == 250 && project.omitted == 50);
            JSONArray rows = store.getJSONObject(project.id).getJSONArray("rows");
            require(rows.length() == 250);
            for (int i=0; i<250; i++) require(rows.getJSONObject(i).getString("text")
                .equals(i%10 < 2 ? ProjectHistory.REDACTED : "Message " + i%10));
        }
        require(raw.equals(original.toString()));
        projects.get(0).rows.getJSONObject(3).put("text","edited");
        try {
            ProjectHistory.merge(store, projects.get(0), state -> { throw new AssertionError(); });
            throw new AssertionError();
        } catch (IOException expected) { require(expected.getMessage().contains("changed")); }
        System.out.println("2 projects, 50 threads, 500 messages: retries, ordering, redaction and changed source passed");
    }
}
