package indexing;

import analysis.TextAnalyzer;
import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.store.Directory;
import org.apache.lucene.store.FSDirectory;
import shared.Document;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public class IndexManager implements AutoCloseable {
    private final IndexConfiguration configuration;
    private final TextAnalyzer textAnalyzer;
    private final DocumentIndexer documentIndexer;
    private Directory directory;
    private boolean ready;

    public IndexManager(IndexConfiguration configuration, TextAnalyzer textAnalyzer) {
        this.configuration = configuration;
        this.textAnalyzer = textAnalyzer;
        this.documentIndexer = new DocumentIndexer(textAnalyzer);
        this.ready = false;
    }

    public void buildIndex(List<Document> documents) throws IOException {
        Files.createDirectories(configuration.getIndexPath());
        closeDirectoryQuietly();
        directory = FSDirectory.open(configuration.getIndexPath());
        Analyzer analyzer = textAnalyzer.luceneAnalyzer();
        IndexWriterConfig config = new IndexWriterConfig(analyzer);
        config.setOpenMode(IndexWriterConfig.OpenMode.CREATE);
        IndexWriter writer = new IndexWriter(directory, config);
        try {
            documentIndexer.indexDocuments(writer, documents);
            ready = true;
        } finally {
            writer.close();
            analyzer.close();
        }
    }

    public Directory openDirectory() throws IOException {
        if (directory == null) {
            directory = FSDirectory.open(configuration.getIndexPath());
        }
        return directory;
    }

    public boolean isReady() {
        return ready && Files.exists(configuration.getIndexPath());
    }

    public void markReadyIfIndexExists() {
        ready = Files.exists(configuration.getIndexPath()) && hasSegmentFiles();
    }

    private boolean hasSegmentFiles() {
        if (!Files.isDirectory(configuration.getIndexPath())) {
            return false;
        }
        try (java.util.stream.Stream<Path> stream = Files.list(configuration.getIndexPath())) {
            return stream.anyMatch(path -> path.getFileName().toString().startsWith("segments"));
        } catch (IOException e) {
            return false;
        }
    }

    private void closeDirectoryQuietly() {
        if (directory != null) {
            try {
                directory.close();
            } catch (IOException ignored) {
                // ignore
            }
            directory = null;
        }
    }

    @Override
    public void close() throws IOException {
        closeDirectoryQuietly();
    }
}
