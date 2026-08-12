package backend;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import shared.BuildContext;
import shared.SearchQuery;
import shared.SearchResult;
import shared.VersionInfo;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.Executors;

public class SearchApi {
    private final IndexService indexService;
    private final SearchService searchService;
    private final VersionInfo versionInfo;
    private final int port;
    private HttpServer server;

    public SearchApi(IndexService indexService, SearchService searchService, VersionInfo versionInfo, int port) {
        this.indexService = indexService;
        this.searchService = searchService;
        this.versionInfo = versionInfo;
        this.port = port;
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/", new RootHandler());
        server.createContext("/health", new HealthHandler());
        server.createContext("/version", new VersionHandler());
        server.createContext("/index", new IndexHandler());
        server.createContext("/search", new SearchHandler());
        server.createContext("/documents/count", new CountHandler());
        server.createContext("/ui", new UiHandler());
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    public int getPort() {
        return port;
    }

    public String baseUrl() {
        return "http://127.0.0.1:" + port;
    }

    private void writeJson(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", "application/json; charset=utf-8");
        headers.set("Access-Control-Allow-Origin", "*");
        exchange.sendResponseHeaders(status, bytes.length);
        OutputStream outputStream = exchange.getResponseBody();
        outputStream.write(bytes);
        outputStream.close();
    }

    private void writeHtml(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", "text/html; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        OutputStream outputStream = exchange.getResponseBody();
        outputStream.write(bytes);
        outputStream.close();
    }

    private String readBody(HttpExchange exchange) throws IOException {
        InputStream inputStream = exchange.getRequestBody();
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] data = new byte[1024];
        int n;
        while ((n = inputStream.read(data)) != -1) {
            buffer.write(data, 0, n);
        }
        return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
    }

    private String jsonEscape(String value) {
        if (value == null) {
            return "";
        }
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }

    private class RootHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeJson(exchange, 405, "{\"error\":\"method_not_allowed\"}");
                return;
            }
            String body = "{"
                    + "\"application\":\"Java Search Engine / Indexing Platform\","
                    + "\"status\":\"running\","
                    + "\"frontend_java\":\"" + jsonEscape(versionInfo.getFrontendJava()) + "\","
                    + "\"backend_java\":\"" + jsonEscape(versionInfo.getBackendJava()) + "\","
                    + "\"branch\":\"" + jsonEscape(versionInfo.getBranch()) + "\","
                    + "\"index_status\":\"" + jsonEscape(indexService.status()) + "\""
                    + "}";
            writeJson(exchange, 200, body);
        }
    }

    private class HealthHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            boolean versionOk = versionInfo.isValidPair();
            try {
                BuildContext.fromBranch(versionInfo.getBranch());
            } catch (RuntimeException ex) {
                versionOk = false;
            }
            String status = versionOk && searchService.isAvailable() ? "healthy" : "unhealthy";
            String body = "{"
                    + "\"status\":\"" + status + "\","
                    + "\"search_service\":\"" + (searchService.isAvailable() ? "available" : "unavailable") + "\","
                    + "\"index\":\"" + jsonEscape(indexService.status()) + "\","
                    + "\"version_validation\":\"" + (versionOk ? "passed" : "failed") + "\""
                    + "}";
            writeJson(exchange, versionOk ? 200 : 503, body);
        }
    }

    private class VersionHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String body = "{"
                    + "\"branch\":\"" + jsonEscape(versionInfo.getBranch()) + "\","
                    + "\"frontend_java\":\"" + jsonEscape(versionInfo.getFrontendJava()) + "\","
                    + "\"backend_java\":\"" + jsonEscape(versionInfo.getBackendJava()) + "\""
                    + "}";
            writeJson(exchange, 200, body);
        }
    }

    private class IndexHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeJson(exchange, 405, "{\"error\":\"method_not_allowed\"}");
                return;
            }
            try {
                int count = indexService.rebuildIndex();
                writeJson(exchange, 200, "{\"status\":\"indexed\",\"documents\":" + count
                        + ",\"index_status\":\"" + jsonEscape(indexService.status()) + "\"}");
            } catch (Exception ex) {
                writeJson(exchange, 500, "{\"error\":\"" + jsonEscape(ex.getMessage()) + "\"}");
            }
        }
    }

    private class SearchHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                writeJson(exchange, 405, "{\"error\":\"method_not_allowed\"}");
                return;
            }
            try {
                String body = readBody(exchange);
                String query = extractJsonString(body, "query");
                String category = extractJsonString(body, "category");
                int topN = extractJsonInt(body, "topN", indexService.getConfiguration().getTopN());
                List<SearchResult> results = searchService.search(new SearchQuery(query, category, topN));
                writeJson(exchange, 200, toResultsJson(results));
            } catch (IllegalArgumentException ex) {
                writeJson(exchange, 400, "{\"error\":\"" + jsonEscape(ex.getMessage()) + "\"}");
            } catch (IllegalStateException ex) {
                writeJson(exchange, 503, "{\"error\":\"" + jsonEscape(ex.getMessage()) + "\"}");
            } catch (Exception ex) {
                writeJson(exchange, 500, "{\"error\":\"" + jsonEscape(ex.getMessage()) + "\"}");
            }
        }
    }

    private class CountHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            try {
                writeJson(exchange, 200, "{\"count\":" + indexService.documentCount() + "}");
            } catch (Exception ex) {
                writeJson(exchange, 500, "{\"error\":\"" + jsonEscape(ex.getMessage()) + "\"}");
            }
        }
    }

    private class UiHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            writeHtml(exchange, 200, backendDashboardHtml());
        }
    }

    private String toResultsJson(List<SearchResult> results) {
        StringBuilder builder = new StringBuilder();
        builder.append("{\"count\":").append(results.size()).append(",\"results\":[");
        for (int i = 0; i < results.size(); i++) {
            SearchResult result = results.get(i);
            if (i > 0) {
                builder.append(',');
            }
            builder.append('{')
                    .append("\"documentId\":\"").append(jsonEscape(result.getDocumentId())).append("\",")
                    .append("\"title\":\"").append(jsonEscape(result.getTitle())).append("\",")
                    .append("\"snippet\":\"").append(jsonEscape(result.getSnippet())).append("\",")
                    .append("\"score\":").append(result.getScore()).append(',')
                    .append("\"category\":\"").append(jsonEscape(result.getCategory())).append("\"")
                    .append('}');
        }
        builder.append("]}");
        return builder.toString();
    }

    private String extractJsonString(String json, String field) {
        if (json == null) {
            return "";
        }
        String needle = "\"" + field + "\"";
        int idx = json.indexOf(needle);
        if (idx < 0) {
            return "";
        }
        int colon = json.indexOf(':', idx + needle.length());
        int firstQuote = json.indexOf('"', colon + 1);
        int secondQuote = json.indexOf('"', firstQuote + 1);
        if (firstQuote < 0 || secondQuote < 0) {
            return "";
        }
        return json.substring(firstQuote + 1, secondQuote);
    }

    private int extractJsonInt(String json, String field, int defaultValue) {
        if (json == null) {
            return defaultValue;
        }
        String needle = "\"" + field + "\"";
        int idx = json.indexOf(needle);
        if (idx < 0) {
            return defaultValue;
        }
        int colon = json.indexOf(':', idx + needle.length());
        if (colon < 0) {
            return defaultValue;
        }
        int end = colon + 1;
        while (end < json.length() && Character.isWhitespace(json.charAt(end))) {
            end++;
        }
        int start = end;
        while (end < json.length() && (Character.isDigit(json.charAt(end)))) {
            end++;
        }
        if (start == end) {
            return defaultValue;
        }
        return Integer.parseInt(json.substring(start, end));
    }

    private String backendDashboardHtml() {
        return "<!DOCTYPE html><html><head><meta charset=\"utf-8\"/>"
                + "<title>Search Backend</title>"
                + "<style>body{font-family:Segoe UI,sans-serif;margin:2rem;background:#0f172a;color:#e2e8f0}"
                + ".card{background:#1e293b;padding:1.25rem;border-radius:12px;max-width:720px}"
                + "a{color:#38bdf8}</style></head><body><div class=\"card\">"
                + "<h1>Backend API / Health</h1>"
                + "<p>Branch: <strong>" + jsonEscape(versionInfo.getBranch()) + "</strong></p>"
                + "<p>Frontend Java: " + jsonEscape(versionInfo.getFrontendJava()) + "</p>"
                + "<p>Backend Java: " + jsonEscape(versionInfo.getBackendJava()) + "</p>"
                + "<p>Index: " + jsonEscape(indexService.status()) + "</p>"
                + "<ul>"
                + "<li><a href=\"/\">GET /</a></li>"
                + "<li><a href=\"/health\">GET /health</a></li>"
                + "<li><a href=\"/version\">GET /version</a></li>"
                + "<li><a href=\"/documents/count\">GET /documents/count</a></li>"
                + "</ul></div></body></html>";
    }
}
