package io.github.zkwi.vocabularycapture;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.speech.tts.TextToSpeech;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import io.github.zkwi.vocabularycapture.data.LocalVocabulary;
import io.github.zkwi.vocabularycapture.data.RecordStore;
import io.github.zkwi.vocabularycapture.model.ImageRecord;
import io.github.zkwi.vocabularycapture.model.WordEntry;
import io.github.zkwi.vocabularycapture.ocr.MlKitOcrEngine;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class MainActivity extends Activity implements TextToSpeech.OnInitListener {
    private static final int REQUEST_PICK_IMAGE = 1001;
    private static final int REQUEST_CAPTURE_IMAGE = 1002;
    private static final String STATE_PENDING_CAMERA_URI = "pending_camera_uri";
    private static final String STATE_PENDING_CAMERA_FILE = "pending_camera_file";
    private static final String STATE_PREVIEW_IMAGE_URI = "preview_image_uri";
    private static final String STATE_SHOW_OCR_TEXT = "show_ocr_text";

    private static final int COLOR_BG = Color.rgb(246, 250, 254);
    private static final int COLOR_SURFACE = Color.WHITE;
    private static final int COLOR_TEXT = Color.rgb(24, 35, 53);
    private static final int COLOR_MUTED = Color.rgb(91, 108, 129);
    private static final int COLOR_LINE = Color.rgb(218, 229, 242);
    private static final int COLOR_PRIMARY = Color.rgb(52, 139, 246);
    private static final int COLOR_PRIMARY_LIGHT = Color.rgb(232, 244, 255);
    private static final int COLOR_PRIMARY_SOFT = Color.rgb(241, 248, 255);
    private static final int COLOR_DANGER = Color.rgb(194, 73, 82);
    private static final int COLOR_DANGER_LIGHT = Color.rgb(255, 239, 241);
    private static final int COLOR_WARNING = Color.rgb(174, 112, 22);
    private static final int COLOR_WARNING_LIGHT = Color.rgb(255, 247, 230);

    private RecordStore store;
    private MlKitOcrEngine ocrEngine;
    private TextToSpeech textToSpeech;
    private boolean ttsReady = false;
    private boolean recognizing = false;
    private String statusMessage = "";
    private String settingsMessage = "";

    private int activeTab = 0;
    private String wordFilter = "全部";
    private ImageRecord currentRecord;
    private WordEntry selectedWord;
    private Uri pendingCameraUri;
    private String pendingCameraUriString = "";
    private String pendingCameraFilePath = "";
    private String previewImageUri = "";
    private boolean showOcrText = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(COLOR_BG);
        getWindow().setNavigationBarColor(Color.WHITE);

        store = new RecordStore(this);
        ocrEngine = new MlKitOcrEngine();
        textToSpeech = new TextToSpeech(this, this);

        if (savedInstanceState != null) {
            pendingCameraUriString = savedInstanceState.getString(STATE_PENDING_CAMERA_URI, "");
            pendingCameraFilePath = savedInstanceState.getString(STATE_PENDING_CAMERA_FILE, "");
            previewImageUri = savedInstanceState.getString(STATE_PREVIEW_IMAGE_URI, "");
            showOcrText = savedInstanceState.getBoolean(STATE_SHOW_OCR_TEXT, false);
            if (!pendingCameraUriString.isEmpty()) {
                pendingCameraUri = Uri.parse(pendingCameraUriString);
            }
        }

        List<ImageRecord> records = store.loadRecords();
        if (!records.isEmpty()) {
            currentRecord = records.get(0);
            selectFirstWord(currentRecord);
        }
        render();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_PENDING_CAMERA_URI, pendingCameraUriString);
        outState.putString(STATE_PENDING_CAMERA_FILE, pendingCameraFilePath);
        outState.putString(STATE_PREVIEW_IMAGE_URI, previewImageUri);
        outState.putBoolean(STATE_SHOW_OCR_TEXT, showOcrText);
    }

    @Override
    protected void onDestroy() {
        if (textToSpeech != null) {
            textToSpeech.shutdown();
        }
        if (ocrEngine != null) {
            ocrEngine.close();
        }
        super.onDestroy();
    }

    @Override
    public void onInit(int status) {
        if (status == TextToSpeech.SUCCESS) {
            textToSpeech.setLanguage(Locale.US);
            ttsReady = true;
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_CAPTURE_IMAGE) {
            handleCameraResult(resultCode);
            return;
        }

        if (resultCode != RESULT_OK) {
            return;
        }

        if (requestCode == REQUEST_PICK_IMAGE && data != null && data.getData() != null) {
            Uri uri = data.getData();
            try {
                if ((data.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0) {
                    getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                }
            } catch (RuntimeException ignored) {
            }
            recognizeImage("相册图片", uri);
        }
    }

    private void render() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(COLOR_BG);
        root.setLayoutParams(matchParent());

        root.addView(renderHeader());

        FrameLayout content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(matchParentWidth(), 0, 1));
        if (activeTab == 0) {
            content.addView(renderScanPage());
        } else if (activeTab == 1) {
            content.addView(renderImagesPage());
        } else if (activeTab == 2) {
            content.addView(renderWordsPage());
        } else {
            content.addView(renderSettingsPage());
        }

        root.addView(renderBottomNav());
        setContentView(root);
    }

    private View renderHeader() {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(20), getStatusBarHeight() + dp(14), dp(20), dp(10));
        header.setBackgroundColor(COLOR_BG);

        header.addView(label("生词捕捉", 22, COLOR_TEXT, Typeface.BOLD));

        header.addView(label(tabSubtitle(), 13, COLOR_MUTED, Typeface.NORMAL), topMargin(4));
        return header;
    }

    private String tabSubtitle() {
        if (activeTab == 0) {
            return "扫描提词";
        }
        if (activeTab == 1) {
            return "识别记录";
        }
        if (activeTab == 2) {
            return "词汇复习";
        }
        return "分类设置";
    }

    private View renderBottomNav() {
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setPadding(dp(10), dp(8), dp(10), dp(10));
        nav.setBackgroundColor(Color.WHITE);

        nav.addView(navItem("扫描", 0), weightedWithEndMargin());
        nav.addView(navItem("记录", 1), weightedWithEndMargin());
        nav.addView(navItem("词汇", 2), weightedWithEndMargin());
        nav.addView(navItem("设置", 3), weighted());
        return nav;
    }

    private TextView navItem(String text, int tab) {
        boolean selected = activeTab == tab;
        TextView item = label(text, 15, selected ? COLOR_PRIMARY : COLOR_MUTED, selected ? Typeface.BOLD : Typeface.NORMAL);
        item.setGravity(Gravity.CENTER);
        item.setMinHeight(dp(42));
        item.setBackground(round(selected ? COLOR_PRIMARY_LIGHT : Color.TRANSPARENT, 8, Color.TRANSPARENT));
        item.setOnClickListener(v -> {
            activeTab = tab;
            render();
        });
        return item;
    }

    private View renderScanPage() {
        ScrollView scrollView = new ScrollView(this);
        LinearLayout content = pageContent();
        scrollView.addView(content);

        content.addView(scanActionPanel());

        if (!statusMessage.isEmpty() || recognizing) {
            boolean warning = isWarningStatus(statusMessage);
            int textColor = recognizing ? COLOR_PRIMARY : (warning ? COLOR_WARNING : COLOR_PRIMARY);
            int bgColor = recognizing ? COLOR_PRIMARY_LIGHT : (warning ? COLOR_WARNING_LIGHT : COLOR_PRIMARY_SOFT);
            content.addView(statusBox(recognizing ? "正在识别图片，请稍等" : statusMessage, textColor, bgColor), topMargin(10));
        }

        if (currentRecord == null) {
            View preview = imagePreview(null);
            LinearLayout.LayoutParams previewParams = (LinearLayout.LayoutParams) preview.getLayoutParams();
            previewParams.topMargin = dp(12);
            content.addView(preview, previewParams);
            if (recognizing) {
                content.addView(emptyState("正在分析图片", "识别完成后会自动生成重点词汇。"), topMargin(12));
                return scrollView;
            }
            if (!previewImageUri.isEmpty()) {
                content.addView(emptyState("暂未生成结果", "可以重拍、换一张更清晰的图片，或直接粘贴文本提取。"), topMargin(12));
                content.addView(manualTextBox(), topMargin(12));
                return scrollView;
            }
            content.addView(emptyState("还没有识别内容", "拍照、选择图片，或直接粘贴一段英文文本。"), topMargin(12));
            content.addView(manualTextBox(), topMargin(12));
            return scrollView;
        }

        content.addView(resultSummary(), topMargin(12));
        content.addView(scanResultActions(), topMargin(10));

        content.addView(button(showOcrText ? "收起识别文字" : "校对识别文字", false, v -> {
            showOcrText = !showOcrText;
            render();
        }), topMargin(16));
        if (showOcrText) {
            EditText editor = new EditText(this);
            editor.setText(currentRecord.ocrText);
            editor.setTextSize(15);
            editor.setTextColor(COLOR_TEXT);
            editor.setGravity(Gravity.TOP | Gravity.START);
            editor.setMinLines(3);
            editor.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
            editor.setPadding(dp(12), dp(10), dp(12), dp(10));
            editor.setBackground(round(COLOR_SURFACE, 8, COLOR_LINE));
            content.addView(editor, topMargin(8));
            content.addView(button("重新提取词汇", true, v -> analyzeEditorText(editor.getText().toString())), topMargin(8));
        }
        if (currentRecord.imageUri != null && !currentRecord.imageUri.isEmpty()) {
            content.addView(sectionTitle("原图"), topMargin(14));
            View preview = imagePreview(currentRecord);
            LinearLayout.LayoutParams previewParams = (LinearLayout.LayoutParams) preview.getLayoutParams();
            previewParams.topMargin = dp(8);
            content.addView(preview, previewParams);
        }
        content.addView(renderCurrentWords(), topMargin(14));
        return scrollView;
    }

    private View scanActionPanel() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(14), dp(14), dp(14), dp(14));
        panel.setBackground(round(COLOR_SURFACE, 8, COLOR_LINE));

        boolean hasResult = currentRecord != null;
        panel.addView(label(hasResult ? "导入新材料" : "导入材料", 17, COLOR_TEXT, Typeface.BOLD));
        panel.addView(label("拍照或从相册选择，识别后会自动保存。", 13, COLOR_MUTED, Typeface.NORMAL), topMargin(4));

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.addView(button("拍照识别", true, v -> openCamera(), COLOR_PRIMARY, !recognizing), weightedWithEndMargin());
        actions.addView(button("相册识别", false, v -> openGallery(), COLOR_PRIMARY, !recognizing), weighted());
        panel.addView(actions, topMargin(12));
        return panel;
    }

    private boolean isWarningStatus(String message) {
        return message.startsWith("识别失败")
                || message.startsWith("未识别")
                || message.startsWith("当前设备")
                || message.startsWith("无法打开")
                || message.startsWith("拍照完成")
                || message.startsWith("已取消");
    }

    private View manualTextBox() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(14), dp(14), dp(14), dp(14));
        box.setBackground(round(COLOR_SURFACE, 8, COLOR_LINE));
        box.addView(label("文本提取", 16, COLOR_TEXT, Typeface.BOLD));

        EditText input = textInput("粘贴英文段落");
        input.setMinLines(3);
        input.setGravity(Gravity.TOP | Gravity.START);
        box.addView(input, topMargin(8));
        box.addView(button("提取单词", true, v -> analyzeEditorText(input.getText().toString())), topMargin(10));
        return box;
    }

    private View resultSummary() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(10), dp(12), dp(10));
        box.setBackground(round(COLOR_PRIMARY_SOFT, 8, Color.TRANSPARENT));
        box.addView(label("本次结果", 14, COLOR_PRIMARY, Typeface.BOLD));
        box.addView(label(compactWordSummary(currentRecord.wordLemmas), 13, COLOR_MUTED, Typeface.NORMAL), topMargin(4));
        int recognizedCount = LocalVocabulary.countRecognizedWords(currentRecord.ocrText);
        int pendingCount = pendingCandidateCount(currentRecord.wordLemmas);
        String hint = currentRecord.wordLemmas.isEmpty()
                ? (recognizedCount > 0
                ? "未找到可复习词。可调整学习目标，或加入自定义词表。"
                : "没有提取到词汇，可编辑下方文本后重新提取。")
                : pendingCount > 0
                ? "其中少量词建议复核，可在词汇页处理。"
                : "已保存，可直接进入词汇页复习。";
        box.addView(label(hint, 12, COLOR_MUTED, Typeface.NORMAL), topMargin(4));
        return box;
    }

    private View scanResultActions() {
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.addView(button("查看记录", false, v -> {
            activeTab = 1;
            render();
        }), weightedWithEndMargin());
        actions.addView(button("复习词汇", true, v -> {
            wordFilter = "全部";
            activeTab = 2;
            render();
        }), weighted());
        return actions;
    }

    private View renderCurrentWords() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        if (currentRecord.wordLemmas.isEmpty()) {
            box.addView(emptyState("没有提取到词汇", "可以编辑识别文本、开启更多分类，或添加自己的词表。"));
            box.addView(button("打开分类设置", false, v -> {
                activeTab = 3;
                render();
            }), topMargin(8));
            return box;
        }

        box.addView(sectionTitle("重点词汇"));
        for (String lemma : currentRecord.wordLemmas) {
            WordEntry entry = LocalVocabulary.get(lemma, store);
            if (entry != null) {
                box.addView(wordCard(entry, 0, currentRecord.title, true), topMargin(8));
            }
        }
        return box;
    }

    private View renderImagesPage() {
        ScrollView scrollView = new ScrollView(this);
        LinearLayout content = pageContent();
        scrollView.addView(content);

        List<ImageRecord> records = store.loadRecords();
        if (records.isEmpty()) {
            content.addView(emptyState("暂无识别记录", "完成一次拍照或相册识别后，会在这里保留最近结果。"));
            content.addView(button("去扫描", true, v -> {
                activeTab = 0;
                render();
            }), topMargin(10));
            return scrollView;
        }

        content.addView(button("导入材料", false, v -> {
            activeTab = 0;
            render();
        }));

        for (ImageRecord record : records) {
            content.addView(imageRecordCard(record), topMargin(10));
        }
        return scrollView;
    }

    private View renderWordsPage() {
        ScrollView scrollView = new ScrollView(this);
        LinearLayout content = pageContent();
        scrollView.addView(content);

        content.addView(renderFilterBar());

        Map<String, Integer> counts = aggregateWordCounts();
        content.addView(reviewPageActions(), topMargin(10));

        boolean hasWord = false;
        for (Map.Entry<String, Integer> item : counts.entrySet()) {
            WordEntry entry = LocalVocabulary.get(item.getKey(), store);
            if (entry == null || !matchesFilter(entry)) {
                continue;
            }
            content.addView(wordCard(entry, item.getValue(), latestSourceFor(entry.word), true), topMargin(10));
            hasWord = true;
        }

        if (!hasWord) {
            content.addView(emptyState("没有可复习词汇", "先扫描一张图片，或切换到其他分类筛选。"), topMargin(12));
            content.addView(button("去扫描", true, v -> {
                activeTab = 0;
                render();
            }), topMargin(10));
        }
        return scrollView;
    }

    private View reviewPageActions() {
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.addView(button("导入材料", false, v -> {
            activeTab = 0;
            render();
        }), weightedWithEndMargin());
        actions.addView(button("查看记录", false, v -> {
            activeTab = 1;
            render();
        }), weighted());
        return actions;
    }

    private View renderFilterBar() {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        List<String> filters = LocalVocabulary.filters(store);
        for (int i = 0; i < filters.size(); i += 3) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            int end = Math.min(i + 3, filters.size());
            for (int j = i; j < end; j++) {
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, wrapContent(), 1);
                if (j < end - 1) {
                    params.rightMargin = dp(8);
                }
                row.addView(filterButton(filters.get(j)), params);
            }
            container.addView(row, i == 0 ? new LinearLayout.LayoutParams(matchParentWidth(), wrapContent()) : topMargin(8));
        }
        return container;
    }

    private TextView filterButton(String filter) {
        boolean selected = wordFilter.equals(filter);
        TextView view = label(filter, 14, selected ? Color.WHITE : COLOR_PRIMARY, selected ? Typeface.BOLD : Typeface.NORMAL);
        view.setGravity(Gravity.CENTER);
        view.setMinHeight(dp(38));
        view.setMinWidth(dp(72));
        view.setPadding(dp(14), 0, dp(14), 0);
        view.setBackground(round(selected ? COLOR_PRIMARY : COLOR_PRIMARY_LIGHT, 8, Color.TRANSPARENT));
        view.setOnClickListener(v -> {
            wordFilter = filter;
            render();
        });
        return view;
    }

    private View renderSettingsPage() {
        ScrollView scrollView = new ScrollView(this);
        LinearLayout content = pageContent();
        scrollView.addView(content);

        content.addView(sectionTitle("学习目标"));
        content.addView(label("开启需要复习的分类，关闭暂时不用的目标。", 13, COLOR_MUTED, Typeface.NORMAL), topMargin(4));
        if (!settingsMessage.isEmpty()) {
            content.addView(statusBox(settingsMessage, COLOR_PRIMARY, COLOR_PRIMARY_SOFT), topMargin(8));
        }

        for (String category : LocalVocabulary.allCategoriesForSettings(store)) {
            content.addView(categoryRow(category), topMargin(8));
        }

        content.addView(sectionTitle("自定义分类"), topMargin(18));
        EditText name = textInput("分类名，例如 专业英语、医学英语");
        content.addView(name, topMargin(8));

        EditText words = textInput("输入单词，用空格、逗号或换行分隔");
        words.setMinLines(4);
        words.setGravity(Gravity.TOP | Gravity.START);
        content.addView(words, topMargin(8));

        content.addView(button("保存词表", true, v -> saveCustomCategoryFromInputs(name, words)), topMargin(10));
        return scrollView;
    }

    private View categoryRow(String category) {
        boolean active = store.loadActiveCategories().contains(category);
        boolean custom = !LocalVocabulary.builtInCategories().contains(category);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(10), dp(12), dp(10));
        row.setBackground(round(COLOR_SURFACE, 8, COLOR_LINE));

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        row.addView(info, new LinearLayout.LayoutParams(0, wrapContent(), 1));
        info.addView(label(category, 16, COLOR_TEXT, Typeface.BOLD));
        info.addView(label((custom ? "自定义词表" : "内置词表") + " · " + (active ? "已开启" : "已关闭"), 12, COLOR_MUTED, Typeface.NORMAL), topMargin(2));

        row.addView(button(active ? "关闭" : "开启", !active, v -> {
            store.setCategoryEnabled(category, !store.loadActiveCategories().contains(category));
            if (wordFilter.equals(category)) {
                wordFilter = "全部";
            }
            settingsMessage = category + (active ? " 已关闭" : " 已开启");
            render();
        }, active ? COLOR_WARNING : COLOR_PRIMARY), fixedWidth(92));

        if (custom) {
            LinearLayout.LayoutParams params = fixedWidth(64);
            params.leftMargin = dp(8);
            row.addView(button("删除", false, v -> confirmDeleteCategory(category), COLOR_DANGER), params);
        }
        return row;
    }

    private void saveCustomCategoryFromInputs(EditText nameInput, EditText wordsInput) {
        String name = nameInput.getText().toString().trim();
        String words = wordsInput.getText().toString().trim();
        if (name.isEmpty()) {
            Toast.makeText(this, "先填写分类名", Toast.LENGTH_SHORT).show();
            return;
        }
        int wordCount = countInputWords(words);
        if (wordCount == 0) {
            Toast.makeText(this, "先输入词表单词", Toast.LENGTH_SHORT).show();
            return;
        }
        store.saveCustomCategory(name, words);
        store.reprocessRecordWords();
        reloadCurrentRecord();
        wordFilter = "全部";
        settingsMessage = "已保存 " + name + "，历史词汇已更新";
        render();
    }

    private void reloadCurrentRecord() {
        if (currentRecord == null) {
            return;
        }
        String currentId = currentRecord.id;
        for (ImageRecord record : store.loadRecords()) {
            if (record.id.equals(currentId)) {
                currentRecord = record;
                selectFirstWord(record);
                return;
            }
        }
    }

    private int countInputWords(String words) {
        int count = 0;
        String[] tokens = words.toLowerCase(Locale.US).split("[^a-zA-Z]+");
        for (String token : tokens) {
            if (token.length() >= 2) {
                count++;
            }
        }
        return count;
    }

    private View imageRecordCard(ImageRecord record) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12), dp(12), dp(12), dp(12));
        boolean current = currentRecord != null && currentRecord.id.equals(record.id);
        card.setBackground(round(COLOR_SURFACE, 8, current ? COLOR_PRIMARY : COLOR_LINE));
        card.setOnClickListener(v -> {
            previewImageUri = "";
            showOcrText = false;
            currentRecord = record;
            selectFirstWord(record);
            activeTab = 0;
            render();
        });

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(top);

        top.addView(thumbnail(record), new LinearLayout.LayoutParams(dp(72), dp(72)));

        LinearLayout info = new LinearLayout(this);
        info.setOrientation(LinearLayout.VERTICAL);
        info.setPadding(dp(12), 0, 0, 0);
        top.addView(info, new LinearLayout.LayoutParams(0, wrapContent(), 1));

        info.addView(label(record.title + " · " + formatTime(record.createdAt), 15, COLOR_TEXT, Typeface.BOLD));
        info.addView(label(compactWordSummary(record.wordLemmas), 13, COLOR_MUTED, Typeface.NORMAL), topMargin(5));
        if (!record.wordLemmas.isEmpty()) {
            info.addView(label("重点词：" + wordList(record.wordLemmas), 13, COLOR_PRIMARY, Typeface.BOLD), topMargin(5));
        }

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.addView(button("查看", false, v -> {
            previewImageUri = "";
            showOcrText = false;
            currentRecord = record;
            selectFirstWord(record);
            activeTab = 0;
            render();
        }), weightedWithEndMargin());
        actions.addView(button("复习", true, v -> {
            currentRecord = record;
            selectFirstWord(record);
            wordFilter = "全部";
            activeTab = 2;
            render();
        }), weightedWithEndMargin());
        actions.addView(button("删除", false, v -> confirmDeleteRecord(record), COLOR_DANGER), fixedWidth(72));
        card.addView(actions, topMargin(10));
        return card;
    }

    private void confirmDeleteRecord(ImageRecord record) {
        new AlertDialog.Builder(this)
                .setTitle("删除这条记录？")
                .setMessage("删除后，这张图片提取出的词汇也会从历史中移除。")
                .setNegativeButton("取消", null)
                .setPositiveButton("删除", (dialog, which) -> deleteRecord(record))
                .show();
    }

    private void deleteRecord(ImageRecord record) {
        store.deleteRecord(record.id);
        if (currentRecord != null && currentRecord.id.equals(record.id)) {
            List<ImageRecord> records = store.loadRecords();
            currentRecord = records.isEmpty() ? null : records.get(0);
            selectFirstWord(currentRecord);
        }
        render();
    }

    private void confirmDeleteCategory(String category) {
        new AlertDialog.Builder(this)
                .setTitle("删除这个分类？")
                .setMessage("自定义分类删除后，历史记录会重新整理词汇。")
                .setNegativeButton("取消", null)
                .setPositiveButton("删除", (dialog, which) -> {
                    store.deleteCustomCategory(category);
                    store.reprocessRecordWords();
                    reloadCurrentRecord();
                    if (wordFilter.equals(category)) {
                        wordFilter = "全部";
                    }
                    settingsMessage = "已删除 " + category;
                    render();
                })
                .show();
    }

    private View wordCard(WordEntry entry, int count, String source, boolean showActions) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12), dp(12), dp(12), dp(12));
        card.setBackground(round(COLOR_SURFACE, 8, COLOR_LINE));

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(top);

        top.addView(label(entry.word, 18, COLOR_TEXT, Typeface.BOLD), new LinearLayout.LayoutParams(0, wrapContent(), 1));
        top.addView(chip(entry.displayLevel()));

        String detail = entry.phonetic == null || entry.phonetic.isEmpty()
                ? entry.translation
                : entry.phonetic + " · " + entry.translation;
        card.addView(label(detail, 14, COLOR_TEXT, Typeface.NORMAL), topMargin(8));

        if (count > 0 || source != null) {
            String meta = count > 0 ? "出现 " + count + " 次" : "";
            if (source != null && !source.isEmpty()) {
                meta = meta.isEmpty() ? "来源：" + source : meta + " · 来源：" + source;
            }
            card.addView(label(meta, 12, COLOR_MUTED, Typeface.NORMAL), topMargin(6));
        }

        if (entry.example != null && !entry.example.isEmpty() && !entry.example.startsWith("来自")) {
            TextView example = label(entry.example, 13, COLOR_MUTED, Typeface.NORMAL);
            example.setPadding(0, dp(2), 0, 0);
            card.addView(example, topMargin(6));
        }

        if (showActions) {
            LinearLayout actions = new LinearLayout(this);
            actions.setOrientation(LinearLayout.HORIZONTAL);
            actions.addView(button("读音", false, v -> speak(entry.word)), weightedWithEndMargin());
            boolean favorite = store.isFavorite(entry.word);
            actions.addView(button(favorite ? "已收藏" : "收藏", favorite, v -> {
                store.setFavorite(entry.word, !store.isFavorite(entry.word));
                render();
            }), weighted());
            card.addView(actions, topMargin(10));
        }
        return card;
    }

    private View imagePreview(ImageRecord record) {
        FrameLayout frame = new FrameLayout(this);
        frame.setBackground(round(COLOR_PRIMARY_SOFT, 8, COLOR_LINE));

        String imageUri = !previewImageUri.isEmpty()
                ? previewImageUri
                : (record == null ? "" : record.imageUri);
        PreviewSizing sizing = previewSizingFor(imageUri);
        int previewHeight = sizing.height;
        frame.setMinimumHeight(previewHeight);

        if (imageUri != null && !imageUri.isEmpty()) {
            ImageView imageView = new ImageView(this);
            imageView.setScaleType(sizing.scaleType);
            imageView.setBackgroundColor(COLOR_PRIMARY_SOFT);
            imageView.setAdjustViewBounds(false);
            try {
                imageView.setImageURI(Uri.parse(imageUri));
            } catch (Exception ignored) {
            }
            frame.addView(imageView, matchParentFrame());
        } else {
            String text = record == null ? "等待图片" : "文本记录";
            TextView placeholder = label(text, 15, COLOR_PRIMARY, Typeface.BOLD);
            placeholder.setGravity(Gravity.CENTER);
            frame.addView(placeholder, matchParentFrame());
        }

        frame.setLayoutParams(new LinearLayout.LayoutParams(matchParentWidth(), previewHeight));
        return frame;
    }

    private PreviewSizing previewSizingFor(String imageUri) {
        if (imageUri == null || imageUri.isEmpty()) {
            return new PreviewSizing(dp(160), ImageView.ScaleType.FIT_CENTER);
        }

        ImageBounds bounds = readImageBounds(imageUri);
        if (!bounds.isValid()) {
            return new PreviewSizing(dp(220), ImageView.ScaleType.FIT_CENTER);
        }

        int frameWidth = Math.max(dp(240), getResources().getDisplayMetrics().widthPixels - dp(32));
        float imageRatio = (float) bounds.height / (float) bounds.width;
        int calculatedHeight = Math.round(frameWidth * imageRatio);
        int height = clamp(calculatedHeight, dp(180), dp(280));
        ImageView.ScaleType scaleType = Math.abs(height - calculatedHeight) > dp(2)
                ? ImageView.ScaleType.CENTER_CROP
                : ImageView.ScaleType.FIT_CENTER;
        return new PreviewSizing(height, scaleType);
    }

    private ImageBounds readImageBounds(String imageUri) {
        Uri uri = Uri.parse(imageUri);
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            if (input == null) {
                return new ImageBounds(0, 0);
            }
            BitmapFactory.decodeStream(input, null, options);
        } catch (Exception ignored) {
            return new ImageBounds(0, 0);
        }

        int width = options.outWidth;
        int height = options.outHeight;
        if (width <= 0 || height <= 0) {
            return new ImageBounds(0, 0);
        }
        if (isRotatedImage(uri)) {
            return new ImageBounds(height, width);
        }
        return new ImageBounds(width, height);
    }

    private boolean isRotatedImage(Uri uri) {
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            if (input == null) {
                return false;
            }
            ExifInterface exif = new ExifInterface(input);
            int orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            return orientation == ExifInterface.ORIENTATION_ROTATE_90
                    || orientation == ExifInterface.ORIENTATION_ROTATE_270
                    || orientation == ExifInterface.ORIENTATION_TRANSPOSE
                    || orientation == ExifInterface.ORIENTATION_TRANSVERSE;
        } catch (Exception ignored) {
            return false;
        }
    }

    private int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static class ImageBounds {
        final int width;
        final int height;

        ImageBounds(int width, int height) {
            this.width = width;
            this.height = height;
        }

        boolean isValid() {
            return width > 0 && height > 0;
        }
    }

    private static class PreviewSizing {
        final int height;
        final ImageView.ScaleType scaleType;

        PreviewSizing(int height, ImageView.ScaleType scaleType) {
            this.height = height;
            this.scaleType = scaleType;
        }
    }

    private View thumbnail(ImageRecord record) {
        FrameLayout frame = new FrameLayout(this);
        frame.setBackground(round(COLOR_PRIMARY_SOFT, 8, COLOR_LINE));
        if (record.imageUri != null && !record.imageUri.isEmpty()) {
            ImageView imageView = new ImageView(this);
            imageView.setScaleType(ImageView.ScaleType.CENTER_CROP);
            try {
                imageView.setImageURI(Uri.parse(record.imageUri));
            } catch (Exception ignored) {
            }
            frame.addView(imageView, matchParentFrame());
        } else {
            TextView text = label("TXT", 14, COLOR_PRIMARY, Typeface.BOLD);
            text.setGravity(Gravity.CENTER);
            frame.addView(text, matchParentFrame());
        }
        return frame;
    }

    private TextView button(String text, boolean primary, View.OnClickListener listener) {
        return button(text, primary, listener, COLOR_PRIMARY);
    }

    private TextView button(String text, boolean primary, View.OnClickListener listener, int color) {
        return button(text, primary, listener, color, true);
    }

    private TextView button(String text, boolean primary, View.OnClickListener listener, int color, boolean enabled) {
        TextView view = label(text, 14, primary ? Color.WHITE : color, Typeface.BOLD);
        view.setGravity(Gravity.CENTER);
        view.setMinHeight(dp(42));
        view.setPadding(dp(10), 0, dp(10), 0);
        int background = primary ? color : secondaryBackground(color);
        if (!enabled) {
            background = Color.rgb(232, 237, 244);
            view.setTextColor(Color.rgb(142, 154, 169));
        }
        view.setBackground(round(background, 8, Color.TRANSPARENT));
        view.setOnClickListener(enabled ? listener : null);
        view.setClickable(enabled);
        return view;
    }

    private int secondaryBackground(int color) {
        if (color == COLOR_DANGER) {
            return COLOR_DANGER_LIGHT;
        }
        if (color == COLOR_WARNING) {
            return COLOR_WARNING_LIGHT;
        }
        return COLOR_PRIMARY_LIGHT;
    }

    private TextView chip(String text) {
        TextView chip = label(text, 12, COLOR_PRIMARY, Typeface.BOLD);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(dp(8), dp(4), dp(8), dp(4));
        chip.setBackground(round(COLOR_PRIMARY_LIGHT, 8, Color.TRANSPARENT));
        return chip;
    }

    private TextView sectionTitle(String text) {
        return label(text, 16, COLOR_TEXT, Typeface.BOLD);
    }

    private TextView emptyText(String text) {
        TextView view = label(text, 14, COLOR_MUTED, Typeface.NORMAL);
        view.setGravity(Gravity.CENTER);
        view.setMinHeight(dp(90));
        view.setPadding(dp(12), dp(10), dp(12), dp(10));
        view.setBackground(round(COLOR_SURFACE, 8, COLOR_LINE));
        return view;
    }

    private View emptyState(String title, String body) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER);
        box.setMinimumHeight(dp(116));
        box.setPadding(dp(16), dp(16), dp(16), dp(16));
        box.setBackground(round(COLOR_SURFACE, 8, COLOR_LINE));
        box.addView(label(title, 16, COLOR_TEXT, Typeface.BOLD));
        box.addView(label(body, 13, COLOR_MUTED, Typeface.NORMAL), topMargin(6));
        return box;
    }

    private TextView statusBox(String text) {
        TextView view = label(text, 13, COLOR_MUTED, Typeface.NORMAL);
        view.setPadding(dp(12), dp(10), dp(12), dp(10));
        view.setBackground(round(COLOR_SURFACE, 8, COLOR_LINE));
        return view;
    }

    private TextView statusBox(String text, int textColor, int backgroundColor) {
        TextView view = label(text, 13, textColor, Typeface.NORMAL);
        view.setPadding(dp(12), dp(10), dp(12), dp(10));
        view.setBackground(round(backgroundColor, 8, Color.TRANSPARENT));
        return view;
    }

    private EditText textInput(String hint) {
        EditText input = new EditText(this);
        input.setTextSize(14);
        input.setTextColor(COLOR_TEXT);
        input.setHint(hint);
        input.setHintTextColor(Color.rgb(140, 149, 158));
        input.setSingleLine(false);
        input.setPadding(dp(12), dp(10), dp(12), dp(10));
        input.setBackground(round(COLOR_SURFACE, 8, COLOR_LINE));
        return input;
    }

    private LinearLayout pageContent() {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(4), dp(16), dp(16));
        return content;
    }

    private TextView label(String text, int sp, int color, int style) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(sp);
        view.setTextColor(color);
        view.setTypeface(Typeface.DEFAULT, style);
        view.setIncludeFontPadding(true);
        return view;
    }

    private void openGallery() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            startActivityForResult(intent, REQUEST_PICK_IMAGE);
        } catch (ActivityNotFoundException exception) {
            Toast.makeText(this, "无法打开相册", Toast.LENGTH_SHORT).show();
        }
    }

    private void openCamera() {
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        if (intent.resolveActivity(getPackageManager()) == null) {
            statusMessage = "当前设备没有可用相机，可以先用相册识别。";
            render();
            Toast.makeText(this, "没有可用相机应用", Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            File file = createCameraImageFile();
            pendingCameraUri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
            pendingCameraUriString = pendingCameraUri.toString();
            pendingCameraFilePath = file.getAbsolutePath();
            intent.putExtra(MediaStore.EXTRA_OUTPUT, pendingCameraUri);
            intent.setClipData(ClipData.newUri(getContentResolver(), "capture", pendingCameraUri));
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            statusMessage = "拍照后会自动识别图片";
            startActivityForResult(intent, REQUEST_CAPTURE_IMAGE);
        } catch (ActivityNotFoundException exception) {
            clearPendingCamera();
            statusMessage = "无法打开相机，可以改用相册识别。";
            render();
        } catch (IOException exception) {
            clearPendingCamera();
            statusMessage = "创建图片文件失败，请重试。";
            render();
            Toast.makeText(this, "创建图片文件失败", Toast.LENGTH_SHORT).show();
        }
    }

    private void handleCameraResult(int resultCode) {
        Uri uri = resolvePendingCameraUri();
        boolean hasImageFile = pendingCameraFileHasContent();
        if ((resultCode == RESULT_OK || hasImageFile) && uri != null) {
            previewImageUri = uri.toString();
            clearPendingCamera();
            recognizeImage("拍照图片", uri);
            return;
        }

        clearPendingCamera();
        if (resultCode == RESULT_OK) {
            statusMessage = "拍照完成，但没有找到图片文件，请重试。";
        } else {
            statusMessage = "已取消拍照";
        }
        render();
    }

    private Uri resolvePendingCameraUri() {
        if (pendingCameraUri != null) {
            return pendingCameraUri;
        }
        if (!pendingCameraUriString.isEmpty()) {
            return Uri.parse(pendingCameraUriString);
        }
        if (!pendingCameraFilePath.isEmpty()) {
            File file = new File(pendingCameraFilePath);
            if (file.exists()) {
                return FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
            }
        }
        return null;
    }

    private boolean pendingCameraFileHasContent() {
        if (pendingCameraFilePath.isEmpty()) {
            return false;
        }
        File file = new File(pendingCameraFilePath);
        return file.exists() && file.length() > 0;
    }

    private void clearPendingCamera() {
        pendingCameraUri = null;
        pendingCameraUriString = "";
        pendingCameraFilePath = "";
    }

    private File createCameraImageFile() throws IOException {
        File directory = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        if (directory == null) {
            directory = getFilesDir();
        }
        if (!directory.exists()) {
            directory.mkdirs();
        }
        return File.createTempFile("capture_" + System.currentTimeMillis(), ".jpg", directory);
    }

    private Uri saveRotatedImage(Uri sourceUri, int rotationDegrees) {
        int normalizedRotation = ((rotationDegrees % 360) + 360) % 360;
        if (normalizedRotation == 0) {
            return sourceUri;
        }

        Bitmap source = decodeBitmapForCorrection(sourceUri);
        if (source == null) {
            return null;
        }

        Bitmap rotated = null;
        try {
            Matrix matrix = new Matrix();
            matrix.postRotate(normalizedRotation);
            rotated = Bitmap.createBitmap(source, 0, 0, source.getWidth(), source.getHeight(), matrix, true);
            File file = createCorrectedImageFile();
            try (FileOutputStream output = new FileOutputStream(file)) {
                rotated.compress(Bitmap.CompressFormat.JPEG, 92, output);
            }
            return FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
        } catch (Exception ignored) {
            return null;
        } finally {
            if (!source.isRecycled()) {
                source.recycle();
            }
            if (rotated != null && rotated != source && !rotated.isRecycled()) {
                rotated.recycle();
            }
        }
    }

    private File createCorrectedImageFile() throws IOException {
        File directory = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        if (directory == null) {
            directory = getFilesDir();
        }
        if (!directory.exists()) {
            directory.mkdirs();
        }
        return File.createTempFile("corrected_" + System.currentTimeMillis(), ".jpg", directory);
    }

    private Bitmap decodeBitmapForCorrection(Uri uri) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            if (input == null) {
                return null;
            }
            BitmapFactory.decodeStream(input, null, bounds);
        } catch (Exception ignored) {
            return null;
        }

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return null;
        }

        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = correctionSampleSize(bounds.outWidth, bounds.outHeight);
        options.inPreferredConfig = Bitmap.Config.ARGB_8888;
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            if (input == null) {
                return null;
            }
            return BitmapFactory.decodeStream(input, null, options);
        } catch (Exception ignored) {
            return null;
        }
    }

    private int correctionSampleSize(int width, int height) {
        int sampleSize = 1;
        int largestSide = Math.max(width, height);
        while (largestSide / sampleSize > 2400) {
            sampleSize *= 2;
        }
        return sampleSize;
    }

    private void recognizeImage(String title, Uri uri) {
        previewImageUri = uri.toString();
        recognizing = true;
        statusMessage = "正在分析图片";
        activeTab = 0;
        render();

        ocrEngine.recognize(this, uri, new MlKitOcrEngine.Callback() {
            @Override
            public void onSuccess(String text) {
                onSuccess(text, 0);
            }

            @Override
            public void onSuccess(String text, int rotationDegrees) {
                new Thread(() -> {
                    String normalized = text == null ? "" : text.trim();
                    Uri recordUri = uri;
                    if (rotationDegrees != 0) {
                        Uri correctedUri = saveRotatedImage(uri, rotationDegrees);
                        if (correctedUri != null) {
                            recordUri = correctedUri;
                        }
                    }
                    Uri finalRecordUri = recordUri;
                    runOnUiThread(() -> finishRecognition(title, finalRecordUri, normalized, rotationDegrees));
                }).start();
            }

            @Override
            public void onError(Exception exception) {
                runOnUiThread(() -> {
                    recognizing = false;
                    statusMessage = "识别失败，请换一张更清晰的图片或稍后重试。";
                    render();
                });
            }
        });
    }

    private void finishRecognition(String title, Uri imageUri, String normalized, int rotationDegrees) {
        recognizing = false;
        createRecord(title, imageUri.toString(), normalized);
        previewImageUri = "";
        if (normalized.isEmpty()) {
            statusMessage = "未识别到文字，请换一张更清晰的图片。";
        } else if (rotationDegrees == 0) {
            statusMessage = "已整理出 " + currentRecord.wordLemmas.size() + " 个重点词";
        } else {
            statusMessage = "已校正方向，整理出 " + currentRecord.wordLemmas.size() + " 个重点词";
        }
        render();
    }

    private void createRecord(String title, String imageUri, String text) {
        showOcrText = false;
        List<String> lemmas = LocalVocabulary.extractLemmas(text, store);
        ImageRecord record = new ImageRecord(
                String.valueOf(System.currentTimeMillis()),
                title,
                imageUri,
                text,
                System.currentTimeMillis(),
                lemmas
        );
        currentRecord = record;
        selectFirstWord(record);
        store.addOrUpdate(record);
    }

    private void analyzeEditorText(String text) {
        String normalized = text == null ? "" : text.trim();
        if (normalized.isEmpty()) {
            Toast.makeText(this, "先输入英文文本", Toast.LENGTH_SHORT).show();
            return;
        }
        boolean createsTextRecord = currentRecord == null;
        if (currentRecord == null) {
            currentRecord = new ImageRecord(
                    String.valueOf(System.currentTimeMillis()),
                    "文本记录",
                    "",
                    normalized,
                    System.currentTimeMillis(),
                    new ArrayList<>()
            );
        }
        currentRecord.ocrText = normalized;
        currentRecord.wordLemmas = LocalVocabulary.extractLemmas(normalized, store);
        store.addOrUpdate(currentRecord);
        if (createsTextRecord) {
            previewImageUri = "";
        }
        selectFirstWord(currentRecord);
        showOcrText = false;
        statusMessage = "已整理出 " + currentRecord.wordLemmas.size() + " 个重点词";
        render();
    }

    private void selectFirstWord(ImageRecord record) {
        selectedWord = null;
        if (record == null || record.wordLemmas == null || record.wordLemmas.isEmpty()) {
            return;
        }
        selectedWord = LocalVocabulary.get(record.wordLemmas.get(0), store);
    }

    private Map<String, Integer> aggregateWordCounts() {
        LinkedHashMap<String, Integer> counts = new LinkedHashMap<>();
        for (ImageRecord record : store.loadRecords()) {
            for (String lemma : record.wordLemmas) {
                counts.put(lemma, counts.containsKey(lemma) ? counts.get(lemma) + 1 : 1);
            }
        }
        Set<String> favorites = store.loadFavorites();
        for (String favorite : favorites) {
            if (!counts.containsKey(favorite)) {
                counts.put(favorite, 0);
            }
        }
        return counts;
    }

    private boolean matchesFilter(WordEntry entry) {
        if ("收藏".equals(wordFilter)) {
            return store.isFavorite(entry.word);
        }
        if ("全部".equals(wordFilter)) {
            return true;
        }
        return entry.hasCategory(wordFilter);
    }

    private String latestSourceFor(String lemma) {
        for (ImageRecord record : store.loadRecords()) {
            if (record.wordLemmas.contains(lemma)) {
                return record.title;
            }
        }
        return "";
    }

    private String compactWordSummary(List<String> lemmas) {
        if (lemmas == null || lemmas.isEmpty()) {
            return "0 个重点词";
        }
        return lemmas.size() + " 个重点词";
    }

    private int pendingCandidateCount(List<String> lemmas) {
        return LocalVocabulary.countCategory(lemmas, LocalVocabulary.reviewCategory(), store);
    }

    private String wordList(List<String> lemmas) {
        StringBuilder builder = new StringBuilder();
        int count = Math.min(lemmas.size(), 6);
        for (int i = 0; i < count; i++) {
            if (i > 0) {
                builder.append(" / ");
            }
            builder.append(lemmas.get(i));
        }
        if (lemmas.size() > count) {
            builder.append(" ...");
        }
        return builder.toString();
    }

    private void speak(String word) {
        if (!ttsReady) {
            Toast.makeText(this, "TTS 还未就绪", Toast.LENGTH_SHORT).show();
            return;
        }
        textToSpeech.speak(word, TextToSpeech.QUEUE_FLUSH, null, "word-" + word);
    }

    private String formatTime(long time) {
        return new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(new Date(time));
    }

    private GradientDrawable round(int color, int radiusDp, int strokeColor) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        if (strokeColor != Color.TRANSPARENT) {
            drawable.setStroke(dp(1), strokeColor);
        }
        return drawable;
    }

    private LinearLayout.LayoutParams weighted() {
        return new LinearLayout.LayoutParams(0, wrapContent(), 1);
    }

    private LinearLayout.LayoutParams weightedWithEndMargin() {
        LinearLayout.LayoutParams params = weighted();
        params.rightMargin = dp(8);
        return params;
    }

    private LinearLayout.LayoutParams fixedWidth(int dp) {
        return new LinearLayout.LayoutParams(dp(dp), wrapContent());
    }

    private LinearLayout.LayoutParams topMargin(int value) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(matchParentWidth(), wrapContent());
        params.topMargin = dp(value);
        return params;
    }

    private ViewGroup.LayoutParams matchParent() {
        return new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    private FrameLayout.LayoutParams matchParentFrame() {
        return new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    private int matchParentWidth() {
        return ViewGroup.LayoutParams.MATCH_PARENT;
    }

    private int wrapContent() {
        return ViewGroup.LayoutParams.WRAP_CONTENT;
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private int getStatusBarHeight() {
        int resourceId = getResources().getIdentifier("status_bar_height", "dimen", "android");
        if (resourceId > 0) {
            return getResources().getDimensionPixelSize(resourceId);
        }
        return 0;
    }
}
