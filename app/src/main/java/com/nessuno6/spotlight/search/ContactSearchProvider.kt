package com.nessuno6.spotlight.search

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat

class ContactSearchProvider(private val context: Context) {

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    fun search(query: String, limit: Int = 5): List<SpotlightResult.Contact> {
        val q = query.trim()
        if (q.length < 2 || !hasPermission()) return emptyList()

        val results = mutableListOf<SpotlightResult.Contact>()
        val seenKeys = hashSetOf<String>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
        )
        val selection = "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} LIKE ? OR " +
            "${ContactsContract.CommonDataKinds.Phone.NUMBER} LIKE ?"
        val arg = "%$q%"

        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                selection,
                arrayOf(arg, arg),
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY} ASC",
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                val lookupIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY)
                val nameIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME_PRIMARY)
                val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)

                while (cursor.moveToNext() && results.size < limit) {
                    val contactId = cursor.getLong(idIdx)
                    val lookupKey = cursor.getString(lookupIdx) ?: continue
                    val name = cursor.getString(nameIdx)?.trim().orEmpty()
                    val number = cursor.getString(numIdx)?.trim().orEmpty()
                    if (name.isEmpty() && number.isEmpty()) continue

                    val dedupeKey = "$contactId:${number.filter { it.isDigit() }}"
                    if (!seenKeys.add(dedupeKey)) continue

                    val lookupUri = ContactsContract.Contacts.getLookupUri(contactId, lookupKey)
                    val score = if (name.startsWith(q, ignoreCase = true)) 700 else 580
                    results.add(
                        SpotlightResult.Contact(
                            id = "contact:$dedupeKey",
                            title = name.ifEmpty { number },
                            subtitle = number.ifEmpty { "Contact" },
                            phoneNumber = number,
                            lookupUri = lookupUri,
                            score = score,
                        ),
                    )
                }
            }
        }
        return results
    }

    fun dial(contact: SpotlightResult.Contact): Boolean {
        return runCatching {
            val intent = if (contact.phoneNumber.isNotBlank()) {
                Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(contact.phoneNumber)}"))
            } else {
                Intent(Intent.ACTION_VIEW, contact.lookupUri)
            }.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openContact(contact: SpotlightResult.Contact): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, contact.lookupUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
