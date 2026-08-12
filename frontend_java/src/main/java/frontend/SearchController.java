package frontend;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import shared.SearchResult;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;

public class SearchController {
    private final SearchClient searchClient;
    private final String branch;
    private final String frontendJava;
    private final int port;
    private HttpServer server;

    public SearchController(SearchClient searchClient, String branch, String frontendJava, int port) {
        this.searchClient = searchClient;
        this.branch = branch;
        this.frontendJava = frontendJava;
        this.port = port;
    }

    public void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/", new PageHandler());
        server.createContext("/api/search", new ApiSearchHandler());
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();
    }

    public void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    public String baseUrl() {
        return "http://127.0.0.1:" + port;
    }

    private class PageHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            String query = "";
            String queryString = exchange.getRequestURI().getRawQuery();
            Map<String, String> params = parseQuery(queryString);
            if (params.containsKey("q")) {
                query = params.get("q");
            }

            String rootJson = "{}";
            String healthJson = "{}";
            SearchClient.SearchResponse response = new SearchClient.SearchResponse(0, java.util.Collections.<SearchResult>emptyList());
            String error = null;
            try {
                rootJson = searchClient.getRoot();
                healthJson = searchClient.getHealth();
                if (query != null && !query.trim().isEmpty()) {
                    response = searchClient.search(query, params.get("category"), 10);
                }
            } catch (Exception ex) {
                error = ex.getMessage();
            }

            String html = renderHtml(query, rootJson, healthJson, response, error);
            writeHtml(exchange, 200, html);
        }
    }

    private class ApiSearchHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            try {
                String body = readBody(exchange);
                String query = extract(body, "query");
                SearchClient.SearchResponse response = searchClient.search(query, extract(body, "category"), 10);
                writeJson(exchange, 200, toJson(response));
            } catch (Exception ex) {
                writeJson(exchange, 500, "{\"error\":\"" + escape(ex.getMessage()) + "\"}");
            }
        }
    }

    private String renderHtml(String query, String rootJson, String healthJson,
                              SearchClient.SearchResponse response, String error) {
        String backendJava = extract(rootJson, "backend_java");
        String indexStatus = extract(rootJson, "index_status");
        String searchStatus = extract(healthJson, "search_service");
        String branchFromBackend = extract(rootJson, "branch");
        String displayBranch = branchFromBackend.isEmpty() ? branch : branchFromBackend;

        StringBuilder resultsHtml = new StringBuilder();
        for (SearchResult result : response.getResults()) {
            resultsHtml.append("<article class=\"hit\">")
                    .append("<h3>").append(escapeHtml(result.getTitle())).append("</h3>")
                    .append("<p class=\"meta\">").append(escapeHtml(result.getDocumentId()))
                    .append(" · score ").append(result.getScore()).append("</p>")
                    .append("<p>").append(escapeHtml(result.getSnippet())).append("</p>")
                    .append("</article>");
        }
        if (response.getResults().isEmpty() && query != null && !query.trim().isEmpty() && error == null) {
            resultsHtml.append("<p>No matching documents.</p>");
        }

        return "<!DOCTYPE html><html><head><meta charset=\"utf-8\"/>"
                + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\"/>"
                + "<title>Java Search Engine</title>"
                + "<style>"
                + "body{margin:0;font-family:Georgia,'Times New Roman',serif;background:linear-gradient(160deg,#102a43,#243b53 45%,#f0f4f8);color:#102a43;min-height:100vh}"
                + "main{max-width:880px;margin:0 auto;padding:3rem 1.25rem 4rem}"
                + "h1{font-size:clamp(2.2rem,5vw,3.4rem);margin:0 0 .5rem;letter-spacing:-.02em;color:#f0f4f8}"
                + ".lead{color:#d9e2ec;max-width:36rem;margin-bottom:1.5rem}"
                + ".panel{background:rgba(255,255,255,.92);border-radius:18px;padding:1.25rem 1.4rem;box-shadow:0 18px 40px rgba(16,42,67,.18)}"
                + "form{display:flex;gap:.75rem;flex-wrap:wrap;margin-bottom:1rem}"
                + "input[type=text]{flex:1;min-width:220px;padding:.85rem 1rem;border:1px solid #829ab1;border-radius:10px;font-size:1rem}"
                + "button{background:#0b6e4f;color:#fff;border:0;border-radius:10px;padding:.85rem 1.2rem;font-size:1rem;cursor:pointer}"
                + ".status{display:grid;grid-template-columns:repeat(auto-fit,minmax(140px,1fr));gap:.75rem;margin:1rem 0 1.25rem}"
                + ".status div{background:#f0f4f8;border-radius:10px;padding:.75rem}"
                + ".status span{display:block;font-size:.75rem;text-transform:uppercase;letter-spacing:.06em;color:#627d98}"
                + ".hit{border-top:1px solid #d9e2ec;padding:1rem 0}.hit h3{margin:0 0 .35rem}.meta{color:#486581;font-size:.9rem}"
                + ".error{color:#9b2226;background:#fff1f0;padding:.75rem;border-radius:8px}"
                + "</style></head><body><main>"
                + "<h1>Java Search</h1>"
                + "<p class=\"lead\">Minimal search UI calling the backend indexing platform. No local ranking logic.</p>"
                + "<div class=\"panel\">"
                + "<div class=\"status\">"
                + "<div><span>Branch</span><strong>" + escapeHtml(displayBranch) + "</strong></div>"
                + "<div><span>Frontend</span><strong>Java " + escapeHtml(frontendJava) + "</strong></div>"
                + "<div><span>Backend</span><strong>Java " + escapeHtml(backendJava) + "</strong></div>"
                + "<div><span>Index</span><strong>" + escapeHtml(indexStatus.isEmpty() ? "unknown" : indexStatus.toUpperCase()) + "</strong></div>"
                + "<div><span>Search</span><strong>" + escapeHtml(searchStatus.isEmpty() ? "unknown" : searchStatus.toUpperCase()) + "</strong></div>"
                + "<div><span>Results</span><strong>" + response.getCount() + "</strong></div>"
                + "</div>"
                + "<form method=\"GET\" action=\"/\">"
                + "<input type=\"text\" name=\"q\" value=\"" + escapeHtml(query == null ? "" : query)
                + "\" placeholder=\"Search for java build\"/>"
                + "<button type=\"submit\">Search</button>"
                + "</form>"
                + (error != null ? "<p class=\"error\">" + escapeHtml(error) + "</p>" : "")
                + resultsHtml
                + "</div></main></body></html>";
    }

    private Map<String, String> parseQuery(String queryString) throws IOException {
        Map<String, String> map = new HashMap<String, String>();
        if (queryString == null || queryString.isEmpty()) {
            return map;
        }
        String[] parts = queryString.split("&");
        for (String part : parts) {
            String[] pair = part.split("=", 2);
            String key = URLDecoder.decode(pair[0], "UTF-8");
            String value = pair.length > 1 ? URLDecoder.decode(pair[1], "UTF-8") : "";
            map.put(key, value);
        }
        return map;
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

    private void writeJson(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", "application/json; charset=utf-8");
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

    private String toJson(SearchClient.SearchResponse response) {
        StringBuilder builder = new StringBuilder();
        builder.append("{\"count\":").append(response.getCount()).append(",\"results\":[");
        for (int i = 0; i < response.getResults().size(); i++) {
            SearchResult result = response.getResults().get(i);
            if (i > 0) {
                builder.append(',');
            }
            builder.append("{\"documentId\":\"").append(escape(result.getDocumentId())).append("\",")
                    .append("\"title\":\"").append(escape(result.getTitle())).append("\",")
                    .append("\"score\":").append(result.getScore()).append('}');
        }
        builder.append("]}");
        return builder.toString();
    }

    private String extract(String json, String field) {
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

    private String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private String escapeHtml(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
