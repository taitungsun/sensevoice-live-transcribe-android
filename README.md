# 即時字幕（Android）

把老師說的話即時變成螢幕上的文字，給需要搭配文字理解課堂內容的學生使用。SPEDKIT 特教工具箱的輔助工具，也有 [Windows 版](https://github.com/taitungsun/sensevoice-live-transcribe)。

目前是試用版，還沒有在課堂上測試過。

- **離線使用**：第一次下載語音模型後，就不再需要網路
- **字大又清楚**：可以調整大小，切換黑底或白底
- **繁體字，有標點**：一邊說一邊顯示
- **麥克風提醒**：沒有聲音時會出現紅色提示
- **不留紀錄**：不會錄音，字幕也不會存檔，關閉程式後就會消失

## 需要的設備

- Android 8.0 以上，64 位元（arm64）的手機或平板
- 約 300 MB 的儲存空間，建議 4 GB 以上的記憶體
- 第一次使用時需要網路，下載約 240 MB 的語音模型，建議使用 Wi-Fi
- 麥克風離說話的人越近越準，建議用領夾式麥克風

## 第一次使用

安裝檔約 11 MB。第一次開啟時，照著畫面完成五個步驟：

1. 閱讀使用說明
2. 下載語音模型（中斷後可以繼續，不用重來）
3. 選擇麥克風
4. 調整字的大小和顏色
5. 試說一句話

使用 BOOX 時，如果點了圖示沒有反應，請到「應用」→ ❄ →「凍結設置」，關閉「即時字幕」的凍結。

## 使用說明

- **為誰設計**：需要搭配文字以理解課堂內容的學生，例如聽覺障礙、學習障礙學生。
- **支援語言**：以中文為主，可夾雜簡單的英文單字。目前不支援臺語、客語和原住民族語。
- **環境設定**：請先讓任課教師知情並同意使用即時字幕。建議教師配戴無線領夾式麥克風，讓收音更清楚。
- **預期成效**：即時字幕只是一種視覺協助。請不要用來取代助聽器、電子耳、手語翻譯和聽打服務。
- **隱私宣告**：聲音只在這台裝置上處理，不會上傳，也不會留下錄音。只有第一次下載語音模型時需要網路。字幕不會存檔，關閉程式後就會消失。
- **技術說明**：採用離線語音處理系統 SenseVoice，因此文字可能會有錯誤。
- 設定完成後，程式一打開就會開始聽，離開程式時麥克風會自動關閉。

## 意見回饋

Mastodon：[@izensun](https://mastodon.social/@izensun)

## 開發

建置方式請見 [DEVELOP.md](DEVELOP.md)。

## 授權

本程式採用 [MIT 授權](LICENSE)：可以自由使用、修改和分享，請保留作者資訊。程式依現狀提供，不負擔保責任。

以下元件不屬於 MIT 授權的範圍：

- **SenseVoice Small** 語音模型：作者為 [FunAudioLLM](https://github.com/FunAudioLLM/SenseVoice)（阿里巴巴集團），依 [FunASR 模型授權協議](https://github.com/modelscope/FunASR/blob/main/MODEL_LICENSE)使用。
- [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx)（Apache 2.0）、[ONNX Runtime](https://github.com/microsoft/onnxruntime)（MIT）、[Silero VAD](https://github.com/snakers4/silero-vad)（MIT）
- [OpenCC](https://github.com/BYVoid/OpenCC) 簡繁轉換字典（Apache 2.0）
- 圖示中的「字」取自 Noto Sans TC（SIL OFL 1.1）
- SPEDKIT 標誌
