package frontend;

import shared.SearchResult;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class SearchClient {
    private final String backendBaseUrl;

    public SearchClient(String backendBaseUrl) {
        this.backendBaseUrl = backendBaseUrl.endsWith("/")
                ? backendBaseUrl.substring(0, backendBaseUrl.length() - 1)
                : backendBaseUrl;
    }

    public String getRoot() throws Exception {
        return get(backendBaseUrl + "/");
    }

    public String getHealth() throws Exception {
        return get(backendBaseUrl + "/health");
    }

    public String getVersion() throws Exception {
        return get(backendBaseUrl + "/version");
    }

    public String indexDocuments() throws Exception {
        return post(backendBaseUrl + "/index", "{}");
    }

    public SearchResponse search(String query, String category, int topN) throws Exception {
        String payload = "{\"query\":\"" + escape(query) + "\",\"category\":\""
                + escape(category == null ? "" : category) + "\",\"topN\":" + topN + "}";
        String body = post(backendBaseUrl + "/search", payload);
        return SearchResponse.parse(body);
    }

    private String get(String urlValue) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(urlValue).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(10000);
        return readResponse(connection);
    }

    private String post(String urlValue, String payload) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(urlValue).openConnection();
        connection.setRequestMethod("POST");
        connection.setDoOutput(true);
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(20000);
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        OutputStream outputStream = connection.getOutputStream();
        try {
            outputStream.write(payload.getBytes(StandardCharsets.UTF_8));
        } finally {
            outputStream.close();
        }
        return readResponse(connection);
    }

    private String readResponse(HttpURLConnection connection) throws Exception {
        int code = connection.getResponseCode();
        InputStream stream = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
        if (stream == null) {
            throw new IllegalStateException("Empty response from backend, HTTP " + code);
        }
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] data = new byte[1024];
        int n;
        try {
            while ((n = stream.read(data)) != -1) {
                buffer.write(data, 0, n);
            }
        } finally {
            stream.close();
        }
        String body = new String(buffer.toByteArray(), StandardCharsets.UTF_8);
        if (code >= 400) {
            throw new IllegalStateException("Backend HTTP " + code + ": " + body);
        }
        return body;
    }

    private String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    public static final class SearchResponse {
        private final int count;
        private final List<SearchResult> results;

        public SearchResponse(int count, List<SearchResult> results) {
            this.count = count;
            this.results = results;
        }

        public int getCount() {
            return count;
        }

        public List<SearchResult> getResults() {
            return results;
        }

        public static SearchResponse parse(String json) {
            int count = extractInt(json, "count", 0);
            List<SearchResult> results = new ArrayList<SearchResult>();
            int resultsIdx = json.indexOf("\"results\"");
            if (resultsIdx >= 0) {
                int arrayStart = json.indexOf('[', resultsIdx);
                int arrayEnd = json.lastIndexOf(']');
                if (arrayStart >= 0 && arrayEnd > arrayStart) {
                    String array = json.substring(arrayStart + 1, arrayEnd);
                    String[] objects = array.split("\\},\\s*\\{");
                    for (String object : objects) {
                        String normalized = object.replace("{", "").replace("}", "").trim();
                        if (normalized.isEmpty()) {
                            continue;
                        }
                        String documentId = extractString(normalized, "documentId");
                        String title = extractString(normalized, "title");
                        String snippet = extractString(normalized, "snippet");
                        float score = extractFloat(normalized, "score", 0f);
                        String category = extractString(normalized, "category");
                        results.add(new SearchResult(documentId, title, snippet, score, category));
                    }
                }
            }
            return new SearchResponse(count, results);
        }

        private static String extractString(String json, String field) {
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

        private static int extractInt(String json, String field, int defaultValue) {
            String needle = "\"" + field + "\"";
            int idx = json.indexOf(needle);
            if (idx < 0) {
                return defaultValue;
            }
            int colon = json.indexOf(':', idx + needle.length());
            int end = colon + 1;
            while (end < json.length() && !Character.isDigit(json.charAt(end))) {
                end++;
            }
            int start = end;
            while (end < json.length() && Character.isDigit(json.charAt(end))) {
                end++;
            }
            if (start == end) {
                return defaultValue;
            }
            return Integer.parseInt(json.substring(start, end));
        }

        private static float extractFloat(String json, String field, float defaultValue) {
            String needle = "\"" + field + "\"";
            int idx = json.indexOf(needle);
            if (idx < 0) {
                return defaultValue;
            }
            int colon = json.indexOf(':', idx + needle.length());
            int end = colon + 1;
            while (end < json.length() && !(Character.isDigit(json.charAt(end)) || json.charAt(end) == '.')) {
                end++;
            }
            int start = end;
            while (end < json.length() && (Character.isDigit(json.charAt(end)) || json.charAt(end) == '.')) {
                end++;
            }
            if (start == end) {
                return defaultValue;
            }
            return Float.parseFloat(json.substring(start, end));
        }
    }
}
