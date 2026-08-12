package backend;

import indexing.IndexConfiguration;
import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import shared.SearchQuery;
import shared.SearchResult;

import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SearchServiceTest {
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void searchJavaBuildReturnsExpectedDocuments() throws Exception {
        Path indexPath = temporaryFolder.newFolder("index").toPath();
        IndexConfiguration configuration = new IndexConfiguration(
                indexPath, 10, true, 8080, 8081, "http://127.0.0.1:8080"
        );
        IndexService indexService = new IndexService(configuration, new DocumentService());
        indexService.rebuildIndex();
        SearchService searchService = new SearchService(indexService);

        List<SearchResult> results = searchService.search(new SearchQuery("java build", null, 10));
        Assert.assertFalse(results.isEmpty());

        Set<String> ids = new HashSet<String>();
        for (SearchResult result : results) {
            ids.add(result.getDocumentId());
            Assert.assertTrue(result.getScore() > 0f);
            Assert.assertNotNull(result.getTitle());
        }
        Assert.assertTrue(ids.contains("doc-001"));
    }

    @Test
    public void categoryFilterRestrictsResults() throws Exception {
        Path indexPath = temporaryFolder.newFolder("index-filter").toPath();
        IndexConfiguration configuration = new IndexConfiguration(
                indexPath, 10, true, 8080, 8081, "http://127.0.0.1:8080"
        );
        IndexService indexService = new IndexService(configuration, new DocumentService());
        indexService.rebuildIndex();
        SearchService searchService = new SearchService(indexService);

        List<SearchResult> results = searchService.search(new SearchQuery("java", "engineering", 10));
        Assert.assertFalse(results.isEmpty());
        for (SearchResult result : results) {
            Assert.assertEquals("engineering", result.getCategory());
        }
    }
}
