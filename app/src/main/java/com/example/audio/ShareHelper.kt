package com.example.audio

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.model.Track
import java.io.File

object ShareHelper {

    fun shareTrackAudio(context: Context, track: Track): Boolean {
        val parsedUri = runCatching { Uri.parse(track.uriString) }.getOrNull() ?: return false
        val shareUri: Uri = when (parsedUri.scheme) {
            "file" -> {
                val filePath = parsedUri.path ?: return false
                val file = File(filePath)
                if (!file.exists()) return false
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
            }
            "content" -> parsedUri
            else -> return false
        }

        val mimeType = context.contentResolver.getType(shareUri) ?: "audio/*"
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, shareUri)
            putExtra(Intent.EXTRA_SUBJECT, "${track.title} — ${track.artist}")
            putExtra(Intent.EXTRA_TEXT, "Listening to ${track.title} by ${track.artist} on Sonora")
            clipData = ClipData.newUri(context.contentResolver, track.title, shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val chooser = Intent.createChooser(sendIntent, "Share \"${track.title}\"").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return runCatching {
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }
}
