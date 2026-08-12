package backend;

import documents.DocumentLoader;
import documents.SampleDocumentLoader;
import shared.Document;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

public class DocumentService {
    private final DocumentLoader documentLoader;
    private List<Document> cachedDocuments;

    public DocumentService() {
        this(new SampleDocumentLoader());
    }

    public DocumentService(DocumentLoader documentLoader) {
        this.documentLoader = documentLoader;
        this.cachedDocuments = Collections.emptyList();
    }

    public List<Document> loadDocuments() throws IOException {
        cachedDocuments = documentLoader.load();
        return cachedDocuments;
    }

    public List<Document> getCachedDocuments() {
        return cachedDocuments;
    }

    public int loadedCount() {
        return cachedDocuments == null ? 0 : cachedDocuments.size();
    }
}
