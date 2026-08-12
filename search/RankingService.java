package search;

import org.apache.lucene.search.ScoreDoc;
import org.apache.lucene.search.TopDocs;

import java.util.Arrays;
import java.util.Comparator;

/**
 * Uses Lucene scores; exposes deterministic top-N ordering helpers.
 */
public class RankingService {
    public ScoreDoc[] rank(TopDocs topDocs) {
        if (topDocs == null || topDocs.scoreDocs == null) {
            return new ScoreDoc[0];
        }
        ScoreDoc[] ranked = Arrays.copyOf(topDocs.scoreDocs, topDocs.scoreDocs.length);
        Arrays.sort(ranked, new Comparator<ScoreDoc>() {
            @Override
            public int compare(ScoreDoc left, ScoreDoc right) {
                return Float.compare(right.score, left.score);
            }
        });
        return ranked;
    }
}
