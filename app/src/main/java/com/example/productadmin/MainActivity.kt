package com.example.productadmin

import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.cloudinary.android.MediaManager
import com.cloudinary.android.callback.ErrorInfo
import com.cloudinary.android.callback.UploadCallback
import com.example.productadmin.databinding.ActivityMainBinding
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ktx.firestore
import com.google.firebase.ktx.Firebase
import java.util.HashMap

class MainActivity : AppCompatActivity() {

    // Khai báo ViewBinding
    private lateinit var binding: ActivityMainBinding

    // Khai báo Firebase
    private lateinit var db: FirebaseFirestore

    // Khai báo Adapter và danh sách
    private lateinit var productAdapter: ProductAdapter
    private var productList = mutableListOf<Product>()

    // Biến tạm để lưu sản phẩm đang được Sửa
    private var currentEditingProduct: Product? = null

    // Biến tạm để lưu URI (đường dẫn) của ảnh đã chọn
    private var selectedImageUri: Uri? = null

    // Trình khởi chạy (launcher) để chọn ảnh
    private val selectImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            selectedImageUri = uri
            // Hiển thị tên file lên TextView
            val fileName = getFileName(uri)
            binding.tvImageSelector.text = fileName
            binding.tvImageSelector.setTypeface(null, Typeface.NORMAL)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Khởi tạo ViewBinding
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Khởi tạo Firebase
        db = Firebase.firestore

        // Khởi tạo Cloudinary
        initCloudinary()

        // Cài đặt RecyclerView
        setupRecyclerView()

        // Cài đặt sự kiện click cho các nút
        setClickListeners()

        // Đọc dữ liệu sản phẩm từ Firestore
        readProducts()
    }

    // KhởiTạo Cloudinary
    private fun initCloudinary() {
        // Cấu hình Cloudinary
        val config: MutableMap<String, String> = HashMap()

        config["cloud_name"] = "dahbb7i4d"

        MediaManager.init(this, config)
    }

    // Cài đặt RecyclerView
    private fun setupRecyclerView() {
        productAdapter = ProductAdapter(
            productList,
            onEditClick = { product ->

                binding.etProductName.setText(product.name)
                binding.etProductType.setText(product.type)
                binding.etProductPrice.setText(product.price.toString())

                // Lưu toàn bộ đối tượng Product
                currentEditingProduct = product
                binding.btnSaveProduct.text = "CẬP NHẬT SẢN PHẨM"

                // Hiển thị URL ảnh cũ lên TextView
                selectedImageUri = null // Xóa ảnh đã chọn trước đó
                if (product.imageUrl.isNotEmpty()) {

                    binding.tvImageSelector.text = product.imageUrl.substringAfterLast('/')
                    binding.tvImageSelector.setTypeface(null, Typeface.NORMAL)
                } else {
                    binding.tvImageSelector.text = "Chưa có ảnh, nhấp để chọn..."
                    binding.tvImageSelector.setTypeface(null, Typeface.ITALIC)
                }
            },
            onDeleteClick = { productId ->

                deleteProduct(productId)
            }
        )
        binding.recyclerViewProducts.adapter = productAdapter

        binding.recyclerViewProducts.layoutManager = LinearLayoutManager(this)
    }

    // Cài đặt sự kiện click cho nút Thêm/Cập nhật và TextView chọn ảnh
    private fun setClickListeners() {
        // Sự kiện cho TextView chọn ảnh
        binding.tvImageSelector.setOnClickListener {
            selectImageLauncher.launch("image/*") // Mở gallery để chọn ảnh
        }

        binding.btnSaveProduct.setOnClickListener {
            val name = binding.etProductName.text.toString().trim()
            val type = binding.etProductType.text.toString().trim()
            val priceStr = binding.etProductPrice.text.toString().trim()

            // Kiểm tra dữ liệu nhập
            if (name.isEmpty() || type.isEmpty() || priceStr.isEmpty()) {
                Toast.makeText(this, "Vui lòng nhập đủ thông tin", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val price = priceStr.toDoubleOrNull()
            if (price == null) {
                Toast.makeText(this, "Giá không hợp lệ", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Hiển thị thanh loading
            binding.progressBar.visibility = View.VISIBLE
            binding.btnSaveProduct.isEnabled = false


            saveProductToFirestore(name, type, price)
        }
    }


    private fun readProducts() {
        db.collection("products")
            .addSnapshotListener { snapshots, e ->
                // Xử lý lỗi
                if (e != null) {
                    Log.w("MainActivity", "Lỗi khi lắng nghe dữ liệu.", e)
                    Toast.makeText(this, "Lỗi đọc dữ liệu", Toast.LENGTH_SHORT).show()
                    return@addSnapshotListener
                }

                // Xử lý thành công
                if (snapshots != null) {
                    val newProducts = mutableListOf<Product>()
                    for (document in snapshots) {
                        try {
                            // Chuyển đổi tài liệu Firestore thành đối tượng Product
                            val product = document.toObject(Product::class.java)
                            // Gán ID của tài liệu vào đối tượng (rất quan trọng)
                            product.id = document.id
                            newProducts.add(product)
                        } catch (ex: Exception) {
                            Log.e("MainActivity", "Lỗi khi chuyển đổi đối tượng: ", ex)
                        }
                    }
                    // Cập nhật dữ liệu cho Adapter
                    productAdapter.updateData(newProducts)
                }
            }
    }

    // Hàm lưu (Thêm mới hoặc Cập nhật)
    private fun saveProductToFirestore(name: String, type: String, price: Double) {
        // KỊCH BẢN 1: CẬP NHẬT (Update)
        if (currentEditingProduct != null) {
            // Trường hợp 1a: Cập nhật VÀ chọn ảnh mới
            if (selectedImageUri != null) {
                uploadImageToCloudinary(selectedImageUri!!) { imageUrl ->
                    // Đã có ảnh mới, cập nhật URL
                    val updatedProduct = currentEditingProduct!!.copy(
                        name = name,
                        type = type,
                        price = price,
                        imageUrl = imageUrl // URL mới
                    )
                    updateProductInFirestore(updatedProduct)
                }
            }

            else {
                val updatedProduct = currentEditingProduct!!.copy(
                    name = name,
                    type = type,
                    price = price

                )
                updateProductInFirestore(updatedProduct)
            }
        }
        // KỊCH BẢN 2: THÊM MỚI (Add new)
        else {

            if (selectedImageUri != null) {
                uploadImageToCloudinary(selectedImageUri!!) { imageUrl ->


                    val newProductId = db.collection("products").document().id
                    val product = Product(newProductId, name, type, price, imageUrl)
                    addNewProductToFirestore(product)
                }
            }
            // Trường hợp 2b: Thêm mới NHƯNG không chọn ảnh
            else {
                val newProductId = db.collection("products").document().id
                val product = Product(newProductId, name, type, price, "") // imageUrl rỗng
                addNewProductToFirestore(product)
            }
        }
    }

    // Hàm tải ảnh lên Cloudinary
    private fun uploadImageToCloudinary(uri: Uri, onComplete: (String) -> Unit) {
        MediaManager.get().upload(uri)
            // !!! THAY THẾ "ml_default" BẰNG UPLOAD PRESET CỦA BẠN !!!
            .unsigned("ml_default")
            .callback(object : UploadCallback {
                override fun onStart(requestId: String?) {
                    binding.progressBar.visibility = View.VISIBLE
                }

                override fun onProgress(requestId: String?, bytes: Long, totalBytes: Long) {}

                override fun onSuccess(requestId: String?, resultData: MutableMap<Any?, Any?>?) {
                    // Tải lên thành công, lấy URL
                    val imageUrl = resultData?.get("secure_url") as? String ?: ""
                    onComplete(imageUrl) // Trả về URL
                }

                override fun onError(requestId: String?, error: ErrorInfo?) {
                    Log.e("MainActivity", "Lỗi tải ảnh: ${error?.description}")
                    Toast.makeText(baseContext, "Lỗi tải ảnh", Toast.LENGTH_SHORT).show()
                    binding.progressBar.visibility = View.GONE
                    binding.btnSaveProduct.isEnabled = true
                }

                override fun onReschedule(requestId: String?, error: ErrorInfo?) {}
            })
            .dispatch()
    }

    // Hàm con: Thêm mới sản phẩm
    private fun addNewProductToFirestore(product: Product) {
        db.collection("products").document(product.id).set(product)
            .addOnSuccessListener {
                Toast.makeText(this, "Thêm sản phẩm thành công", Toast.LENGTH_SHORT).show()
                resetForm() // Xóa trống form
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Lỗi: ${e.message}", Toast.LENGTH_SHORT).show()
                resetForm() // Vẫn reset dù lỗi
            }
    }


    private fun updateProductInFirestore(product: Product) {
        db.collection("products").document(product.id).set(product)
            .addOnSuccessListener {
                Toast.makeText(this, "Cập nhật thành công", Toast.LENGTH_SHORT).show()
                resetForm() // Xóa trống form
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Lỗi: ${e.message}", Toast.LENGTH_SHORT).show()
                resetForm() // Vẫn reset dù lỗi
            }
    }

    // Hàm xóa sản phẩm
    private fun deleteProduct(productId: String) {
        // (Chúng ta sẽ không xóa ảnh trên Cloudinary để giữ cho code đơn giản)
        db.collection("products").document(productId).delete()
            .addOnSuccessListener {
                Toast.makeText(this, "Xóa thành công", Toast.LENGTH_SHORT).show()
                // Giao diện sẽ tự cập nhật nhờ addSnapshotListener
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Lỗi khi xóa: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    // Xóa trống form và trả về trạng thái "Thêm mới"
    private fun resetForm() {
        binding.etProductName.text.clear()
        binding.etProductType.text.clear()
        binding.etProductPrice.text.clear()

        currentEditingProduct = null
        selectedImageUri = null

        // Reset TextView chọn ảnh
        binding.tvImageSelector.text = "" // Xóa text
        binding.tvImageSelector.hint = "Nhấp để chọn ảnh..." // Đặt lại hint
        binding.tvImageSelector.setTypeface(null, Typeface.ITALIC)

        binding.btnSaveProduct.text = "THÊM SẢN PHẨM"
        binding.progressBar.visibility = View.GONE // Ẩn loading
        binding.btnSaveProduct.isEnabled = true // Bật lại nút

        binding.etProductName.requestFocus() // Di chuyển con trỏ về ô đầu tiên
    }


    private fun getFileName(uri: Uri): String {
        var name = "unknown_file"

        val cursor = contentResolver.query(uri, null, null, null, null)
        cursor?.use {
            if (it.moveToFirst()) {
                val nameIndex = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1) {
                    name = it.getString(nameIndex)
                }
            }
        }

        if (name == "unknown_file") {
            name = uri.lastPathSegment ?: "unknown_file"
        }
        return name
    }
}