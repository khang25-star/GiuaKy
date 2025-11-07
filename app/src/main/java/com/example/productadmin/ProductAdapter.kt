package com.example.productadmin

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView // THÊM MỚI
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide // THÊM MỚI

class ProductAdapter(
    private val productList: MutableList<Product>,
    private val onEditClick: (Product) -> Unit,
    private val onDeleteClick: (String) -> Unit
) : RecyclerView.Adapter<ProductAdapter.ProductViewHolder>() {

    // Lớp ViewHolder để giữ các view của mỗi item
    class ProductViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val ivProductImage: ImageView = itemView.findViewById(R.id.ivProductImage) // Phải có
        val tvProductName: TextView = itemView.findViewById(R.id.tvProductName)
        val tvProductType: TextView = itemView.findViewById(R.id.tvProductType)
        val tvProductPrice: TextView = itemView.findViewById(R.id.tvProductPrice)
        val btnEdit: ImageButton = itemView.findViewById(R.id.btnEdit)
        val btnDelete: ImageButton = itemView.findViewById(R.id.btnDelete)
    }

    // Tạo ViewHolder mới (khi RecyclerView cần)
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProductViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_product, parent, false)
        return ProductViewHolder(view)
    }

    // Lấy số lượng item
    override fun getItemCount(): Int = productList.size

    // Gắn dữ liệu (từ productList) vào các view trong ViewHolder
    override fun onBindViewHolder(holder: ProductViewHolder, position: Int) {
        val product = productList[position]

        // Đảm bảo gán đúng text cho đúng TextView
        holder.tvProductName.text = "Tên sp: ${product.name}"
        holder.tvProductType.text = "Loại sp: ${product.type}"
        holder.tvProductPrice.text = "Giá sp: ${product.price}"

        // Xử lý sự kiện click cho nút Sửa
        holder.btnEdit.setOnClickListener {
            onEditClick(product)
        }

        // Xử lý sự kiện click cho nút Xóa
        holder.btnDelete.setOnClickListener {
            onDeleteClick(product.id) // Chỉ cần truyền ID để xóa
        }


        Glide.with(holder.itemView.context)
            .load(product.imageUrl) // Tải URL từ product
            .placeholder(android.R.drawable.ic_menu_gallery) // Ảnh khi đang tải
            .error(android.R.drawable.ic_menu_report_image) // Ảnh khi lỗi
            .into(holder.ivProductImage) // Đặt vào ImageView
    }

    // Hàm tiện ích để cập nhật dữ liệu cho adapter
    fun updateData(newProducts: List<Product>) {
        productList.clear()
        productList.addAll(newProducts)
        notifyDataSetChanged() // Thông báo cho RecyclerView vẽ lại
    }
}