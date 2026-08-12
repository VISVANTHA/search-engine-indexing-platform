package search;

import indexing.IndexReaderService;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.Query;
import org.apache.lucene.search.TopDocs;
import shared.SearchQuery;

import java.io.IOException;

public class SearchExecutor {
    private final IndexReaderService indexReaderService;
    private final QueryParser queryParser;
    private final RankingService rankingService;

    public SearchExecutor(IndexReaderService indexReaderService,
                          QueryParser queryParser,
                          RankingService rankingService) {
        this.indexReaderService = indexReaderService;
        this.queryParser = queryParser;
        this.rankingService = rankingService;
    }

    public TopDocs execute(SearchQuery searchQuery) throws Exception {
        Query query = queryParser.parse(searchQuery);
        IndexSearcher searcher = new IndexSearcher(indexReaderService.openReader());
        TopDocs topDocs = searcher.search(query, searchQuery.getTopN());
        rankingService.rank(topDocs);
        return topDocs;
    }

    public IndexSearcher searcher() throws IOException {
        return new IndexSearcher(indexReaderService.openReader());
    }
}
