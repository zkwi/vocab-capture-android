# 词库来源

生成文件：`app/src/main/assets/built_in_vocabulary.tsv`。

当前内置词库共 7,707 个词，包含：

- CET4：5,698
- CET6：5,578
- IELTS：4,351
- TOEFL：4,600

精简规则：

- 只保留 CET4、CET6、IELTS、TOEFL 四类核心学习目标。
- 词条至少命中两个核心词库，或在原始数据中带有高频信号。
- 删除复数形、明显缩写、人名、短噪声词和不适合 OCR 学习场景的冷僻条目。
- GRE、考研、高考、中考、CEFR 等不再作为内置分类；需要时可通过自定义词表补充。

数据来源：

- NYIST-OS/WordList：CET4/CET6 拆分词表，MIT license。
- ECDICT：中文释义、音标、频率与考试标签，MIT license。

没有明确授权的第三方词库不直接内置到 APK。后续如需使用，可做成用户本地导入的自定义词表。
