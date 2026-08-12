package search;

import analysis.TextAnalyzer;
import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.index.Term;
import org.apache.lucene.queryparser.classic.ParseException;
import org.apache.lucene.search.BooleanClause;
import org.apache.lucene.search.BooleanQuery;
import org.apache.lucene.search.Query;
import org.apache.lucene.search.TermQuery;
import shared.SearchQuery;

public class QueryParser {
    private final TextAnalyzer textAnalyzer;

    public QueryParser(TextAnalyzer textAnalyzer) {
        this.textAnalyzer = textAnalyzer;
    }

    public Query parse(SearchQuery searchQuery) throws ParseException {
        Analyzer analyzer = textAnalyzer.luceneAnalyzer();
        try {
            org.apache.lucene.queryparser.classic.QueryParser contentParser =
                    new org.apache.lucene.queryparser.classic.QueryParser("content", analyzer);
            contentParser.setDefaultOperator(org.apache.lucene.queryparser.classic.QueryParser.Operator.AND);
            Query contentQuery = contentParser.parse(searchQuery.getText());

            org.apache.lucene.queryparser.classic.QueryParser titleParser =
                    new org.apache.lucene.queryparser.classic.QueryParser("title", analyzer);
            Query titleQuery = titleParser.parse(searchQuery.getText());

            BooleanQuery.Builder builder = new BooleanQuery.Builder();
            builder.add(contentQuery, BooleanClause.Occur.SHOULD);
            builder.add(titleQuery, BooleanClause.Occur.SHOULD);

            if (searchQuery.getCategoryFilter() != null && !searchQuery.getCategoryFilter().trim().isEmpty()) {
                Query categoryQuery = new TermQuery(
                        new Term("category", searchQuery.getCategoryFilter().trim())
                );
                builder.add(categoryQuery, BooleanClause.Occur.FILTER);
            }
            return builder.build();
        } finally {
            analyzer.close();
        }
    }
}
