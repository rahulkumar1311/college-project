package com.rahul.jodaan.service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Cleans and tokenizes opportunity text for the manual Naive Bayes classifier.
 */
public class TextPreprocessor {

    private static final Set<String> STOP_WORDS = new HashSet<>(Arrays.asList(
            "a", "an", "the", "and", "or", "for", "to", "of", "in", "on", "at",
            "with", "by", "is", "are", "be", "this", "that", "from", "you", "your",
            "we", "will", "can", "as", "per", "only", "via", "into", "all", "no",
            "ke", "ka", "ki", "ko", "hai", "hain", "mein", "se", "aur", "par"
    ));

    public List<String> tokenize(String text) {
        List<String> tokens = new ArrayList<>();
        if (text == null || text.isBlank()) {
            return tokens;
        }
        String normalized = text.toLowerCase(Locale.ROOT)
                .replaceAll("https?://\\S+", " urltoken ")
                .replaceAll("[^a-z0-9\\s]", " ")
                .trim();

        for (String raw : normalized.split("\\s+")) {
            if (raw.length() < 2) continue;
            if (STOP_WORDS.contains(raw)) continue;
            tokens.add(raw);
        }
        return tokens;
    }
}
