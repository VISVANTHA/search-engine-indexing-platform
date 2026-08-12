package indexing;

import shared.AppConfig;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

public class IndexConfiguration {
    private final Path indexPath;
    private final int topN;
    private final boolean useStopWords;
    private final int backendPort;
    private final int frontendPort;
    private final String backendBaseUrl;

    public IndexConfiguration(Path indexPath, int topN, boolean useStopWords,
                              int backendPort, int frontendPort, String backendBaseUrl) {
        this.indexPath = indexPath;
        this.topN = topN;
        this.useStopWords = useStopWords;
        this.backendPort = backendPort;
        this.frontendPort = frontendPort;
        this.backendBaseUrl = backendBaseUrl;
    }

    public static IndexConfiguration load() {
        AppConfig appConfig = AppConfig.load();
        Properties properties = new Properties();
        try (InputStream in = openProperties()) {
            if (in != null) {
                properties.load(in);
            }
        } catch (IOException ignored) {
            // defaults below
        }
        String indexPathProperty = System.getProperty(
                "index.path",
                properties.getProperty("index.path", "./.index")
        );
        Path indexPath = Paths.get(indexPathProperty);
        boolean useStopWords = Boolean.parseBoolean(properties.getProperty("use.stopwords", "true"));
        int backendPort = Integer.parseInt(System.getProperty(
                "backend.port",
                String.valueOf(appConfig.getBackendPort())
        ));
        int frontendPort = Integer.parseInt(System.getProperty(
                "frontend.port",
                String.valueOf(appConfig.getFrontendPort())
        ));
        String backendBaseUrl = System.getProperty("backend.base.url", appConfig.getBackendBaseUrl());
        return new IndexConfiguration(
                indexPath,
                appConfig.getTopN(),
                useStopWords,
                backendPort,
                frontendPort,
                backendBaseUrl
        );
    }

    private static InputStream openProperties() throws IOException {
        InputStream classpath = IndexConfiguration.class.getClassLoader()
                .getResourceAsStream("config/search.properties");
        if (classpath != null) {
            return classpath;
        }
        return new FileInputStream("config/search.properties");
    }

    public Path getIndexPath() {
        return indexPath;
    }

    public int getTopN() {
        return topN;
    }

    public boolean isUseStopWords() {
        return useStopWords;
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
}
