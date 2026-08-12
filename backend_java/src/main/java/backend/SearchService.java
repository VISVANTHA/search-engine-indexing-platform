package backend;

import search.QueryParser;
import search.RankingService;
import search.SearchExecutor;
import search.SearchResultMapper;
import shared.SearchQuery;
import shared.SearchResult;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.TopDocs;

import java.util.Collections;
import java.util.List;

public class SearchService {
    private final IndexService indexService;
    private final QueryParser queryParser;
    private final RankingService rankingService;
    private final SearchExecutor searchExecutor;
    private final SearchResultMapper searchResultMapper;

    public SearchService(IndexService indexService) {
        this.indexService = indexService;
        this.queryParser = new QueryParser(indexService.getTextAnalyzer());
        this.rankingService = new RankingService();
        this.searchExecutor = new SearchExecutor(
                indexService.getIndexReaderService(),
                queryParser,
                rankingService
        );
        this.searchResultMapper = new SearchResultMapper(rankingService);
    }

    public List<SearchResult> search(SearchQuery searchQuery) throws Exception {
        if (searchQuery == null || searchQuery.isBlank()) {
            throw new IllegalArgumentException("Query text is required");
        }
        if (!indexService.isReady()) {
            throw new IllegalStateException("Index is not ready");
        }
        TopDocs topDocs = searchExecutor.execute(searchQuery);
        IndexSearcher searcher = searchExecutor.searcher();
        return searchResultMapper.map(searcher, topDocs);
    }

    public boolean isAvailable() {
        return indexService != null;
    }

    public List<SearchResult> emptyResults() {
        return Collections.emptyList();
    }
}
