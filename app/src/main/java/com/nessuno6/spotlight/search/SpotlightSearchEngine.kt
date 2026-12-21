package com.nessuno6.spotlight.search

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.nessuno6.spotlight.data.SpotlightSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

class SpotlightSearchEngine(private val context: Context) {

    val appProvider = AppSearchProvider(context)
    val contactProvider = ContactSearchProvider(context)
    val fileProvider = FileSearchProvider(context)
    val systemProvider = SystemControlProvider(context)
    val actionProvider = ActionCommandProvider(context, contactProvider)
    val intelligenceProvider = SystemIntelligenceProvider(context)

    suspend fun warmUp() = withContext(Dispatchers.IO) {
        appProvider.refreshCache()
    }

    suspend fun search(query: String, settings: SpotlightSettings): List<SpotlightResult> = coroutineScope {
        val trimmed = query.trim()

        val calcDeferred = async(Dispatchers.Default) {
            if (!settings.searchCalculator || trimmed.isEmpty()) emptyList()
            else CalculatorEngine.evaluate(trimmed)?.let { out ->
                listOf(
                    SpotlightResult.Calculator(
                        id = "calc:$trimmed",
                        title = out.formattedResult,
                        subtitle = out.subtitle,
                        expression = trimmed,
                        copyValue = out.rawCopyValue,
                    ),
                )
            }.orEmpty()
        }

        val actionsDeferred = async(Dispatchers.IO) {
            if (trimmed.isEmpty()) emptyList()
            else actionProvider.search(trimmed)
        }

        val systemDeferred = async(Dispatchers.Default) {
            if (!settings.searchSystemControls) emptyList()
            else systemProvider.search(trimmed)
        }

        val appsDeferred = async(Dispatchers.IO) {
            if (!settings.searchApps) emptyList()
            else appProvider.search(trimmed, limit = if (trimmed.isEmpty()) 5 else 6)
        }

        val contactsDeferred = async(Dispatchers.IO) {
            if (!settings.searchContacts || trimmed.isEmpty()) emptyList()
            else contactProvider.search(trimmed, limit = 4)
        }

        val filesDeferred = async(Dispatchers.IO) {
            if (!settings.searchFiles || trimmed.isEmpty()) emptyList()
            else fileProvider.search(trimmed, limit = 4)
        }

        val intelligenceDeferred = async(Dispatchers.IO) {
            if (!settings.searchSystemIntelligence || trimmed.isEmpty()) emptyList()
            else intelligenceProvider.search(trimmed, limit = 6)
        }

        val merged = buildList {
            addAll(calcDeferred.await())
            addAll(actionsDeferred.await())
            addAll(systemDeferred.await())
            addAll(appsDeferred.await())
            addAll(intelligenceDeferred.await())
            addAll(contactsDeferred.await())
            addAll(filesDeferred.await())
            if (trimmed.isNotEmpty()) {
                add(
                    SpotlightResult.WebSearch(
                        id = "web:$trimmed",
                        title = "Search web for \"$trimmed\"",
                        subtitle = "Open in default browser",
                        query = trimmed,
                    ),
                )
            }
        }

        merged.sortedWith(
            compareBy<SpotlightResult> { it.category.order }
                .thenByDescending { it.score },
        )
    }

    fun openWebSearch(query: String) {
        val url = "https://www.google.com/search?q=${Uri.encode(query)}"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
