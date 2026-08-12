package indexing;

import analysis.TextAnalyzer;
import org.apache.lucene.document.Field;
import org.apache.lucene.document.StringField;
import org.apache.lucene.document.TextField;
import org.apache.lucene.index.IndexWriter;
import shared.Document;

import java.io.IOException;
import java.util.List;

public class DocumentIndexer {
    private final TextAnalyzer textAnalyzer;

    public DocumentIndexer(TextAnalyzer textAnalyzer) {
        this.textAnalyzer = textAnalyzer;
    }

    public void indexDocuments(IndexWriter writer, List<Document> documents) throws IOException {
        if (documents == null) {
            return;
        }
        for (Document document : documents) {
            indexDocument(writer, document);
        }
        writer.commit();
    }

    public void indexDocument(IndexWriter writer, Document document) throws IOException {
        org.apache.lucene.document.Document luceneDocument = new org.apache.lucene.document.Document();
        luceneDocument.add(new StringField("id", document.getId(), Field.Store.YES));
        luceneDocument.add(new TextField("title", document.getTitle(), Field.Store.YES));
        luceneDocument.add(new TextField("content", document.getContent(), Field.Store.YES));
        luceneDocument.add(new StringField("category", document.getCategory(), Field.Store.YES));
        // Ensure analysis path is exercised for indexing validation.
        textAnalyzer.analyze(document.getTitle() + " " + document.getContent());
        writer.addDocument(luceneDocument);
    }
}
