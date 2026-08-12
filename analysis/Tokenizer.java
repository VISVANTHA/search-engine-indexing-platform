package analysis;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class Tokenizer {
    public List<String> tokenize(String text) {
        List<String> tokens = new ArrayList<String>();
        if (text == null || text.trim().isEmpty()) {
            return tokens;
        }
        String[] parts = text.toLowerCase(Locale.ROOT).split("[^a-z0-9]+");
        for (String part : parts) {
            if (!part.isEmpty()) {
                tokens.add(part);
            }
        }
        return tokens;
    }
}
