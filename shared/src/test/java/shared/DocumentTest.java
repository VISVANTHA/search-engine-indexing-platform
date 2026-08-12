package shared;

import org.junit.Assert;
import org.junit.Test;

public class DocumentTest {
    @Test
    public void documentStoresFields() {
        Document document = new Document("doc-001", "Java Build Automation", "content", "engineering");
        Assert.assertEquals("doc-001", document.getId());
        Assert.assertEquals("Java Build Automation", document.getTitle());
        Assert.assertEquals("engineering", document.getCategory());
    }

    @Test
    public void buildContextParsesBranch() {
        BuildContext context = BuildContext.fromBranch("Java_FE8_BE11");
        Assert.assertEquals(8, context.getFrontendJava());
        Assert.assertEquals(11, context.getBackendJava());
        Assert.assertEquals(8, context.getSharedJava());
        Assert.assertTrue(context.toVersionInfo().isValidPair());
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsSameVersionBranch() {
        BuildContext.fromBranch("Java_FE11_BE11");
    }
}
