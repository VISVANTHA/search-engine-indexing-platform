package frontend;

import shared.AppConfig;
import shared.BuildContext;
import shared.VersionInfo;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public final class FrontendApplication {
    private FrontendApplication() {
    }

    public static void main(String[] args) throws Exception {
        VersionInfo versionInfo = resolveVersionInfo();
        AppConfig configuration = AppConfig.load();
        String backendUrl = configuration.getBackendBaseUrl();
        int port = configuration.getFrontendPort();
        if (args != null) {
            for (int i = 0; i < args.length; i++) {
                if ("--port".equals(args[i]) && i + 1 < args.length) {
                    port = Integer.parseInt(args[i + 1]);
                }
                if ("--backend".equals(args[i]) && i + 1 < args.length) {
                    backendUrl = args[i + 1];
                }
            }
        }

        SearchClient client = new SearchClient(backendUrl);
        try {
            client.indexDocuments();
        } catch (Exception ex) {
            System.err.println("Index warmup skipped/failed: " + ex.getMessage());
        }

        SearchController controller = new SearchController(
                client,
                versionInfo.getBranch(),
                versionInfo.getFrontendJava(),
                port
        );
        controller.start();
        System.out.println("Frontend listening at " + controller.baseUrl());
        System.out.println("Backend target " + backendUrl);
        System.out.println("Branch " + versionInfo.getBranch()
                + " FE=" + versionInfo.getFrontendJava()
                + " BE=" + versionInfo.getBackendJava());

        Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
            @Override
            public void run() {
                controller.stop();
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
        return BuildContext.fromBranch(branch.trim()).toVersionInfo();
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
