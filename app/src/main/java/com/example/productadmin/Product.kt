package com.example.productadmin

data class Product(
    var id: String = "",
    val name: String = "",
    val type: String = "",
    val price: Double = 0.0,
    val imageUrl: String = "" // THÊM MỚI: Trường để lưu link ảnh
) {
    // Cập nhật constructor rỗng
    constructor() : this("", "", "", 0.0, "")
}