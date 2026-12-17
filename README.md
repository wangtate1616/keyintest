# 中文打字練習

使用 Java Swing 與 JDK 25 的 Windows 桌面打字練習程式。

## 建置與執行

請先安裝 JDK 25，並確認 `java`、`javac` 與 `jar` 已加入 `PATH`。

- 建置：執行 `build.bat`
- 執行：執行 `run.bat`
- Windows 安裝包：執行 `package.bat`（需要 WiX 3 的 `candle.exe` 與 `light.exe` 在 `PATH` 中）
- JAR 輸出：`build\keintest.jar`

字庫 `moe_common_4808_frequency.csv` 會在建置時封裝進 JAR。難度選項顯示為「簡單」、「普通」、「困難」，預設為「簡單」，分別使用 1500、2500 個常用字與完整 4808 字庫。

安裝包會附帶 Java 執行環境，並以每台電腦安裝方式將程式、執行環境與資源安裝到 `C:\Program Files\中文打字練習`；安裝時需要系統管理員權限。
