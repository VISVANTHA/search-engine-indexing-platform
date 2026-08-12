package analysis;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class Normalizer {
    public List<String> normalize(List<String> tokens) {
        List<String> normalized = new ArrayList<String>();
        if (tokens == null) {
            return normalized;
        }
        for (String token : tokens) {
            if (token == null) {
                continue;
            }
            String value = token.trim().toLowerCase(Locale.ROOT);
            if (!value.isEmpty()) {
                normalized.add(value);
            }
        }
        return normalized;
    }
}
