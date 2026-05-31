package com.dani.chatapp

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import android.graphics.BitmapFactory
import android.util.Base64
import android.app.AlertDialog
import android.os.Handler
import android.os.Looper
import coil.load
import java.io.File

class StatusFragment : Fragment() {

    private lateinit var rvStatus: RecyclerView
    private lateinit var dbHelper: ChatDbHelper
    private lateinit var ivMyStatusProfile: ImageView
    private lateinit var layoutMyStatus: LinearLayout
    private lateinit var tvMyStatusSubtitle: android.widget.TextView
    private lateinit var statusAdapter: StatusAdapter
    
    private val refreshHandler = Handler(Looper.getMainLooper())
    private val refreshRunnable = object : Runnable {
        override fun run() {
            loadAllStatuses() 
            refreshHandler.postDelayed(this, 60 * 1000)
        }
    }

    private val statusReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: android.content.Intent?) {
            if (intent?.action == "com.dani.chatapp.STATUS_UPDATED") {
                loadAllStatuses()
            }
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.fragment_status, container, false)
        rvStatus = view.findViewById(R.id.rvStatus)
        ivMyStatusProfile = view.findViewById(R.id.ivMyStatusProfile)
        layoutMyStatus = view.findViewById(R.id.layoutMyStatus)
        tvMyStatusSubtitle = view.findViewById(R.id.tvMyStatusSubtitle)
        dbHelper = ChatDbHelper(requireContext())

        val sp = requireContext().getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE)
        val myEmail = sp.getString("logged_in_email", "") ?: ""

        statusAdapter = StatusAdapter(
            statusList = emptyList(),
            myEmail = myEmail,
            onClick = { status ->
                val intent = Intent(requireContext(), ViewStatusActivity::class.java)
                intent.putExtra("user_email", status.userEmail)
                startActivity(intent)
            },
            onLongClick = { status ->
                showDeleteDialog(status)
            }
        )
        rvStatus.adapter = statusAdapter
        rvStatus.layoutManager = LinearLayoutManager(context)
        
        loadMyProfile()
        loadAllStatuses()

        return view
    }

    private fun updateMyStatusUI(status: Status?) {
        if (!isAdded) return
        if (status != null) {
            tvMyStatusSubtitle.text = TimeAgo.getTimeAgo(status.timestamp)
            
            // Tampilkan thumbnail status di lingkaran profil
            val media = status.mediaUrl
            if (media.startsWith("http")) {
                ivMyStatusProfile.load(media)
            } else if (media.startsWith("/")) {
                ivMyStatusProfile.load(File(media))
            } else {
                try {
                    val decodedString = Base64.decode(media, Base64.DEFAULT)
                    val bitmap = BitmapFactory.decodeByteArray(decodedString, 0, decodedString.size)
                    ivMyStatusProfile.setImageBitmap(bitmap)
                } catch (e: Exception) {
                    loadMyProfile()
                }
            }

            layoutMyStatus.setOnClickListener {
                val intent = Intent(requireContext(), ViewStatusActivity::class.java)
                intent.putExtra("user_email", status.userEmail)
                startActivity(intent)
            }
        } else {
            tvMyStatusSubtitle.text = "Ketuk untuk menambahkan pembaruan status"
            loadMyProfile()
            layoutMyStatus.setOnClickListener {
                (activity as? HomeActivity)?.pickImageForStatus()
            }
        }
    }

    private fun showDeleteDialog(status: Status) {
        AlertDialog.Builder(requireContext())
            .setTitle("Hapus Status")
            .setMessage("Apakah Anda yakin ingin menghapus status ini?")
            .setPositiveButton("Hapus") { _, _ ->
                if (dbHelper.deleteStatus(status.id)) {
                    // Beritahu server agar status dihapus juga di HP teman
                    (activity as? HomeActivity)?.deleteStatusOnServer(status)
                    loadAllStatuses()
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun loadMyProfile() {
        val sp = requireContext().getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE)
        val myEmail = sp.getString("logged_in_email", "") ?: ""
        val user = dbHelper.getUserByEmail(myEmail)
        user?.profileImage?.let { img ->
            try {
                if (img.startsWith("/")) {
                    ivMyStatusProfile.setImageBitmap(BitmapFactory.decodeFile(img))
                } else {
                    val decodedString = Base64.decode(img, Base64.DEFAULT)
                    val bitmap = BitmapFactory.decodeByteArray(decodedString, 0, decodedString.size)
                    ivMyStatusProfile.setImageBitmap(bitmap)
                }
            } catch (e: Exception) {
                ivMyStatusProfile.setImageResource(R.drawable.bg_avatar_placeholder)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val filter = android.content.IntentFilter("com.dani.chatapp.STATUS_UPDATED")
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            requireContext().registerReceiver(statusReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            requireContext().registerReceiver(statusReceiver, filter)
        }
    }

    override fun onStop() {
        super.onStop()
        try {
            requireContext().unregisterReceiver(statusReceiver)
        } catch (e: Exception) {}
    }

    override fun onResume() {
        super.onResume()
        loadAllStatuses()
        refreshHandler.post(refreshRunnable)
    }

    override fun onPause() {
        super.onPause()
        refreshHandler.removeCallbacks(refreshRunnable)
    }

    fun loadAllStatuses() {
        if (!isAdded) return
        val sp = requireContext().getSharedPreferences("ChatAppPref", Context.MODE_PRIVATE)
        val myEmail = sp.getString("logged_in_email", "") ?: ""
        
        // Ambil semua status aktif
        val allStatuses = dbHelper.getAllActiveStatus(myEmail)
        
        // 1. Filter status SAYA (Header)
        val myStatuses = allStatuses.filter { it.userEmail.lowercase() == myEmail.lowercase() }
        val latestMyStatus = myStatuses.maxByOrNull { it.timestamp }
        updateMyStatusUI(latestMyStatus)

        // 2. Filter status TEMAN & GROUPING (Satu baris per orang)
        val friendsStatuses = allStatuses
            .filter { it.userEmail.lowercase() != myEmail.lowercase() }
            .groupBy { it.userEmail }
            .map { it.value.maxBy { s -> s.timestamp } }
            .sortedByDescending { it.timestamp }

        statusAdapter.updateData(friendsStatuses)
    }
}
