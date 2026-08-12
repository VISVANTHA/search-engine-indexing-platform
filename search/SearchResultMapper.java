package search;

import org.apache.lucene.document.Document;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.ScoreDoc;
import org.apache.lucene.search.TopDocs;
import shared.SearchResult;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class SearchResultMapper {
    private final RankingService rankingService;

    public SearchResultMapper(RankingService rankingService) {
        this.rankingService = rankingService;
    }

    public List<SearchResult> map(IndexSearcher searcher, TopDocs topDocs) throws IOException {
        List<SearchResult> results = new ArrayList<SearchResult>();
        ScoreDoc[] ranked = rankingService.rank(topDocs);
        for (ScoreDoc scoreDoc : ranked) {
            Document document = searcher.doc(scoreDoc.doc);
            String content = document.get("content");
            String snippet = content;
            if (snippet != null && snippet.length() > 140) {
                snippet = snippet.substring(0, 140) + "...";
            }
            results.add(new SearchResult(
                    document.get("id"),
                    document.get("title"),
                    snippet,
                    scoreDoc.score,
                    document.get("category")
            ));
        }
        return results;
    }
}
