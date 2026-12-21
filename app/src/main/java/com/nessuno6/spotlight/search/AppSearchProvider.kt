package com.nessuno6.spotlight.search

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import java.util.Locale

data class CachedApp(
    val label: String,
    val lowerLabel: String,
    val packageName: String,
    val activityName: String,
    val icon: Drawable?,
)

class AppSearchProvider(private val context: Context) {

    @Volatile
    private var cache: List<CachedApp> = emptyList()

    fun refreshCache() {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val activities = pm.queryIntentActivities(mainIntent, 0)
        cache = activities.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            val cls = info.activityInfo?.name ?: return@mapNotNull null
            if (pkg == context.packageName) return@mapNotNull null
            val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
            val icon = runCatching { info.loadIcon(pm) }.getOrNull()
            CachedApp(
                label = label,
                lowerLabel = label.lowercase(Locale.getDefault()),
                packageName = pkg,
                activityName = cls,
                icon = icon,
            )
        }.sortedBy { it.lowerLabel }
    }

    fun search(query: String, limit: Int = 6): List<SpotlightResult.App> {
        if (cache.isEmpty()) refreshCache()
        val q = query.trim().lowercase(Locale.getDefault())
        if (q.isEmpty()) {
            return cache.take(limit).mapIndexed { index, app ->
                SpotlightResult.App(
                    id = "app:${app.packageName}/${app.activityName}",
                    title = app.label,
                    subtitle = "Application",
                    packageName = app.packageName,
                    activityName = app.activityName,
                    icon = app.icon,
                    score = 500 - index,
                )
            }
        }

        return cache.mapNotNull { app ->
            val score = fuzzyScore(q, app.lowerLabel, app.packageName.lowercase(Locale.US))
            if (score <= 0) return@mapNotNull null
            SpotlightResult.App(
                id = "app:${app.packageName}/${app.activityName}",
                title = app.label,
                subtitle = "Application",
                packageName = app.packageName,
                activityName = app.activityName,
                icon = app.icon,
                score = score,
            )
        }.sortedByDescending { it.score }.take(limit)
    }

    fun launch(app: SpotlightResult.App): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                setClassName(app.packageName, app.activityName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    companion object {
        fun fuzzyScore(query: String, target: String, fallbackTarget: String = ""): Int {
            if (target == query) return 850
            if (target.startsWith(query)) return 780 - (target.length - query.length).coerceAtMost(50)
            val wordIndex = target.indexOf(" $query")
            if (wordIndex >= 0) return 720 - wordIndex
            val containsIndex = target.indexOf(query)
            if (containsIndex >= 0) return 650 - containsIndex
            if (fallbackTarget.isNotEmpty() && fallbackTarget.contains(query)) return 520

            // Subsequence fuzzy match (e.g. "yt" -> "YouTube")
            var qi = 0
            var consecutive = 0
            var bonus = 0
            for (i in target.indices) {
                if (qi < query.length && target[i] == query[qi]) {
                    if (i == 0 || target[i - 1] == ' ') bonus += 15
                    consecutive++
                    bonus += consecutive * 4
                    qi++
                } else {
                    consecutive = 0
                }
            }
            return if (qi == query.length) 400 + bonus else 0
        }
    }
}
