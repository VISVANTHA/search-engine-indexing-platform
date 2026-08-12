package backend;

import indexing.IndexConfiguration;
import org.junit.Assert;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.nio.file.Path;

public class IndexServiceTest {
    @Rule
    public TemporaryFolder temporaryFolder = new TemporaryFolder();

    @Test
    public void rebuildIndexPersistsDocuments() throws Exception {
        Path indexPath = temporaryFolder.newFolder("index").toPath();
        IndexConfiguration configuration = new IndexConfiguration(
                indexPath, 10, true, 8080, 8081, "http://127.0.0.1:8080"
        );
        IndexService indexService = new IndexService(configuration, new DocumentService());
        int count = indexService.rebuildIndex();
        Assert.assertTrue(count >= 1);
        Assert.assertEquals("ready", indexService.status());
        Assert.assertEquals(count, indexService.documentCount());
    }
}
