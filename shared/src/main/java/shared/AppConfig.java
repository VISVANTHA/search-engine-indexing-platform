package shared;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public final class AppConfig {
    private final int backendPort;
    private final int frontendPort;
    private final String backendBaseUrl;
    private final int topN;

    public AppConfig(int backendPort, int frontendPort, String backendBaseUrl, int topN) {
        this.backendPort = backendPort;
        this.frontendPort = frontendPort;
        this.backendBaseUrl = backendBaseUrl;
        this.topN = topN;
    }

    public static AppConfig load() {
        Properties properties = new Properties();
        try (InputStream in = open()) {
            if (in != null) {
                properties.load(in);
            }
        } catch (IOException ignored) {
            // defaults
        }
        int backendPort = Integer.parseInt(properties.getProperty("backend.port", "8080"));
        int frontendPort = Integer.parseInt(properties.getProperty("frontend.port", "8081"));
        String backendBaseUrl = properties.getProperty("backend.base.url", "http://127.0.0.1:8080");
        int topN = Integer.parseInt(properties.getProperty("top.n", "10"));
        return new AppConfig(backendPort, frontendPort, backendBaseUrl, topN);
    }

    private static InputStream open() throws IOException {
        InputStream classpath = AppConfig.class.getClassLoader().getResourceAsStream("config/search.properties");
        if (classpath != null) {
            return classpath;
        }
        return new FileInputStream("config/search.properties");
    }

    public int getBackendPort() {
        return backendPort;
    }

    public int getFrontendPort() {
        return frontendPort;
    }

    public String getBackendBaseUrl() {
        return backendBaseUrl;
    }

    public int getTopN() {
        return topN;
    }
}
