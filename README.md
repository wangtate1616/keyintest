# 中文打字練習

使用 Java Swing 與 JDK 25 的 Windows 桌面打字練習程式。

## 建置與執行

請先安裝 JDK 25，並確認 `java`、`javac` 與 `jar` 已加入 `PATH`。

- 建置：執行 `build.bat`
- 執行：執行 `run.bat`
- JAR 輸出：`build\keintest.jar`

字庫 `moe_common_4808_frequency.csv` 會在建置時封裝進 JAR。難度選項顯示為「簡單」、「普通」、「困難」，預設為「簡單」，分別使用 1500、2500 個常用字與完整 4808 字庫。
