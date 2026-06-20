package io.github.zkwi.vocabularycapture.data;

import android.content.Context;

import io.github.zkwi.vocabularycapture.model.WordEntry;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.nio.charset.StandardCharsets;

public class LocalVocabulary {
    private static final String ASSET_VOCABULARY = "built_in_vocabulary.tsv";
    private static final Map<String, WordEntry> WORDS = new LinkedHashMap<>();
    private static final Map<String, String> IRREGULAR = new LinkedHashMap<>();
    private static final List<String> BUILT_IN_CATEGORIES = Arrays.asList(
            "CET4", "CET6", "IELTS", "TOEFL"
    );
    private static final String REVIEW_CATEGORY = "待确认";
    private static final int MIN_SEGMENTED_WORD_LENGTH = 5;
    private static final int MAX_SEGMENTED_WORD_LENGTH = 18;
    private static final int MIN_PENDING_WORD_LENGTH = 5;
    private static final int MAX_PENDING_WORD_LENGTH = 18;
    private static final int MAX_PENDING_WORDS = 8;
    private static final int MIN_CONFIDENT_WORDS_FOR_PENDING = 4;
    private static final Set<String> PENDING_STOP_WORDS = new HashSet<>(Arrays.asList(
            "about", "after", "again", "also", "apps", "before", "being", "between", "bluetooth",
            "bookshelf", "cable", "claim", "cloud", "could", "each", "evernote", "export",
            "gallery", "huawei", "http", "https", "information", "ireader", "market", "model", "music",
            "number", "ocean", "only", "pressing", "privacy", "serial", "service", "settings",
            "shall", "should", "smartos", "space", "store", "their", "there", "these", "those",
            "through", "transfer", "under", "version", "very", "wechat", "where", "which",
            "while", "without", "would"
    ));
    private static boolean assetLoaded = false;

    static {
        add("capture", "CET4,IELTS", "/ˈkæptʃər/", "捕捉；拍摄", "Capture unfamiliar words from real materials.");
        add("material", "CET4,IELTS", "/məˈtɪriəl/", "材料；素材", "Real reading material helps vocabulary stick.");
        add("recognition", "CET6,IELTS", "/ˌrekəɡˈnɪʃn/", "识别；认可", "Text recognition turns an image into words.");
        add("translate", "CET4,IELTS", "/trænzˈleɪt/", "翻译", "Translate key words before reading the sentence again.");
        add("translation", "CET4,IELTS", "/trænzˈleɪʃn/", "翻译；译文", "A short translation is enough for review.");
        add("vocabulary", "CET4,IELTS", "/vəˈkæbjəleri/", "词汇", "Vocabulary grows faster in context.");
        add("context", "CET4,IELTS", "/ˈkɑːntekst/", "语境；上下文", "Context explains how a word is used.");
        add("confidence", "CET6,IELTS", "/ˈkɑːnfɪdəns/", "信心；置信度", "Low confidence text should be checked.");
        add("feature", "CET4", "/ˈfiːtʃər/", "功能；特征", "Favorites are a core feature.");
        add("source", "CET4", "/sɔːrs/", "来源", "Keep the source image with every word.");
        add("stable", "CET4", "/ˈsteɪbl/", "稳定的", "A stable flow matters more than extra features.");
        add("offline", "CET6", "/ˌɔːfˈlaɪn/", "离线的", "Offline lookup keeps the app fast.");
        add("dictionary", "CET4,IELTS", "/ˈdɪkʃəneri/", "词典", "The dictionary runs locally.");
        add("frequency", "CET6,IELTS", "/ˈfriːkwənsi/", "频率", "Frequency can help sort review words.");
        add("analyze", "CET4,IELTS", "/ˈænəlaɪz/", "分析", "Analyze the passage and mark useful words.");
        add("analysis", "CET4,IELTS", "/əˈnæləsɪs/", "分析", "The analysis helps you choose review words.");
        add("practical", "CET4,IELTS", "/ˈpræktɪkl/", "实用的", "A practical app should be easy to use.");
        add("import", "CET4", "/ˈɪmpɔːrt/", "导入；进口", "Import an image from the gallery.");
        add("camera", "CET4", "/ˈkæmərə/", "相机", "Use the camera to collect reading scenes.");
        add("favorite", "CET4", "/ˈfeɪvərɪt/", "收藏；最喜欢的", "Favorite important words for review.");
        add("review", "CET4,IELTS", "/rɪˈvjuː/", "复习；回顾", "Review words from recent images.");
        add("project", "CET4", "/ˈprɑːdʒekt/", "项目", "The project starts with a simple MVP.");
        add("evaluate", "CET6,IELTS", "/ɪˈvæljueɪt/", "评估", "Evaluate the result before you start review.");
        add("improve", "CET4", "/ɪmˈpruːv/", "改进", "Improve the review flow over time.");
        add("extract", "CET6,IELTS", "/ɪkˈstrækt/", "提取", "Extract words from recognized text.");
        add("interface", "CET4,IELTS", "/ˈɪntərfeɪs/", "界面；接口", "A clear interface reduces learning cost.");
        add("resource", "CET4,IELTS", "/ˈriːsɔːrs/", "资源", "Offline resources increase app size.");
        add("sentence", "CET4", "/ˈsentəns/", "句子", "Keep the original sentence as context.");
        add("learning", "CET4,IELTS", "/ˈlɜːrnɪŋ/", "学习", "Learning from real text is more natural.");
        add("realistic", "CET6,IELTS", "/ˌriːəˈlɪstɪk/", "现实的；实际的", "A realistic MVP avoids unnecessary scope.");
        add("optional", "CET4", "/ˈɑːpʃənl/", "可选的", "Cloud translation can stay optional.");
        add("complexity", "CET6,IELTS", "/kəmˈpleksəti/", "复杂性", "Reduce complexity in a personal project.");
        add("academic", "IELTS", "/ˌækəˈdemɪk/", "学术的", "Academic reading often uses precise vocabulary.");
        add("environment", "IELTS,CET4", "/ɪnˈvaɪrənmənt/", "环境", "The environment affects public health.");
        add("significant", "IELTS,CET6", "/sɪɡˈnɪfɪkənt/", "显著的；重要的", "The results show a significant change.");
        add("policy", "IELTS,CET6", "/ˈpɑːləsi/", "政策", "Public policy can influence education.");
        add("culture", "IELTS,CET4", "/ˈkʌltʃər/", "文化", "Culture shapes how people communicate.");
        add("evidence", "IELTS,CET6", "/ˈevɪdəns/", "证据", "The argument needs stronger evidence.");

        IRREGULAR.put("children", "child");
        IRREGULAR.put("went", "go");
        IRREGULAR.put("gone", "go");
        IRREGULAR.put("better", "good");
        IRREGULAR.put("recognized", "recognition");
        IRREGULAR.put("recognizing", "recognition");
        IRREGULAR.put("recognised", "recognition");
        IRREGULAR.put("recognising", "recognition");
        IRREGULAR.put("translated", "translate");
        IRREGULAR.put("translating", "translate");
        IRREGULAR.put("analyzed", "analyze");
        IRREGULAR.put("analyzing", "analyze");
        IRREGULAR.put("analysed", "analyze");
        IRREGULAR.put("analysing", "analyze");
        IRREGULAR.put("studies", "study");
        IRREGULAR.put("captured", "capture");
        IRREGULAR.put("capturing", "capture");
        IRREGULAR.put("favorites", "favorite");
        IRREGULAR.put("resources", "resource");
        IRREGULAR.put("sentences", "sentence");
        IRREGULAR.put("materials", "material");
        IRREGULAR.put("features", "feature");
        IRREGULAR.put("improved", "improve");
        IRREGULAR.put("improving", "improve");
        IRREGULAR.put("extracted", "extract");
        IRREGULAR.put("extracting", "extract");
    }

    public static synchronized void loadBuiltInVocabulary(Context context) {
        if (assetLoaded || context == null) {
            return;
        }
        try (InputStream input = context.getAssets().open(ASSET_VOCABULARY);
             BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String line = reader.readLine();
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split("\\t", -1);
                if (parts.length < 5) {
                    continue;
                }
                String word = parts[0].trim().toLowerCase(Locale.US);
                if (word.length() < 2) {
                    continue;
                }
                addOrMerge(word, parts[1].trim(), parts[2].trim(), parts[3].trim(), parts[4].trim());
            }
        } catch (Exception ignored) {
            // 资产词库加载失败时保留基础词库，保证主流程仍可用。
        }
        assetLoaded = true;
    }

    private static void add(String word, String categories, String phonetic, String translation, String example) {
        WORDS.put(word, new WordEntry(word, categories, phonetic, translation, example));
    }

    private static void addOrMerge(String word, String categories, String phonetic, String translation, String example) {
        WordEntry existing = WORDS.get(word);
        if (existing == null) {
            add(word, categories, phonetic, translation, example);
            return;
        }

        ArrayList<String> merged = new ArrayList<>(existing.categories);
        for (String category : categories.split("\\s*,\\s*")) {
            if (!category.isEmpty() && !merged.contains(category)) {
                merged.add(category);
            }
        }
        String finalPhonetic = phonetic.isEmpty() ? existing.phonetic : phonetic;
        String finalTranslation = translation.isEmpty() ? existing.translation : translation;
        String finalExample = existing.example == null || existing.example.isEmpty() ? example : existing.example;
        WORDS.put(word, new WordEntry(word, merged, finalPhonetic, finalTranslation, finalExample));
    }

    public static WordEntry get(String lemma) {
        return WORDS.get(lemma);
    }

    public static WordEntry get(String lemma, RecordStore store) {
        WordEntry entry = WORDS.get(lemma);
        if (entry != null) {
            return entry;
        }

        List<String> categories = customCategoriesFor(lemma, store);
        if (!categories.isEmpty()) {
            return new WordEntry(lemma, categories, "", "自定义词表", "来自你的自定义分类。");
        }
        if (isPendingCandidate(lemma)) {
            return new WordEntry(lemma, Collections.singletonList(REVIEW_CATEGORY), "", "待确认词；建议核对原图", "如果确认有价值，可在设置中加入自定义词表。");
        }
        return null;
    }

    public static List<String> extractLemmas(String text, RecordStore store) {
        if (text == null || text.trim().isEmpty()) {
            return Collections.emptyList();
        }

        LinkedHashMap<String, Boolean> result = new LinkedHashMap<>();
        ArrayList<String> pending = new ArrayList<>();
        String[] rawTokens = text.toLowerCase(Locale.US).split("[^a-z0-9|!]+");
        for (String rawToken : rawTokens) {
            String token = normalizeOcrText(rawToken).replaceAll("[^a-z]", "");
            if (token.length() < 3) {
                continue;
            }
            List<String> lemmas = extractFromToken(token, store);
            if (lemmas.isEmpty() && !containsDigit(rawToken) && isPendingCandidate(token) && !pending.contains(token)) {
                pending.add(token);
                continue;
            }
            for (String lemma : lemmas) {
                result.put(lemma, true);
            }
        }

        if (result.size() >= MIN_CONFIDENT_WORDS_FOR_PENDING) {
            int pendingCount = 0;
            for (String lemma : pending) {
                if (!result.containsKey(lemma)) {
                    result.put(lemma, true);
                    pendingCount++;
                }
                if (pendingCount >= MAX_PENDING_WORDS) {
                    break;
                }
            }
        }
        return new ArrayList<>(result.keySet());
    }

    public static int countRecognizedWords(String text) {
        if (text == null || text.trim().isEmpty()) {
            return 0;
        }

        LinkedHashMap<String, Boolean> result = new LinkedHashMap<>();
        String[] tokens = normalizeOcrText(text).split("[^a-z]+");
        for (String token : tokens) {
            if (token.length() >= 3) {
                result.put(token, true);
            }
        }
        return result.size();
    }

    private static String normalizeOcrText(String text) {
        StringBuilder builder = new StringBuilder();
        String lower = text.toLowerCase(Locale.US);
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if (c == '0') {
                builder.append('o');
            } else if (c == '1' || c == '|' || c == '!') {
                builder.append('l');
            } else if (c == '3') {
                builder.append('e');
            } else if (c == '5') {
                builder.append('s');
            } else if (c == '8') {
                builder.append('b');
            } else {
                builder.append(c);
            }
        }
        return builder.toString();
    }

    private static boolean containsDigit(String text) {
        if (text == null) {
            return false;
        }
        for (int i = 0; i < text.length(); i++) {
            if (Character.isDigit(text.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    private static List<String> extractFromToken(String token, RecordStore store) {
        String lemma = findLemma(token, store);
        if (lemma != null) {
            return Collections.singletonList(lemma);
        }
        return segmentToken(token, store);
    }

    private static List<String> segmentToken(String token, RecordStore store) {
        if (token.length() < MIN_SEGMENTED_WORD_LENGTH + 2) {
            return Collections.emptyList();
        }

        ArrayList<TokenMatch> matches = new ArrayList<>();
        int index = 0;
        while (index < token.length()) {
            TokenMatch match = longestMatchAt(token, index, store);
            if (match == null) {
                index++;
                continue;
            }
            matches.add(match);
            index = match.end;
        }

        if (matches.isEmpty()) {
            return Collections.emptyList();
        }

        if (matches.size() == 1) {
            TokenMatch only = matches.get(0);
            int trailing = token.length() - only.end;
            // 避免把 importantly 这类完整词误拆成 import。
            if ((only.start == 0 && trailing > 2) || only.start > 0) {
                return Collections.emptyList();
            }
        }

        ArrayList<String> lemmas = new ArrayList<>();
        for (TokenMatch match : matches) {
            lemmas.add(match.lemma);
        }
        return lemmas;
    }

    private static TokenMatch longestMatchAt(String token, int start, RecordStore store) {
        int maxEnd = Math.min(token.length(), start + MAX_SEGMENTED_WORD_LENGTH);
        for (int end = maxEnd; end - start >= MIN_SEGMENTED_WORD_LENGTH; end--) {
            String part = token.substring(start, end);
            String lemma = findLemma(part, store);
            if (lemma != null) {
                return new TokenMatch(start, end, lemma);
            }
        }
        return null;
    }

    public static int countCategory(List<String> lemmas, String category, RecordStore store) {
        int count = 0;
        for (String lemma : lemmas) {
            WordEntry entry = get(lemma, store);
            if (entry == null) {
                continue;
            }
            if (entry.hasCategory(category)) {
                count++;
            }
        }
        return count;
    }

    private static String findLemma(String token, RecordStore store) {
        if (isEnabledKnownWord(token, store)) {
            return token;
        }
        if (hasActiveCustomCategory(token, store)) {
            return token;
        }
        if (IRREGULAR.containsKey(token) && isEnabledKnownWord(IRREGULAR.get(token), store)) {
            return IRREGULAR.get(token);
        }

        List<String> candidates = new ArrayList<>();
        if (token.endsWith("ies") && token.length() > 4) {
            candidates.add(token.substring(0, token.length() - 3) + "y");
        }
        if (token.endsWith("ing") && token.length() > 5) {
            String stem = token.substring(0, token.length() - 3);
            candidates.add(stem);
            candidates.add(stem + "e");
        }
        if (token.endsWith("ed") && token.length() > 4) {
            String stem = token.substring(0, token.length() - 2);
            candidates.add(stem);
            candidates.add(stem + "e");
        }
        if (token.endsWith("s") && token.length() > 3) {
            candidates.add(token.substring(0, token.length() - 1));
        }

        for (String candidate : candidates) {
            if (isEnabledKnownWord(candidate, store)) {
                return candidate;
            }
            if (hasActiveCustomCategory(candidate, store)) {
                return candidate;
            }
        }
        return null;
    }

    private static boolean isEnabledKnownWord(String word, RecordStore store) {
        WordEntry entry = WORDS.get(word);
        return entry != null && matchesActiveCategory(entry, store);
    }

    private static boolean hasActiveCustomCategory(String word, RecordStore store) {
        if (store == null) {
            return false;
        }
        Set<String> active = store.loadActiveCategories();
        for (String category : customCategoriesFor(word, store)) {
            if (active.contains(category)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isPendingCandidate(String token) {
        if (token == null || token.length() < MIN_PENDING_WORD_LENGTH || token.length() > MAX_PENDING_WORD_LENGTH) {
            return false;
        }
        if (PENDING_STOP_WORDS.contains(token)) {
            return false;
        }

        boolean hasVowel = false;
        int repeated = 1;
        char last = 0;
        for (int i = 0; i < token.length(); i++) {
            char c = token.charAt(i);
            if (c < 'a' || c > 'z') {
                return false;
            }
            if (c == 'a' || c == 'e' || c == 'i' || c == 'o' || c == 'u' || c == 'y') {
                hasVowel = true;
            }
            if (c == last) {
                repeated++;
                if (repeated >= 3) {
                    return false;
                }
            } else {
                repeated = 1;
                last = c;
            }
        }
        return hasVowel;
    }

    public static List<String> filters(RecordStore store) {
        ArrayList<String> filters = new ArrayList<>();
        filters.add("全部");
        Set<String> active = store.loadActiveCategories();
        for (String category : BUILT_IN_CATEGORIES) {
            if (active.contains(category)) {
                filters.add(category);
            }
        }
        for (String category : store.loadCustomCategories().keySet()) {
            if (active.contains(category)) {
                filters.add(category);
            }
        }
        filters.add(REVIEW_CATEGORY);
        filters.add("收藏");
        return filters;
    }

    public static List<String> builtInCategories() {
        return BUILT_IN_CATEGORIES;
    }

    public static List<String> allCategoriesForSettings(RecordStore store) {
        ArrayList<String> result = new ArrayList<>(BUILT_IN_CATEGORIES);
        result.addAll(store.loadCustomCategories().keySet());
        return result;
    }

    public static String reviewCategory() {
        return REVIEW_CATEGORY;
    }

    public static boolean matchesActiveCategory(WordEntry entry, RecordStore store) {
        if (entry.hasCategory(REVIEW_CATEGORY)) {
            return true;
        }
        if (store == null) {
            return true;
        }
        Set<String> active = store.loadActiveCategories();
        for (String category : entry.categories) {
            if (active.contains(category)) {
                return true;
            }
        }
        return false;
    }

    private static List<String> customCategoriesFor(String word, RecordStore store) {
        if (store == null) {
            return Collections.emptyList();
        }

        HashSet<String> categories = new HashSet<>();
        for (Map.Entry<String, Set<String>> entry : store.loadCustomCategories().entrySet()) {
            if (entry.getValue().contains(word)) {
                categories.add(entry.getKey());
            }
        }
        return new ArrayList<>(categories);
    }

    public static int builtInWordCount() {
        return WORDS.size();
    }

    public static int countKnownWordsForCategory(String category) {
        int count = 0;
        for (WordEntry entry : WORDS.values()) {
            if (entry.hasCategory(category)) {
                count++;
            }
        }
        return count;
    }

    private static class TokenMatch {
        final int start;
        final int end;
        final String lemma;

        TokenMatch(int start, int end, String lemma) {
            this.start = start;
            this.end = end;
            this.lemma = lemma;
        }
    }
}
