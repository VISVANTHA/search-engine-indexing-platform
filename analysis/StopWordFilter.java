package analysis;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class StopWordFilter {
    private final Set<String> stopWords;
    private final boolean enabled;

    public StopWordFilter(boolean enabled) {
        this.enabled = enabled;
        this.stopWords = new HashSet<String>(Arrays.asList(
                "a", "an", "and", "are", "as", "at", "be", "by", "for",
                "from", "has", "he", "in", "is", "it", "its", "of", "on",
                "that", "the", "to", "was", "were", "will", "with"
        ));
    }

    public List<String> filter(List<String> tokens) {
        List<String> filtered = new ArrayList<String>();
        if (tokens == null) {
            return filtered;
        }
        for (String token : tokens) {
            if (!enabled || !stopWords.contains(token)) {
                filtered.add(token);
            }
        }
        return filtered;
    }
}
