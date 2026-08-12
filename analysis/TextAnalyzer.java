package analysis;

import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.LowerCaseFilter;
import org.apache.lucene.analysis.StopFilter;
import org.apache.lucene.analysis.TokenStream;
import org.apache.lucene.analysis.en.EnglishAnalyzer;
import org.apache.lucene.analysis.standard.StandardTokenizer;
import org.apache.lucene.analysis.tokenattributes.CharTermAttribute;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

/**
 * Shared analyzer for indexing and querying.
 */
public class TextAnalyzer {
    private final Tokenizer tokenizer;
    private final Normalizer normalizer;
    private final StopWordFilter stopWordFilter;
    private final boolean useStopWords;

    public TextAnalyzer(boolean useStopWords) {
        this.useStopWords = useStopWords;
        this.tokenizer = new Tokenizer();
        this.normalizer = new Normalizer();
        this.stopWordFilter = new StopWordFilter(useStopWords);
    }

    public List<String> analyze(String text) {
        List<String> tokens = tokenizer.tokenize(text);
        tokens = normalizer.normalize(tokens);
        return stopWordFilter.filter(tokens);
    }

    public Analyzer luceneAnalyzer() {
        return new Analyzer() {
            @Override
            protected TokenStreamComponents createComponents(String fieldName) {
                StandardTokenizer source = new StandardTokenizer();
                TokenStream stream = new LowerCaseFilter(source);
                if (useStopWords) {
                    stream = new StopFilter(stream, EnglishAnalyzer.ENGLISH_STOP_WORDS_SET);
                }
                return new TokenStreamComponents(source, stream);
            }
        };
    }

    public List<String> analyzeWithLucene(String text) throws IOException {
        List<String> tokens = new ArrayList<String>();
        Analyzer analyzer = luceneAnalyzer();
        try {
            TokenStream stream = analyzer.tokenStream("content", new StringReader(text == null ? "" : text));
            CharTermAttribute attribute = stream.addAttribute(CharTermAttribute.class);
            stream.reset();
            while (stream.incrementToken()) {
                tokens.add(attribute.toString());
            }
            stream.end();
            stream.close();
        } finally {
            analyzer.close();
        }
        return tokens;
    }
}
