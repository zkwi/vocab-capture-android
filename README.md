# 生词捕捉

把现实中的英文材料变成可复习词汇的 Android App。拍照或从相册导入图片后，应用会完成 OCR、图片方向校正、英文分词、重点词提取、历史记录保存和词汇复习。

## 截图

| 扫描结果 | 词汇复习 |
| --- | --- |
| ![扫描结果](docs/screenshots/scan.png) | ![词汇复习](docs/screenshots/words.png) |

| 识别记录 | 分类设置 |
| --- | --- |
| ![识别记录](docs/screenshots/records.png) | ![分类设置](docs/screenshots/settings.png) |

## 功能

- 拍照识别和相册导入
- ML Kit 英文 OCR
- 自动尝试 0/90/180/270 度方向校正
- CET4、CET6、IELTS、TOEFL 重点词提取
- 自定义词表
- 历史识别记录
- 待确认词、收藏、发音和本地复习

## 构建

环境：

- Android Studio 或 JDK 17
- Android SDK 36

命令：

```powershell
.\gradlew.bat :app:assembleDebug
```

生成的 APK 位于：

```text
app/build/outputs/apk/debug/app-debug.apk
```

## 说明

这是一个个人项目，优先保证主流程清晰、代码轻量、易于继续迭代。当前数据全部保存在本地，不包含账号系统和云同步。

词库来源和精简规则见 [docs/vocabulary-sources.md](docs/vocabulary-sources.md)。

## License

MIT
