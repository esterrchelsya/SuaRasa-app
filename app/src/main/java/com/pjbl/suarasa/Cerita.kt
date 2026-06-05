package com.pjbl.suarasa


data class ContentItem(
    val type: String = "",
    val content: String = ""
)

data class Cerita(
    val id: String = "",
    val judul: String = "",
    val asal: String = "",
    val kategori: String = "",
    val gambarUrl: String = "",
    val isiCerita: List<ContentItem> = listOf(),
    val singkatCerita: String = "",
    val audioUrl: String = "",

    // Any agar fleksibel tipe Long atau Double dari Firestore
    val rating: Any = 0.0,
    val pembaca: Int = 0,
    val totalRating: Any = 0,
    val jumlahPenilai: Int = 0
) {
    constructor() : this("", "", "", "", "", listOf(), "", "", 0.0, 0, 0, 0)
}