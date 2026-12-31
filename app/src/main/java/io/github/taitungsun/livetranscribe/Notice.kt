package io.github.taitungsun.livetranscribe

/** The usage guide: the author's text from the PC version, adjusted where the PC, saving or the network was mentioned. */
object Notice {
    const val TITLE = "使用說明"
    const val SHORT = "字幕由程式自動產生，可能會聽錯，重要事情請再與老師確認。"
    val FULL = listOf(
        "為誰設計" to "需要搭配文字以理解課堂內容的學生，例如聽覺障礙、學習障礙學生。",
        "支援語言" to "以中文為主，可夾雜簡單的英文單字。目前不支援臺語、客語和原住民族語。",
        "環境設定" to "請先讓任課教師知情並同意使用即時字幕。建議教師配戴無線領夾式麥克風，讓收音更清楚。",
        "預期成效" to "即時字幕只是一種視覺協助。請不要用來取代助聽器、電子耳、手語翻譯和聽打服務。",
        "隱私宣告" to "聲音只在這台裝置上處理，不會上傳，也不會留下錄音。只有第一次下載語音模型時需要網路。字幕不會存檔，關閉程式後就會消失。",
        "技術說明" to "採用離線語音處理系統 SenseVoice，因此文字可能會有錯誤。",
    )
    const val CONTACT = "@izensun"
    const val CONTACT_URL = "https://mastodon.social/@izensun"
}
