package org.moqui.mrcode;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

public final class ProjectSummaryTest {
    private static void require(boolean passed) {
        if (!passed) throw new AssertionError();
    }
    public static void main(String[] args) throws Exception {
        ProjectSummary files = new ProjectSummary();
        require(files.canOpen("src",true) && files.canOpen("App.kt",false));
        for(String hidden:new String[]{".git","../escape.js","key.pem","api-token.txt","binary.exe",".env","credentials.txt"})
            require(!files.canOpen(hidden,false));
        ProjectSummary s = new ProjectSummary();
        require(!s.add(".git", true, 0));
        require(!s.add(".gitmodules", false, 100));
        require(!s.add(".env", false, 1));
        require(!s.add("credentials.json", false, 2));
        require(!s.add("secret.pem", false, 3));
        require(!s.add("node_modules", true, 0));
        require(s.add("README.md", false, 10));
        require(!s.add("README.md", true, 0));
        require(!s.add("file\nspoof", false, -1));
        require(!s.add("large.bin", false, 2 * 1024 * 1024));
        require(s.excluded == 6 && s.git && s.submodules && s.large == 1 && s.unknown == 1);
        require(!s.describe().contains("file\nspoof") && !s.describe().contains(".env"));
        require(s.bytes == 10 + 2 * 1024 * 1024);
        for (int i = 0; i < 500; i++) s.add("another", false, 1);
        require(s.partial && s.count == ProjectSummary.MAX_ENTRIES);
        byte[] text = "test".getBytes(StandardCharsets.UTF_8);
        require(ProjectSummary.read(new ByteArrayInputStream(text), 4).equals("test"));
        try {
            ProjectSummary.read(new ByteArrayInputStream(text), 3);
            throw new AssertionError();
        } catch (IOException expected) { /* Over the limit. */ }
        System.out.println("Project preview rules passed");
    }
}
