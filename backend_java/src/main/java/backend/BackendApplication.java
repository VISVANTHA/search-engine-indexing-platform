package backend;

import indexing.IndexConfiguration;
import shared.BuildContext;
import shared.VersionInfo;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public final class BackendApplication {
    private BackendApplication() {
    }

    public static void main(String[] args) throws Exception {
        VersionInfo versionInfo = resolveVersionInfo();
        IndexConfiguration configuration = IndexConfiguration.load();
        int port = configuration.getBackendPort();
        if (args != null) {
            for (int i = 0; i < args.length; i++) {
                if ("--port".equals(args[i]) && i + 1 < args.length) {
                    port = Integer.parseInt(args[i + 1]);
                }
            }
        }

        DocumentService documentService = new DocumentService();
        IndexService indexService = new IndexService(configuration, documentService);
        SearchService searchService = new SearchService(indexService);
        indexService.rebuildIndex();

        SearchApi api = new SearchApi(indexService, searchService, versionInfo, port);
        api.start();
        System.out.println("Backend listening at " + api.baseUrl());
        System.out.println("Health UI at " + api.baseUrl() + "/ui");
        System.out.println("Branch " + versionInfo.getBranch()
                + " FE=" + versionInfo.getFrontendJava()
                + " BE=" + versionInfo.getBackendJava());

        Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
            @Override
            public void run() {
                api.stop();
            }
        }));

        Thread.currentThread().join();
    }

    static VersionInfo resolveVersionInfo() {
        String branch = System.getProperty("search.branch");
        if (branch == null || branch.trim().isEmpty()) {
            branch = System.getenv("SEARCH_BRANCH");
        }
        if (branch == null || branch.trim().isEmpty()) {
            branch = readGitBranch();
        }
        if (branch == null || branch.trim().isEmpty()) {
            branch = "Java_FE8_BE11";
        }
        BuildContext context = BuildContext.fromBranch(branch.trim());
        return context.toVersionInfo();
    }

    private static String readGitBranch() {
        try {
            Process process = new ProcessBuilder("git", "branch", "--show-current")
                    .redirectErrorStream(true)
                    .start();
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
            try {
                String line = reader.readLine();
                process.waitFor();
                return line;
            } finally {
                reader.close();
            }
        } catch (Exception ex) {
            return null;
        }
    }
}
