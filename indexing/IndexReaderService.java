package indexing;

import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.IndexReader;
import org.apache.lucene.store.Directory;

import java.io.IOException;

public class IndexReaderService implements AutoCloseable {
    private final IndexManager indexManager;
    private IndexReader reader;

    public IndexReaderService(IndexManager indexManager) {
        this.indexManager = indexManager;
    }

    public IndexReader openReader() throws IOException {
        closeReaderQuietly();
        Directory directory = indexManager.openDirectory();
        reader = DirectoryReader.open(directory);
        return reader;
    }

    public int documentCount() throws IOException {
        IndexReader current = openReader();
        return current.numDocs();
    }

    private void closeReaderQuietly() {
        if (reader != null) {
            try {
                reader.close();
            } catch (IOException ignored) {
                // ignore
            }
            reader = null;
        }
    }

    @Override
    public void close() {
        closeReaderQuietly();
    }
}
