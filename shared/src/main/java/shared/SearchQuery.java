package shared;

public class SearchQuery {
    private final String text;
    private final String categoryFilter;
    private final int topN;

    public SearchQuery(String text, String categoryFilter, int topN) {
        this.text = text == null ? "" : text.trim();
        this.categoryFilter = categoryFilter;
        this.topN = topN <= 0 ? 10 : topN;
    }

    public String getText() {
        return text;
    }

    public String getCategoryFilter() {
        return categoryFilter;
    }

    public int getTopN() {
        return topN;
    }

    public boolean isBlank() {
        return text.isEmpty();
    }
}
