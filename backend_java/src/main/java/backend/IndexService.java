package backend;

import analysis.TextAnalyzer;
import indexing.IndexConfiguration;
import indexing.IndexManager;
import indexing.IndexReaderService;
import shared.Document;

import java.io.IOException;
import java.util.List;

public class IndexService {
    private final IndexConfiguration configuration;
    private final TextAnalyzer textAnalyzer;
    private final IndexManager indexManager;
    private final IndexReaderService indexReaderService;
    private final DocumentService documentService;

    public IndexService(IndexConfiguration configuration, DocumentService documentService) {
        this.configuration = configuration;
        this.documentService = documentService;
        this.textAnalyzer = new TextAnalyzer(configuration.isUseStopWords());
        this.indexManager = new IndexManager(configuration, textAnalyzer);
        this.indexReaderService = new IndexReaderService(indexManager);
    }

    public int rebuildIndex() throws IOException {
        List<Document> documents = documentService.loadDocuments();
        for (Document document : documents) {
            textAnalyzer.analyze(document.getContent());
        }
        indexManager.buildIndex(documents);
        return documents.size();
    }

    public boolean isReady() {
        indexManager.markReadyIfIndexExists();
        return indexManager.isReady();
    }

    public String status() {
        return isReady() ? "ready" : "empty";
    }

    public int documentCount() throws IOException {
        if (!isReady()) {
            return 0;
        }
        return indexReaderService.documentCount();
    }

    public IndexManager getIndexManager() {
        return indexManager;
    }

    public IndexReaderService getIndexReaderService() {
        return indexReaderService;
    }

    public TextAnalyzer getTextAnalyzer() {
        return textAnalyzer;
    }

    public IndexConfiguration getConfiguration() {
        return configuration;
    }
}
