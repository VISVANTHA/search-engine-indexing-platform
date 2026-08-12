package documents;

import shared.Document;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Minimal JSON array loader (id/title/content/category) without external JSON libs.
 */
public class JsonDocumentLoader implements DocumentLoader {
    private static final Pattern OBJECT_PATTERN = Pattern.compile(
            "\\{\\s*\"id\"\\s*:\\s*\"([^\"]+)\"\\s*,\\s*\"title\"\\s*:\\s*\"([^\"]+)\"\\s*,\\s*"
                    + "\"content\"\\s*:\\s*\"([^\"]+)\"\\s*,\\s*\"category\"\\s*:\\s*\"([^\"]+)\"\\s*\\}"
    );

    private final Path jsonPath;

    public JsonDocumentLoader(Path jsonPath) {
        this.jsonPath = jsonPath;
    }

    @Override
    public List<Document> load() throws IOException {
        String json = readJson();
        List<Document> documents = new ArrayList<Document>();
        Matcher matcher = OBJECT_PATTERN.matcher(json);
        while (matcher.find()) {
            documents.add(new Document(
                    matcher.group(1),
                    matcher.group(2),
                    matcher.group(3),
                    matcher.group(4)
            ));
        }
        if (documents.isEmpty()) {
            throw new IOException("No documents parsed from " + jsonPath);
        }
        return documents;
    }

    private String readJson() throws IOException {
        InputStream classpath = JsonDocumentLoader.class.getClassLoader()
                .getResourceAsStream("data/sample-documents.json");
        if (classpath != null) {
            return readStream(classpath);
        }
        Path path = jsonPath != null ? jsonPath : Paths.get("data/sample-documents.json");
        return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
    }

    private String readStream(InputStream inputStream) throws IOException {
        StringBuilder builder = new StringBuilder();
        BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
        try {
            String line;
            while ((line = reader.readLine()) != null) {
                builder.append(line).append('\n');
            }
        } finally {
            reader.close();
        }
        return builder.toString();
    }
}
