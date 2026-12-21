package com.nessuno6.spotlight.search

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.ContextCompat
import java.util.Locale

class SystemIntelligenceProvider(private val context: Context) {

    fun isInstalled(): Boolean {
        return runCatching {
            context.packageManager.getPackageInfo(PACKAGE_NAME, 0)
            true
        }.getOrDefault(false)
    }

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, PERMISSION_ACCESS_INDEXED_FILES) == PackageManager.PERMISSION_GRANTED

    fun search(query: String, limit: Int = 8): List<SpotlightResult.IntelligenceItem> {
        val trimmed = query.trim()
        if (trimmed.length < 2 || !hasPermission() || !isInstalled()) return emptyList()

        val lower = trimmed.lowercase(Locale.US)
        val (cleanQuery, typeFilter) = when {
            lower.contains("photo") || lower.contains("picture") || lower.contains("image") -> {
                val stripped = trimmed.replace(Regex("""\b(photos?|pictures?|images?)\b""", RegexOption.IGNORE_CASE), "").trim()
                (stripped.ifEmpty { trimmed }) to "PHOTO"
            }
            lower.contains("video") || lower.contains("clip") -> {
                val stripped = trimmed.replace(Regex("""\b(videos?|clips?)\b""", RegexOption.IGNORE_CASE), "").trim()
                (stripped.ifEmpty { trimmed }) to "VIDEO"
            }
            else -> trimmed to null
        }

        val uriBuilder = Uri.parse("content://$AUTHORITY/search").buildUpon()
            .appendQueryParameter("q", cleanQuery)
            .appendQueryParameter("semantic", "true")
            .appendQueryParameter("limit", limit.toString())
        if (typeFilter != null) {
            uriBuilder.appendQueryParameter("type", typeFilter)
        }

        val results = mutableListOf<SpotlightResult.IntelligenceItem>()
        runCatching {
            context.contentResolver.query(uriBuilder.build(), null, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex("id")
                val typeIdx = cursor.getColumnIndex("type")
                val titleIdx = cursor.getColumnIndex("title")
                val subIdx = cursor.getColumnIndex("subtitle")
                val tagsIdx = cursor.getColumnIndex("tags")
                val uriIdx = cursor.getColumnIndex("uri")
                val mimeIdx = cursor.getColumnIndex("mime_type")
                val scoreIdx = cursor.getColumnIndex("score")
                val sourceIdx = cursor.getColumnIndex("match_source")

                while (cursor.moveToNext() && results.size < limit) {
                    val id = if (idIdx >= 0) cursor.getString(idIdx).orEmpty() else "${results.size}"
                    val type = if (typeIdx >= 0) cursor.getString(typeIdx).orEmpty() else "FILE"
                    val title = if (titleIdx >= 0) cursor.getString(titleIdx).orEmpty() else ""
                    val rawSub = if (subIdx >= 0) cursor.getString(subIdx).orEmpty() else ""
                    val tags = if (tagsIdx >= 0) cursor.getString(tagsIdx).orEmpty() else ""
                    val uriStr = if (uriIdx >= 0) cursor.getString(uriIdx).orEmpty() else ""
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty().ifBlank { "*/*" } else "*/*"
                    val rawScore = if (scoreIdx >= 0) cursor.getDouble(scoreIdx) else 0.5
                    val matchSource = if (sourceIdx >= 0) cursor.getString(sourceIdx).orEmpty() else ""

                    if (title.isBlank() && uriStr.isBlank()) continue
                    val subtitle = buildString {
                        append(type.lowercase(Locale.US).replaceFirstChar { it.uppercase() })
                        if (rawSub.isNotBlank()) append("  •  ").append(rawSub)
                        else if (tags.isNotBlank()) append("  •  ").append(tags.take(48))
                    }

                    results.add(
                        SpotlightResult.IntelligenceItem(
                            id = "si:$id",
                            title = title.ifBlank { "Indexed $type" },
                            subtitle = subtitle,
                            itemType = type,
                            uri = if (uriStr.isNotBlank()) Uri.parse(uriStr) else null,
                            mimeType = mime,
                            tags = tags,
                            matchSource = matchSource,
                            score = 760 + (rawScore * 100).toInt().coerceIn(0, 120),
                        ),
                    )
                }
            }
        }
        return results
    }

    fun open(item: SpotlightResult.IntelligenceItem): Boolean {
        val uri = item.uri ?: return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, item.mimeType)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    companion object {
        const val PACKAGE_NAME = "com.nessuno6.systemintelligence"
        const val AUTHORITY = "com.nessuno6.systemintelligence.provider"
        const val PERMISSION_ACCESS_INDEXED_FILES =
            "com.nessuno6.systemintelligence.permission.ACCESS_INDEXED_FILES"
    }
}
