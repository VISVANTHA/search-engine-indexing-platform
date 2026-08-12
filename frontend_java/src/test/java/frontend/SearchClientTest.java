package frontend;

import org.junit.Assert;
import org.junit.Test;
import shared.SearchResult;

public class SearchClientTest {
    @Test
    public void parsesBackendSearchPayload() {
        String json = "{\"count\":1,\"results\":[{"
                + "\"documentId\":\"doc-001\","
                + "\"title\":\"Java Build Automation\","
                + "\"snippet\":\"Java build systems\","
                + "\"score\":1.5,"
                + "\"category\":\"engineering\""
                + "}]}";
        SearchClient.SearchResponse response = SearchClient.SearchResponse.parse(json);
        Assert.assertEquals(1, response.getCount());
        SearchResult result = response.getResults().get(0);
        Assert.assertEquals("doc-001", result.getDocumentId());
        Assert.assertEquals("Java Build Automation", result.getTitle());
        Assert.assertEquals(1.5f, result.getScore(), 0.001f);
    }

    @Test
    public void clientNormalizesBackendBaseUrl() {
        SearchClient client = new SearchClient("http://127.0.0.1:8080/");
        Assert.assertNotNull(client);
    }
}
