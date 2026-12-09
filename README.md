# 家齊高中地圖路徑導覽

Android 校園路徑導覽程式，提供起點和終點選擇、最短路徑及跨樓層逐頁檢視。使用隨 App 打包的地圖資料，無需網路。

從 GitHub Release 下載 APK 至 Android 6.0 以上裝置安裝。地圖與距離由專案檔提供，應先確認實際位置；這不是已驗證的疏散指引。桌面地圖修改後需重新打包，手機端目前沒有匯入或編輯功能。

## Windows 建置

需要 Android SDK 的 `platforms/android-28`、`build-tools/28.0.3`，以及放在 `tools/jdk-*` 的 JDK 17。準備 `signing-key.jks` 並透過環境變數 `CAMPUSMAP_KEY_PASSWORD` 提供簽章密碼後，執行 `powershell -ExecutionPolicy Bypass -File build.ps1`。如果尚無金鑰，腳本會建立本機金鑰；金鑰與密碼不應提交至 GitHub，後續更新須使用相同金鑰。

圖資儲存在 `assets/map.json` 與各樓層 PNG；版本 1.0.0 使用 1F、2F 的校園草案。
