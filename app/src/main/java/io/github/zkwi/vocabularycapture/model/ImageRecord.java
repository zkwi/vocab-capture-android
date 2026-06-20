package io.github.zkwi.vocabularycapture.model;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class ImageRecord {
    public String id;
    public String title;
    public String imageUri;
    public String ocrText;
    public long createdAt;
    public List<String> wordLemmas;

    public ImageRecord(String id, String title, String imageUri, String ocrText, long createdAt, List<String> wordLemmas) {
        this.id = id;
        this.title = title;
        this.imageUri = imageUri;
        this.ocrText = ocrText;
        this.createdAt = createdAt;
        this.wordLemmas = wordLemmas == null ? new ArrayList<>() : wordLemmas;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject object = new JSONObject();
        object.put("id", id);
        object.put("title", title);
        object.put("imageUri", imageUri);
        object.put("ocrText", ocrText);
        object.put("createdAt", createdAt);

        JSONArray words = new JSONArray();
        for (String lemma : wordLemmas) {
            words.put(lemma);
        }
        object.put("wordLemmas", words);
        return object;
    }

    public static ImageRecord fromJson(JSONObject object) throws JSONException {
        JSONArray words = object.optJSONArray("wordLemmas");
        List<String> lemmas = new ArrayList<>();
        if (words != null) {
            for (int i = 0; i < words.length(); i++) {
                lemmas.add(words.getString(i));
            }
        }
        return new ImageRecord(
                object.getString("id"),
                object.optString("title", "图片记录"),
                object.optString("imageUri", ""),
                object.optString("ocrText", ""),
                object.optLong("createdAt", System.currentTimeMillis()),
                lemmas
        );
    }
}
