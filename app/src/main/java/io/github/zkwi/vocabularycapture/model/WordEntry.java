package io.github.zkwi.vocabularycapture.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class WordEntry {
    public final String word;
    public final List<String> categories;
    public final String phonetic;
    public final String translation;
    public final String example;

    public WordEntry(String word, List<String> categories, String phonetic, String translation, String example) {
        this.word = word;
        this.categories = categories == null ? new ArrayList<>() : categories;
        this.phonetic = phonetic;
        this.translation = translation;
        this.example = example;
    }

    public WordEntry(String word, String categories, String phonetic, String translation, String example) {
        this(word, parseCategories(categories), phonetic, translation, example);
    }

    public boolean hasCategory(String category) {
        return categories.contains(category);
    }

    public String displayLevel() {
        if (categories.isEmpty()) {
            return "词库";
        }
        if (categories.size() <= 2) {
            return String.join("/", categories);
        }
        return categories.get(0) + "等" + categories.size() + "类";
    }

    private static List<String> parseCategories(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return new ArrayList<>();
        }
        return new ArrayList<>(Arrays.asList(raw.split("\\s*,\\s*")));
    }
}
