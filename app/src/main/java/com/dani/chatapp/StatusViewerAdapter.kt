package com.dani.chatapp

import android.graphics.BitmapFactory
import android.util.Base64
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import coil.load
import java.io.File

class StatusViewerAdapter(
    private val statuses: List<Status>,
    private val myEmail: String,
    private val onDeleteClick: (Status) -> Unit,
    private val onBackClick: () -> Unit
) : RecyclerView.Adapter<StatusViewerAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivStatus: ImageView = view.findViewById(R.id.ivStatusFull)
        val tvCaption: TextView = view.findViewById(R.id.tvStatusCaption)
        val tvAuthor: TextView = view.findViewById(R.id.tvStatusAuthor)
        val tvTime: TextView = view.findViewById(R.id.tvStatusTime) // Tambahkan ini
        val btnBack: View = view.findViewById(R.id.btnBackStatus)
        val btnDelete: View = view.findViewById(R.id.btnDeleteStatus)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.activity_view_status, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val status = statuses[position]
        holder.tvAuthor.text = status.username
        holder.tvTime.text = TimeAgo.getTimeAgo(status.timestamp) // Gunakan logika waktu sinkron
        holder.tvCaption.text = status.caption
        holder.tvCaption.visibility = if (status.caption.isEmpty()) View.GONE else View.VISIBLE

        holder.btnBack.setOnClickListener { onBackClick() }

        if (status.userEmail.lowercase() == myEmail.lowercase()) {
            holder.btnDelete.visibility = View.VISIBLE
            holder.btnDelete.setOnClickListener { onDeleteClick(status) }
        } else {
            holder.btnDelete.visibility = View.GONE
        }

        try {
            if (status.mediaUrl.startsWith("http")) {
                holder.ivStatus.load(status.mediaUrl)
            } else if (status.mediaUrl.startsWith("/")) {
                holder.ivStatus.load(File(status.mediaUrl))
            } else {
                val decodedString = Base64.decode(status.mediaUrl, Base64.DEFAULT)
                val bitmap = BitmapFactory.decodeByteArray(decodedString, 0, decodedString.size)
                holder.ivStatus.setImageBitmap(bitmap)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun getItemCount(): Int = statuses.size
}
