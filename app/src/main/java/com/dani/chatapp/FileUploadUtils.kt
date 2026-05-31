package com.dani.chatapp

import android.content.Context
import android.net.Uri
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

object FileUploadUtils {
    private val client = OkHttpClient()

    fun uploadFile(
        context: Context,
        serverIp: String,
        fileUri: Uri,
        onProgress: (Int) -> Unit = {},
        callback: (String?) -> Unit
    ) {
        val file = uriToFile(context, fileUri) ?: return callback(null)

        val requestBody = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("file", file.name, ProgressRequestBody(file, "image/*".toMediaTypeOrNull(), onProgress))
            .build()

        val request = Request.Builder()
            .url("http://$serverIp:8080/upload")
            .post(requestBody)
            .build()

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                callback(null)
            }

            override fun onResponse(call: Call, response: Response) {
                if (response.isSuccessful) {
                    val body = response.body?.string()
                    val url = JSONObject(body ?: "{}").optString("url")
                    callback(if (url.isNotEmpty()) url else null)
                } else {
                    callback(null)
                }
            }
        })
    }

    private fun uriToFile(context: Context, uri: Uri): File? {
        val inputStream = context.contentResolver.openInputStream(uri) ?: return null
        val file = File(context.cacheDir, "upload_${System.currentTimeMillis()}.jpg")
        val outputStream = FileOutputStream(file)
        inputStream.use { input ->
            outputStream.use { output ->
                input.copyTo(output)
            }
        }
        return file
    }

    class ProgressRequestBody(
        private val file: File,
        private val contentType: MediaType?,
        private val onProgress: (Int) -> Unit
    ) : RequestBody() {
        override fun contentType() = contentType
        override fun contentLength() = file.length()

        override fun writeTo(sink: okio.BufferedSink) {
            val fileLength = file.length()
            val buffer = ByteArray(2048)
            val inputStream = file.inputStream()
            var uploaded = 0L

            inputStream.use { input ->
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    sink.write(buffer, 0, read)
                    uploaded += read
                    onProgress(((uploaded.toFloat() / fileLength) * 100).toInt())
                }
            }
        }
    }
}
