package documents;

import shared.Document;

import java.io.IOException;
import java.util.List;

public interface DocumentLoader {
    List<Document> load() throws IOException;
}
