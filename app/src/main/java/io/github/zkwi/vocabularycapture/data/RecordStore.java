package io.github.zkwi.vocabularycapture.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Environment;

import androidx.core.content.FileProvider;

import io.github.zkwi.vocabularycapture.model.ImageRecord;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.InputStream;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class RecordStore {
    private static final String PREFS = "vocabulary_capture";
    private static final String KEY_RECORDS = "records";
    private static final String KEY_FAVORITES = "favorites";
    private static final String KEY_ACTIVE_CATEGORIES = "active_categories";
    private static final String KEY_CUSTOM_CATEGORIES = "custom_categories";
    private static final String KEY_DATA_VERSION = "data_version";
    private static final int CURRENT_DATA_VERSION = 11;
    private static final long CAMERA_REPAIR_WINDOW_MS = 120_000L;

    private final Context context;
    private final SharedPreferences preferences;

    public RecordStore(Context context) {
        this.context = context.getApplicationContext();
        preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        LocalVocabulary.loadBuiltInVocabulary(this.context);
        migrateDataIfNeeded();
    }

    private void migrateDataIfNeeded() {
        int version = preferences.getInt(KEY_DATA_VERSION, 1);
        if (version >= CURRENT_DATA_VERSION) {
            return;
        }

        if (version < 2) {
            // 旧版只保存固定样例文本，升级真实识别后清掉，避免误以为仍是固定识别。
            preferences.edit()
                    .remove(KEY_RECORDS)
                    .remove(KEY_FAVORITES)
                    .putInt(KEY_DATA_VERSION, 2)
                    .commit();
            version = 2;
        }

        if (version < CURRENT_DATA_VERSION) {
            reprocessRecordWords();
        }

        if (version < 6) {
            repairLandscapeCorrectedCameraImages();
        }

        preferences.edit().putInt(KEY_DATA_VERSION, CURRENT_DATA_VERSION).apply();
    }

    public void reprocessRecordWords() {
        List<ImageRecord> records = loadRecords();
        for (ImageRecord record : records) {
            record.wordLemmas = LocalVocabulary.extractLemmas(record.ocrText, this);
        }
        saveRecords(records);
    }

    private void repairLandscapeCorrectedCameraImages() {
        File directory = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        if (directory == null || !directory.exists()) {
            return;
        }

        List<ImageRecord> records = loadRecords();
        boolean changed = false;
        for (ImageRecord record : records) {
            String correctedName = fileNameFromUri(record.imageUri);
            if (correctedName == null || !correctedName.startsWith("corrected_")) {
                continue;
            }

            File correctedFile = new File(directory, correctedName);
            ImageSize correctedSize = readImageSize(correctedFile);
            if (!correctedSize.isLandscape()) {
                continue;
            }

            File original = nearestPortraitCapture(directory, timestampFromName(correctedName, "corrected_"));
            if (original == null) {
                continue;
            }

            Uri originalUri = FileProvider.getUriForFile(context, context.getPackageName() + ".fileprovider", original);
            record.imageUri = originalUri.toString();
            changed = true;
        }

        if (changed) {
            saveRecords(records);
        }
    }

    private File nearestPortraitCapture(File directory, long correctedTimestamp) {
        if (correctedTimestamp <= 0) {
            return null;
        }

        File[] files = directory.listFiles();
        if (files == null) {
            return null;
        }

        File best = null;
        long bestDelta = Long.MAX_VALUE;
        for (File file : files) {
            String name = file.getName();
            if (!name.startsWith("capture_") || !name.endsWith(".jpg")) {
                continue;
            }

            long timestamp = timestampFromName(name, "capture_");
            long delta = correctedTimestamp - timestamp;
            if (timestamp <= 0 || delta < 0 || delta > CAMERA_REPAIR_WINDOW_MS || delta >= bestDelta) {
                continue;
            }

            ImageSize size = readImageSize(file);
            if (!size.isPortrait()) {
                continue;
            }

            best = file;
            bestDelta = delta;
        }
        return best;
    }

    private String fileNameFromUri(String imageUri) {
        if (imageUri == null || imageUri.isEmpty()) {
            return null;
        }
        String lastSegment = Uri.parse(imageUri).getLastPathSegment();
        if (lastSegment == null || lastSegment.isEmpty()) {
            return null;
        }
        return lastSegment;
    }

    private long timestampFromName(String name, String prefix) {
        if (name == null || !name.startsWith(prefix)) {
            return 0L;
        }
        StringBuilder digits = new StringBuilder();
        for (int i = prefix.length(); i < name.length() && digits.length() < 13; i++) {
            char c = name.charAt(i);
            if (!Character.isDigit(c)) {
                break;
            }
            digits.append(c);
        }
        if (digits.length() < 13) {
            return 0L;
        }
        try {
            return Long.parseLong(digits.toString());
        } catch (NumberFormatException ignored) {
            return 0L;
        }
    }

    private ImageSize readImageSize(File file) {
        if (file == null || !file.exists()) {
            return new ImageSize(0, 0);
        }

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream input = context.getContentResolver().openInputStream(Uri.fromFile(file))) {
            if (input == null) {
                return new ImageSize(0, 0);
            }
            BitmapFactory.decodeStream(input, null, options);
        } catch (Exception ignored) {
            return new ImageSize(0, 0);
        }
        return new ImageSize(options.outWidth, options.outHeight);
    }

    public List<ImageRecord> loadRecords() {
        List<ImageRecord> records = new ArrayList<>();
        String raw = preferences.getString(KEY_RECORDS, "[]");
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                records.add(ImageRecord.fromJson(array.getJSONObject(i)));
            }
        } catch (JSONException ignored) {
            // 本地记录损坏时清空即可，避免影响继续使用。
        }
        return records;
    }

    public void addOrUpdate(ImageRecord record) {
        List<ImageRecord> records = loadRecords();
        boolean updated = false;
        for (int i = 0; i < records.size(); i++) {
            if (records.get(i).id.equals(record.id)) {
                records.set(i, record);
                updated = true;
                break;
            }
        }
        if (!updated) {
            records.add(0, record);
        }
        saveRecords(records);
    }

    public void deleteRecord(String id) {
        List<ImageRecord> records = loadRecords();
        for (int i = records.size() - 1; i >= 0; i--) {
            if (records.get(i).id.equals(id)) {
                records.remove(i);
            }
        }
        saveRecords(records);
    }

    public void saveRecords(List<ImageRecord> records) {
        JSONArray array = new JSONArray();
        for (ImageRecord record : records) {
            try {
                array.put(record.toJson());
            } catch (JSONException ignored) {
            }
        }
        preferences.edit().putString(KEY_RECORDS, array.toString()).apply();
    }

    public Set<String> loadFavorites() {
        return new HashSet<>(preferences.getStringSet(KEY_FAVORITES, new HashSet<>()));
    }

    public boolean isFavorite(String lemma) {
        return loadFavorites().contains(lemma);
    }

    public void setFavorite(String lemma, boolean favorite) {
        Set<String> favorites = loadFavorites();
        if (favorite) {
            favorites.add(lemma);
        } else {
            favorites.remove(lemma);
        }
        preferences.edit().putStringSet(KEY_FAVORITES, favorites).apply();
    }

    public Set<String> loadActiveCategories() {
        Set<String> defaults = new HashSet<>(Arrays.asList("CET4", "CET6", "IELTS"));
        return new HashSet<>(preferences.getStringSet(KEY_ACTIVE_CATEGORIES, defaults));
    }

    public void setCategoryEnabled(String category, boolean enabled) {
        Set<String> active = loadActiveCategories();
        if (enabled) {
            active.add(category);
        } else {
            active.remove(category);
        }
        preferences.edit().putStringSet(KEY_ACTIVE_CATEGORIES, active).apply();
    }

    public Map<String, Set<String>> loadCustomCategories() {
        LinkedHashMap<String, Set<String>> result = new LinkedHashMap<>();
        String raw = preferences.getString(KEY_CUSTOM_CATEGORIES, "{}");
        try {
            JSONObject object = new JSONObject(raw);
            JSONArray names = object.names();
            if (names == null) {
                return result;
            }
            for (int i = 0; i < names.length(); i++) {
                String name = names.getString(i);
                JSONArray words = object.optJSONArray(name);
                HashSet<String> values = new HashSet<>();
                if (words != null) {
                    for (int j = 0; j < words.length(); j++) {
                        String word = words.optString(j, "").trim().toLowerCase(Locale.US);
                        if (!word.isEmpty()) {
                            values.add(word);
                        }
                    }
                }
                result.put(name, values);
            }
        } catch (JSONException ignored) {
        }
        return result;
    }

    public void saveCustomCategory(String name, String wordsText) {
        String normalizedName = name == null ? "" : name.trim();
        if (normalizedName.isEmpty()) {
            return;
        }

        Map<String, Set<String>> categories = loadCustomCategories();
        HashSet<String> words = new HashSet<>();
        String[] tokens = (wordsText == null ? "" : wordsText.toLowerCase(Locale.US)).split("[^a-zA-Z]+");
        for (String token : tokens) {
            if (token.length() >= 2) {
                words.add(token);
            }
        }
        categories.put(normalizedName, words);
        saveCustomCategories(categories);
        setCategoryEnabled(normalizedName, true);
    }

    public void deleteCustomCategory(String name) {
        Map<String, Set<String>> categories = loadCustomCategories();
        categories.remove(name);
        saveCustomCategories(categories);

        Set<String> active = loadActiveCategories();
        active.remove(name);
        preferences.edit().putStringSet(KEY_ACTIVE_CATEGORIES, active).apply();
    }

    private void saveCustomCategories(Map<String, Set<String>> categories) {
        JSONObject object = new JSONObject();
        for (Map.Entry<String, Set<String>> entry : categories.entrySet()) {
            JSONArray words = new JSONArray();
            for (String word : entry.getValue()) {
                words.put(word);
            }
            try {
                object.put(entry.getKey(), words);
            } catch (JSONException ignored) {
            }
        }
        preferences.edit().putString(KEY_CUSTOM_CATEGORIES, object.toString()).apply();
    }

    private static class ImageSize {
        final int width;
        final int height;

        ImageSize(int width, int height) {
            this.width = width;
            this.height = height;
        }

        boolean isPortrait() {
            return width > 0 && height > width;
        }

        boolean isLandscape() {
            return height > 0 && width > height;
        }
    }
}
