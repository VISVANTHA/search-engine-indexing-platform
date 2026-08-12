package shared;

public class SearchResult {
    private final String documentId;
    private final String title;
    private final String snippet;
    private final float score;
    private final String category;

    public SearchResult(String documentId, String title, String snippet, float score, String category) {
        this.documentId = documentId;
        this.title = title;
        this.snippet = snippet;
        this.score = score;
        this.category = category;
    }

    public String getDocumentId() {
        return documentId;
    }

    public String getTitle() {
        return title;
    }

    public String getSnippet() {
        return snippet;
    }

    public float getScore() {
        return score;
    }

    public String getCategory() {
        return category;
    }
}
