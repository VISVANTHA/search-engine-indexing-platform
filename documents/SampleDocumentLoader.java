package documents;

import shared.Document;

import java.io.IOException;
import java.nio.file.Paths;
import java.util.List;

public class SampleDocumentLoader implements DocumentLoader {
    private final JsonDocumentLoader jsonDocumentLoader;

    public SampleDocumentLoader() {
        this.jsonDocumentLoader = new JsonDocumentLoader(Paths.get("data/sample-documents.json"));
    }

    @Override
    public List<Document> load() throws IOException {
        return jsonDocumentLoader.load();
    }
}
