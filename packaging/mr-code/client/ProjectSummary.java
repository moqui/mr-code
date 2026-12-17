package org.moqui.mrcode;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/** Pure preview rules. Do not execute project files or parse settings as commands. */
final class ProjectSummary {
    static final int MAX_ENTRIES = 200;
    static final int MAX_README = 16384;
    static final int MAX_HISTORY = 1024 * 1024;
    final StringBuilder entries = new StringBuilder();
    int count, excluded, large, unknown;
    long bytes;
    boolean git, submodules, partial;

    static String safe(String name) {
        return name == null ? "(unnamed)" : name.substring(0, Math.min(100, name.length()))
                .replaceAll("[\\p{C}/\\\\]", "�");
    }

    boolean add(String name, boolean folder, long size) {
        if (count >= MAX_ENTRIES) { partial = true; return false; }
        count++;
        String key = name == null ? "" : name.toLowerCase(Locale.ROOT);
        if (key.equals(".git")) git = true;
        if (key.equals(".gitmodules")) submodules = true;
        if (key.isEmpty() || key.startsWith(".") || key.equals("node_modules") ||
                key.contains("secret") || key.contains("credential") ||
                key.endsWith(".key") || key.endsWith(".pem") || key.endsWith(".p12") ||
                key.equals("id_rsa") || key.equals("id_ed25519")) {
            excluded++;
            return false;
        }
        if (!folder) {
            if (size < 0 || size > Long.MAX_VALUE - bytes) unknown++;
            else bytes += size;
            if (size > 1024 * 1024) large++;
        }
        entries.append(folder ? "▸ " : "   ").append(safe(name)).append(folder ? "/" : "").append('\n');
        return !folder && (key.equals("readme") || key.equals("readme.md") || key.equals("readme.txt"));
    }

    boolean canOpen(String name, boolean folder) {
        int before=excluded;
        add(name,folder,0);
        if(partial || excluded!=before || !safe(name).equals(name))return false;
        String s=name.toLowerCase(Locale.ROOT);
        if(s.contains("password") || s.contains("token") || s.contains("apikey") || s.contains("private_key"))return false;
        return folder || s.equals("readme") || s.matches(".+[.](java|kt|js|jsx|ts|tsx|rs|py|go|cpp|c|h|md|txt|css|html|swift|rb|vue|sql)");
    }

    String describe() {
        return "Root only · " + count + (partial ? "+ entries (partial)" : " entries") +
            "\n" + excluded + " excluded · " + large + " over 1 MB · " + unknown + " unknown sizes" +
            "\n" + bytes + " known bytes in listed files" +
            "\n" + (git ? "Git metadata present" : "No Git metadata seen") +
            (submodules ? " · Submodule settings present" : "") +
            "\nBranch, revision and local edits are unverified.\n\n" + entries;
    }

    static String read(InputStream stream, int limit) throws IOException {
        if (stream == null) throw new IOException("Unavailable");
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int n;
        while ((n = stream.read(buffer, 0, Math.min(limit + 1 - out.size(), buffer.length))) > 0) {
            if (out.size() + n > limit) throw new IOException("Preview limit exceeded");
            out.write(buffer, 0, n);
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}
