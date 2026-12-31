# SPEDKIT 即時字幕（Android）

**SenseVoice Live Transcribe for Android**

[![Version](https://img.shields.io/github/v/release/taitungsun/sensevoice-live-transcribe-android?label=version&color=blue)](../../releases/latest)
[![License: MIT](https://img.shields.io/badge/License-MIT-lightgrey)](LICENSE)
[![Platform](https://img.shields.io/badge/Platform-Android%208.0%2B-blue)](#需要的設備)
[![Ko-fi](https://img.shields.io/badge/Support-Ko--fi-FF5E5B?logo=ko-fi)](https://ko-fi.com/izensun)

把老師說的話即時變成螢幕上的文字，給需要搭配文字理解課堂內容的學生使用。SPEDKIT 特教工具箱的輔助工具。

目前是試用版，還沒有在課堂上測試過。

| 開啟畫面 | 上課時的字幕畫面 |
|---|---|
| ![開啟畫面](docs/start.png) | ![上課時的字幕畫面](docs/captions-dark.png) |

- **離線使用**：第一次下載語音模型後，就不再需要網路
- **字大又清楚**：可以調整大小，切換黑底或白底
- **繁體字，有標點**：一邊說一邊顯示
- **麥克風提醒**：沒有聲音時會出現紅色提示
- **不留紀錄**：不會錄音，字幕也不會存檔，關閉程式後就會消失

---

## 選擇版本

| | [Windows 版](https://github.com/taitungsun/sensevoice-live-transcribe) | **Android 版**（本頁） |
|---|---|---|
| 適合的設備 | Windows 10 或 11 電腦 | Android 8.0 以上的手機或平板 |
| 下載 | [下載 Windows 版](https://github.com/taitungsun/sensevoice-live-transcribe/releases/latest) | [下載 Android 版](https://github.com/taitungsun/sensevoice-live-transcribe-android/releases/latest) |
| 網路 | 下載後不需要網路 | 第一次開啟時下載語音模型，之後不需要網路 |
| 字幕存檔 | 可以存成文字檔 | 不存檔 |
| 自訂詞庫 | 有 | 沒有 |

---

## 需要的設備

- Android 8.0 以上，64 位元（arm64）的手機或平板
- 約 300 MB 的儲存空間，建議 4 GB 以上的記憶體
- 第一次使用時需要網路，下載約 240 MB 的語音模型，建議使用 Wi-Fi
- 麥克風離說話的人越近越準，建議用領夾式麥克風

---

## 安裝

安裝檔約 11 MB，可以選一種方式安裝。

**直接下載**

1. 用手機或平板開啟[下載頁](https://github.com/taitungsun/sensevoice-live-transcribe-android/releases/latest)，點選 `.apk` 檔案。
2. 開啟下載的檔案。系統詢問時，允許安裝這個來源的程式，再按「安裝」。

**使用 Obtainium（方便日後更新）**

1. 先安裝 [Obtainium](https://github.com/ImranR98/Obtainium)。
2. 在 Obtainium 新增應用程式，貼上網址 `https://github.com/taitungsun/sensevoice-live-transcribe-android`，再按「＋」。
3. 按「安裝」。

---

## 第一次使用

第一次開啟時，照著畫面完成五個步驟：

1. 閱讀使用說明
2. 下載語音模型（中斷後可以繼續，不用重來）
3. 選擇麥克風
4. 調整字的大小和顏色
5. 試說一句話

| 選擇麥克風 | 調整字的大小和顏色 |
|---|---|
| ![選擇麥克風](docs/setup-microphone.png) | ![調整字的大小和顏色](docs/setup-text.png) |

使用 BOOX 時，如果點了圖示沒有反應，請到「應用」→ ❄ →「凍結設置」，關閉「即時字幕」的凍結。

---

## 使用說明

- **為誰設計**：需要搭配文字以理解課堂內容的學生，例如聽覺障礙、學習障礙學生。
- **支援語言**：以中文為主，可夾雜簡單的英文單字。目前不支援臺語、客語和原住民族語。
- **環境設定**：請先讓任課教師知情並同意使用即時字幕。建議教師配戴無線領夾式麥克風，讓收音更清楚。
- **預期成效**：即時字幕只是一種視覺協助。請不要用來取代助聽器、電子耳、手語翻譯和聽打服務。
- **隱私宣告**：聲音只在這台裝置上處理，不會上傳，也不會留下錄音。只有第一次下載語音模型時需要網路。字幕不會存檔，關閉程式後就會消失。
- **技術說明**：採用離線語音處理系統 SenseVoice，因此文字可能會有錯誤。
- 設定完成後，程式一打開就會開始聽，離開程式時麥克風會自動關閉。

---

## 更新

下載新版安裝檔直接安裝，或在 Obtainium 按「更新」。不用先移除舊版，設定和語音模型會保留。

---

## 移除

長按圖示，選擇解除安裝。設定和語音模型會一起刪除。

---

## 系列作品

即時字幕屬於 **SPEDKIT 特教工具箱**，同系列還有：

- [SEAM 特殊教育行政管理系統](https://github.com/taitungsun/seam)
- [IST 間接服務紀錄系統](https://github.com/taitungsun/indirect-service-tracker)
- [SEIA 特殊教育鑑定評估系統](https://github.com/taitungsun/seia)

---

## 開發

建置方式請見 [DEVELOP.md](DEVELOP.md)。

---

## 版本資訊

各版本的更新內容請見 [Releases](../../releases)。

---

## 授權

本程式採用 [MIT 授權](LICENSE)：可以自由使用、修改和分享，請保留作者資訊。程式依現狀提供，不負擔保責任。

以下元件不屬於 MIT 授權的範圍：

- **SenseVoice Small** 語音模型：作者為 [FunAudioLLM](https://github.com/FunAudioLLM/SenseVoice)（阿里巴巴集團），依 [FunASR 模型授權協議](https://github.com/modelscope/FunASR/blob/main/MODEL_LICENSE)使用。
- [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx)（Apache 2.0）、[ONNX Runtime](https://github.com/microsoft/onnxruntime)（MIT）、[Silero VAD](https://github.com/snakers4/silero-vad)（MIT）
- [OpenCC](https://github.com/BYVoid/OpenCC) 簡繁轉換字典（Apache 2.0）
- 圖示中的「字」取自 Noto Sans TC（SIL OFL 1.1）
- SPEDKIT 標誌

---

## 支持開發

如果這個工具對您有幫助，歡迎透過 Ko-fi 請我喝杯咖啡

[![ko-fi](https://ko-fi.com/img/githubbutton_sm.svg)](https://ko-fi.com/izensun)

---

## 作者

Designed by [@izensun](https://mastodon.social/@izensun)，歡迎到 Mastodon 提供意見<br>
Built with [Claude](https://claude.ai) (Anthropic)
