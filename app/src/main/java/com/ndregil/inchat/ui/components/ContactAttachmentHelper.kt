package com.ndregil.inchat.ui.components

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ndregil.inchat.R
import com.ndregil.inchat.data.model.XmppMessage
import java.util.Locale

data class ContactAttachmentData(
    val name: String,
    val phones: List<String> = emptyList(),
    val emails: List<String> = emptyList(),
    val organization: String? = null
)

object ContactAttachmentHelper {

    private const val HEADER_PREFIX = "👤"

    fun formatContactMessage(contact: ContactAttachmentData): String {
        val cleanName = contact.name.trim().ifBlank {
            contact.phones.firstOrNull() ?: contact.emails.firstOrNull() ?: "Kontak"
        }
        val sb = StringBuilder()
        sb.append("👤 [Kontak]\n")
        sb.append("Nama: ").append(cleanName)
        contact.phones.forEachIndexed { idx, phone ->
            val trimmed = phone.trim()
            if (trimmed.isNotBlank()) {
                val label = if (idx == 0) "Telepon" else "Telepon ${idx + 1}"
                sb.append('\n').append(label).append(": ").append(trimmed)
            }
        }
        contact.emails.forEachIndexed { idx, email ->
            val trimmed = email.trim()
            if (trimmed.isNotBlank()) {
                val label = if (idx == 0) "Email" else "Email ${idx + 1}"
                sb.append('\n').append(label).append(": ").append(trimmed)
            }
        }
        contact.organization?.trim()?.takeIf { it.isNotBlank() }?.let { org ->
            sb.append("\nOrganisasi: ").append(org)
        }
        return sb.toString()
    }

    fun formatClipboardSummary(contact: ContactAttachmentData): String {
        val sb = StringBuilder()
        sb.append(contact.name)
        contact.phones.forEach { sb.append('\n').append(it) }
        contact.emails.forEach { sb.append('\n').append(it) }
        contact.organization?.takeIf { it.isNotBlank() }?.let { sb.append('\n').append(it) }
        return sb.toString()
    }

    fun isContactMessage(body: String): Boolean {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return false
        val looksLikeContact = trimmed.startsWith(HEADER_PREFIX) ||
            trimmed.contains("BEGIN:VCARD", ignoreCase = true)
        if (!looksLikeContact) return false
        return parseContactMessage(trimmed) != null
    }

    fun parseContactMessage(body: String): ContactAttachmentData? {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return null

        if (trimmed.contains("BEGIN:VCARD", ignoreCase = true)) {
            return parseVCard(trimmed)
        }

        val lines = trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return null

        val firstLine = lines.first()
        val hasContactHeader = firstLine.startsWith(HEADER_PREFIX) &&
            firstLine.contains("[") && firstLine.contains("]")
        if (!hasContactHeader) return null

        var parsedName = ""
        val phones = mutableListOf<String>()
        val phoneKeys = mutableSetOf<String>()
        val emails = mutableListOf<String>()
        val emailKeys = mutableSetOf<String>()
        var organization: String? = null

        val namePrefixes = listOf("nama:", "name:")
        val phoneRegex = "^(?:telepon|telpon|phone|tel|no\\.?\\s*hp|hp|mobile|nomor)(?:\\s*\\d+)?\\s*:\\s*(.+)$"
            .toRegex(RegexOption.IGNORE_CASE)
        val emailRegex = "^(?:e-?mail)(?:\\s*\\d+)?\\s*:\\s*(.+)$"
            .toRegex(RegexOption.IGNORE_CASE)
        val orgRegex = "^(?:organisasi|perusahaan|company|org)\\s*:\\s*(.+)$"
            .toRegex(RegexOption.IGNORE_CASE)

        for (line in lines.drop(1)) {
            val lower = line.lowercase(Locale.ROOT)
            val matchedNamePrefix = namePrefixes.firstOrNull { lower.startsWith(it) }
            if (matchedNamePrefix != null) {
                val value = line.substring(matchedNamePrefix.length).trim()
                if (value.isNotBlank() && parsedName.isBlank()) {
                    parsedName = value
                }
                continue
            }
            val phoneMatch = phoneRegex.matchEntire(line)
            if (phoneMatch != null) {
                val rawPhone = phoneMatch.groupValues[1].trim()
                addUniquePhone(rawPhone, phones, phoneKeys)
                continue
            }

            val emailMatch = emailRegex.matchEntire(line)
            if (emailMatch != null) {
                val rawEmail = emailMatch.groupValues[1].trim()
                addUniqueEmail(rawEmail, emails, emailKeys)
                continue
            }

            val orgMatch = orgRegex.matchEntire(line)
            if (orgMatch != null) {
                val rawOrg = orgMatch.groupValues[1].trim()
                if (rawOrg.isNotBlank() && organization == null) {
                    organization = rawOrg
                }
            }
        }

        if (parsedName.isBlank() && phones.isEmpty() && emails.isEmpty()) {
            return null
        }

        val finalName = parsedName.ifBlank {
            phones.firstOrNull() ?: emails.firstOrNull() ?: return null
        }
        return ContactAttachmentData(
            name = finalName,
            phones = phones,
            emails = emails,
            organization = organization
        )
    }

    private fun parseVCard(raw: String): ContactAttachmentData? {
        // Unfold RFC 2425 / 6350 folded lines
        val unfolded = raw.replace("\r\n ", "").replace("\r\n\t", "")
            .replace("\n ", "").replace("\n\t", "")
        var fnName = ""
        var nName = ""
        val phones = mutableListOf<String>()
        val phoneKeys = mutableSetOf<String>()
        val emails = mutableListOf<String>()
        val emailKeys = mutableSetOf<String>()
        var org: String? = null

        for (rawLine in unfolded.lines()) {
            val line = rawLine.trim()
            val colonIdx = line.indexOf(':')
            if (colonIdx <= 0) continue
            val keyPart = line.substring(0, colonIdx).uppercase(Locale.ROOT)
            val propName = keyPart.substringBefore(';')
            val value = line.substring(colonIdx + 1).trim()
            if (value.isBlank()) continue

            when (propName) {
                "FN" -> if (fnName.isBlank()) fnName = value
                "N" -> if (nName.isBlank()) {
                    val parts = value.split(';').map { it.trim() }.filter { it.isNotBlank() }
                    nName = if (parts.size >= 2) "${parts[1]} ${parts[0]}".trim() else parts.firstOrNull().orEmpty()
                }
                "TEL" -> addUniquePhone(value.removePrefix("tel:").trim(), phones, phoneKeys)
                "EMAIL" -> addUniqueEmail(value.removePrefix("mailto:").trim(), emails, emailKeys)
                "ORG" -> if (org == null) {
                    org = value.split(';').map { it.trim() }.filter { it.isNotBlank() }.joinToString(" • ").ifBlank { null }
                }
            }
        }

        val finalName = fnName.ifBlank { nName }.ifBlank {
            phones.firstOrNull() ?: emails.firstOrNull() ?: return null
        }
        if (finalName.isBlank() && phones.isEmpty() && emails.isEmpty()) return null
        return ContactAttachmentData(
            name = finalName,
            phones = phones,
            emails = emails,
            organization = org
        )
    }

    fun extractContactFromUri(context: Context, uri: Uri): ContactAttachmentData? {
        val resolver = context.contentResolver
        val resolvedUri = try {
            ContactsContract.Contacts.lookupContact(resolver, uri) ?: uri
        } catch (_: Exception) {
            uri
        }

        var displayName: String? = null
        var contactId: String? = null
        val phones = mutableListOf<String>()
        val phoneKeys = mutableSetOf<String>()
        val emails = mutableListOf<String>()
        val emailKeys = mutableSetOf<String>()
        var company: String? = null
        var title: String? = null

        fun queryBaseContact(targetUri: Uri) {
            try {
                resolver.query(targetUri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME)
                        if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                            displayName = cursor.getString(nameIdx)?.trim()?.takeIf { it.isNotBlank() }
                        }
                        val idIdx = cursor.getColumnIndex(ContactsContract.Contacts._ID)
                        if (idIdx >= 0 && !cursor.isNull(idIdx)) {
                            contactId = cursor.getString(idIdx)?.trim()?.takeIf { it.isNotBlank() }
                        }
                        // Also check if the URI directly points to a Phone/Data row
                        val contactIdCol = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                        if (contactIdCol >= 0 && !cursor.isNull(contactIdCol)) {
                            val cid = cursor.getString(contactIdCol)?.trim()?.takeIf { it.isNotBlank() }
                            if (cid != null) contactId = cid
                        }
                        val mimeIdx = cursor.getColumnIndex(ContactsContract.Data.MIMETYPE)
                        val data1Idx = cursor.getColumnIndex(ContactsContract.Data.DATA1)
                        if (data1Idx >= 0 && !cursor.isNull(data1Idx)) {
                            val mime = if (mimeIdx >= 0 && !cursor.isNull(mimeIdx)) cursor.getString(mimeIdx) else null
                            val val1 = cursor.getString(data1Idx)?.trim()
                            if (!val1.isNullOrBlank()) {
                                when (mime) {
                                    ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE, null -> {
                                        if (mime != null || targetUri.toString().contains("phones", ignoreCase = true)) {
                                            addUniquePhone(val1, phones, phoneKeys)
                                        }
                                    }
                                    ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE -> {
                                        addUniqueEmail(val1, emails, emailKeys)
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }

        queryBaseContact(resolvedUri)
        if (displayName.isNullOrBlank() && contactId == null && resolvedUri != uri) {
            queryBaseContact(uri)
        }

        val cid = contactId
        if (cid != null) {
            try {
                resolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    arrayOf(
                        ContactsContract.CommonDataKinds.Phone.NUMBER,
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME
                    ),
                    "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                    arrayOf(cid),
                    "${ContactsContract.CommonDataKinds.Phone.IS_PRIMARY} DESC"
                )?.use { pCursor ->
                    val numIdx = pCursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    val pNameIdx = pCursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                    while (pCursor.moveToNext()) {
                        if (displayName.isNullOrBlank() && pNameIdx >= 0 && !pCursor.isNull(pNameIdx)) {
                            displayName = pCursor.getString(pNameIdx)?.trim()?.takeIf { it.isNotBlank() }
                        }
                        if (numIdx >= 0 && !pCursor.isNull(numIdx)) {
                            addUniquePhone(pCursor.getString(numIdx), phones, phoneKeys)
                        }
                    }
                }
            } catch (_: SecurityException) {
            } catch (_: Exception) {
            }

            try {
                resolver.query(
                    ContactsContract.CommonDataKinds.Email.CONTENT_URI,
                    arrayOf(ContactsContract.CommonDataKinds.Email.ADDRESS),
                    "${ContactsContract.CommonDataKinds.Email.CONTACT_ID} = ?",
                    arrayOf(cid),
                    "${ContactsContract.CommonDataKinds.Email.IS_PRIMARY} DESC"
                )?.use { eCursor ->
                    val addrIdx = eCursor.getColumnIndex(ContactsContract.CommonDataKinds.Email.ADDRESS)
                    while (eCursor.moveToNext()) {
                        if (addrIdx >= 0 && !eCursor.isNull(addrIdx)) {
                            addUniqueEmail(eCursor.getString(addrIdx), emails, emailKeys)
                        }
                    }
                }
            } catch (_: SecurityException) {
            } catch (_: Exception) {
            }

            try {
                resolver.query(
                    ContactsContract.Data.CONTENT_URI,
                    arrayOf(
                        ContactsContract.Data.MIMETYPE,
                        ContactsContract.CommonDataKinds.Organization.COMPANY,
                        ContactsContract.CommonDataKinds.Organization.TITLE,
                        ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME
                    ),
                    "${ContactsContract.Data.CONTACT_ID} = ? AND ${ContactsContract.Data.MIMETYPE} IN (?, ?)",
                    arrayOf(
                        cid,
                        ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE,
                        ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE
                    ),
                    null
                )?.use { dCursor ->
                    val mimeIdx = dCursor.getColumnIndex(ContactsContract.Data.MIMETYPE)
                    val compIdx = dCursor.getColumnIndex(ContactsContract.CommonDataKinds.Organization.COMPANY)
                    val titleIdx = dCursor.getColumnIndex(ContactsContract.CommonDataKinds.Organization.TITLE)
                    val structNameIdx = dCursor.getColumnIndex(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME)
                    while (dCursor.moveToNext()) {
                        val mime = if (mimeIdx >= 0 && !dCursor.isNull(mimeIdx)) dCursor.getString(mimeIdx) else continue
                        if (mime == ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE) {
                            if (company == null && compIdx >= 0 && !dCursor.isNull(compIdx)) {
                                company = dCursor.getString(compIdx)?.trim()?.takeIf { it.isNotBlank() }
                            }
                            if (title == null && titleIdx >= 0 && !dCursor.isNull(titleIdx)) {
                                title = dCursor.getString(titleIdx)?.trim()?.takeIf { it.isNotBlank() }
                            }
                        } else if (mime == ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE) {
                            if (displayName.isNullOrBlank() && structNameIdx >= 0 && !dCursor.isNull(structNameIdx)) {
                                displayName = dCursor.getString(structNameIdx)?.trim()?.takeIf { it.isNotBlank() }
                            }
                        }
                    }
                }
            } catch (_: SecurityException) {
            } catch (_: Exception) {
            }
        }

        // Fallback via Contacts.Entity directory if READ_CONTACTS wasn't granted or Phones query returned nothing
        if (phones.isEmpty() && emails.isEmpty()) {
            try {
                val entityUri = Uri.withAppendedPath(resolvedUri, ContactsContract.Contacts.Entity.CONTENT_DIRECTORY)
                resolver.query(
                    entityUri,
                    arrayOf(
                        ContactsContract.Contacts.Entity.MIMETYPE,
                        ContactsContract.Contacts.Entity.DATA1,
                        ContactsContract.CommonDataKinds.Organization.COMPANY,
                        ContactsContract.CommonDataKinds.Organization.TITLE
                    ),
                    null,
                    null,
                    null
                )?.use { entityCursor ->
                    val mimeIdx = entityCursor.getColumnIndex(ContactsContract.Contacts.Entity.MIMETYPE)
                    val data1Idx = entityCursor.getColumnIndex(ContactsContract.Contacts.Entity.DATA1)
                    val compIdx = entityCursor.getColumnIndex(ContactsContract.CommonDataKinds.Organization.COMPANY)
                    val titleIdx = entityCursor.getColumnIndex(ContactsContract.CommonDataKinds.Organization.TITLE)
                    while (entityCursor.moveToNext()) {
                        val mime = if (mimeIdx >= 0 && !entityCursor.isNull(mimeIdx)) entityCursor.getString(mimeIdx) else continue
                        val data1 = if (data1Idx >= 0 && !entityCursor.isNull(data1Idx)) entityCursor.getString(data1Idx)?.trim() else null
                        when (mime) {
                            ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE -> {
                                if (!data1.isNullOrBlank()) addUniquePhone(data1, phones, phoneKeys)
                            }
                            ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE -> {
                                if (!data1.isNullOrBlank()) addUniqueEmail(data1, emails, emailKeys)
                            }
                            ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE -> {
                                if (displayName.isNullOrBlank() && !data1.isNullOrBlank()) displayName = data1
                            }
                            ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE -> {
                                if (company == null && compIdx >= 0 && !entityCursor.isNull(compIdx)) {
                                    company = entityCursor.getString(compIdx)?.trim()?.takeIf { it.isNotBlank() }
                                }
                                if (title == null && titleIdx >= 0 && !entityCursor.isNull(titleIdx)) {
                                    title = entityCursor.getString(titleIdx)?.trim()?.takeIf { it.isNotBlank() }
                                }
                            }
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }

        val finalName = displayName?.takeIf { it.isNotBlank() }
            ?: phones.firstOrNull()
            ?: emails.firstOrNull()
            ?: return null

        val orgLabel = listOfNotNull(title, company).distinct().joinToString(" • ").ifBlank { null }

        return ContactAttachmentData(
            name = finalName,
            phones = phones,
            emails = emails,
            organization = orgLabel
        )
    }

    fun extractContactFromPhoneUri(context: Context, phoneUri: Uri): ContactAttachmentData? {
        val resolver = context.contentResolver
        var displayName: String? = null
        var number: String? = null
        var contactId: String? = null

        try {
            resolver.query(
                phoneUri,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.CONTACT_ID
                ),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                    val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    val cidIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        displayName = cursor.getString(nameIdx)?.trim()?.takeIf { it.isNotBlank() }
                    }
                    if (numIdx >= 0 && !cursor.isNull(numIdx)) {
                        number = cursor.getString(numIdx)?.trim()?.takeIf { it.isNotBlank() }
                    }
                    if (cidIdx >= 0 && !cursor.isNull(cidIdx)) {
                        contactId = cursor.getString(cidIdx)?.trim()?.takeIf { it.isNotBlank() }
                    }
                }
            }
        } catch (_: Exception) {
        }

        // Enrich with full details if READ_CONTACTS happens to be available
        contactId?.let { cid ->
            val contactLookupUri = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_URI, cid)
            val enriched = extractContactFromUri(context, contactLookupUri)
            if (enriched != null && (enriched.phones.isNotEmpty() || enriched.emails.isNotEmpty())) {
                return enriched
            }
        }

        val phones = listOfNotNull(number)
        val finalName = displayName ?: number ?: return null
        return ContactAttachmentData(
            name = finalName,
            phones = phones
        )
    }

    fun openSaveContactIntent(context: Context, contact: ContactAttachmentData): Boolean {
        val extrasIntent = Intent(ContactsContract.Intents.Insert.ACTION).apply {
            type = ContactsContract.RawContacts.CONTENT_TYPE
            populateContactExtras(this, contact)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(extrasIntent)
            true
        } catch (_: ActivityNotFoundException) {
            val fallbackIntent = Intent(Intent.ACTION_INSERT_OR_EDIT).apply {
                type = ContactsContract.Contacts.CONTENT_ITEM_TYPE
                populateContactExtras(this, contact)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(fallbackIntent)
                true
            } catch (_: Exception) {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun populateContactExtras(intent: Intent, contact: ContactAttachmentData) {
        if (contact.name.isNotBlank()) {
            intent.putExtra(ContactsContract.Intents.Insert.NAME, contact.name)
        }
        if (contact.phones.isNotEmpty()) {
            intent.putExtra(ContactsContract.Intents.Insert.PHONE, contact.phones[0])
            intent.putExtra(
                ContactsContract.Intents.Insert.PHONE_TYPE,
                ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
            )
        }
        if (contact.phones.size > 1) {
            intent.putExtra(ContactsContract.Intents.Insert.SECONDARY_PHONE, contact.phones[1])
            intent.putExtra(
                ContactsContract.Intents.Insert.SECONDARY_PHONE_TYPE,
                ContactsContract.CommonDataKinds.Phone.TYPE_OTHER
            )
        }
        if (contact.phones.size > 2) {
            intent.putExtra(ContactsContract.Intents.Insert.TERTIARY_PHONE, contact.phones[2])
            intent.putExtra(
                ContactsContract.Intents.Insert.TERTIARY_PHONE_TYPE,
                ContactsContract.CommonDataKinds.Phone.TYPE_OTHER
            )
        }
        if (contact.emails.isNotEmpty()) {
            intent.putExtra(ContactsContract.Intents.Insert.EMAIL, contact.emails[0])
            intent.putExtra(
                ContactsContract.Intents.Insert.EMAIL_TYPE,
                ContactsContract.CommonDataKinds.Email.TYPE_HOME
            )
        }
        if (contact.emails.size > 1) {
            intent.putExtra(ContactsContract.Intents.Insert.SECONDARY_EMAIL, contact.emails[1])
            intent.putExtra(
                ContactsContract.Intents.Insert.SECONDARY_EMAIL_TYPE,
                ContactsContract.CommonDataKinds.Email.TYPE_OTHER
            )
        }
        contact.organization?.takeIf { it.isNotBlank() }?.let { org ->
            intent.putExtra(ContactsContract.Intents.Insert.COMPANY, org)
        }

        val dataRows = ArrayList<ContentValues>()
        contact.phones.drop(3).forEach { extraPhone ->
            dataRows.add(
                ContentValues().apply {
                    put(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE)
                    put(ContactsContract.CommonDataKinds.Phone.NUMBER, extraPhone)
                    put(ContactsContract.CommonDataKinds.Phone.TYPE, ContactsContract.CommonDataKinds.Phone.TYPE_OTHER)
                }
            )
        }
        contact.emails.drop(2).forEach { extraEmail ->
            dataRows.add(
                ContentValues().apply {
                    put(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE)
                    put(ContactsContract.CommonDataKinds.Email.ADDRESS, extraEmail)
                    put(ContactsContract.CommonDataKinds.Email.TYPE, ContactsContract.CommonDataKinds.Email.TYPE_OTHER)
                }
            )
        }
        if (dataRows.isNotEmpty()) {
            intent.putParcelableArrayListExtra(ContactsContract.Intents.Insert.DATA, dataRows)
        }
    }

    fun dialPhone(context: Context, phone: String): Boolean {
        val clean = phone.trim()
        if (clean.isBlank()) return false
        return try {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(clean)}")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun sendEmailIntent(context: Context, email: String): Boolean {
        val clean = email.trim()
        if (clean.isBlank()) return false
        return try {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${Uri.encode(clean)}")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun addUniquePhone(raw: String?, list: MutableList<String>, seenKeys: MutableSet<String>) {
        val clean = raw?.trim()?.takeIf { it.isNotBlank() } ?: return
        val key = clean.filter { it.isDigit() || it == '+' }.ifBlank { clean }
        if (seenKeys.add(key)) {
            list.add(clean)
        }
    }

    private fun addUniqueEmail(raw: String?, list: MutableList<String>, seenKeys: MutableSet<String>) {
        val clean = raw?.trim()?.takeIf { it.isNotBlank() } ?: return
        val key = clean.lowercase(Locale.ROOT)
        if (seenKeys.add(key)) {
            list.add(clean)
        }
    }
}

@Composable
fun ContactMessageBubbleContent(
    message: XmppMessage,
    textColor: Color,
    accentColor: Color,
    isCompact: Boolean = false
) {
    val context = LocalContext.current
    val contact = remember(message.body) {
        ContactAttachmentHelper.parseContactMessage(message.body)
    }

    if (contact == null) {
        Text(
            text = message.body,
            color = textColor,
            style = MaterialTheme.typography.bodyMedium
        )
        return
    }

    val cardLabel = stringResource(R.string.contact_card_label)
    val saveBtnLabel = stringResource(R.string.save_to_contacts_btn)
    val copyDesc = stringResource(R.string.contact_copy_btn)
    val copiedToast = stringResource(R.string.contact_copied_toast)
    val openSaveFailedToast = stringResource(R.string.contact_open_save_failed_toast)
    val dialFailedToast = stringResource(R.string.contact_dial_failed_toast)
    val emailFailedToast = stringResource(R.string.contact_email_failed_toast)
    val noDetailsLabel = stringResource(R.string.contact_no_details_label)

    val initials = remember(contact.name) {
        contact.name
            .trim()
            .split("\\s+".toRegex())
            .filter { it.isNotBlank() }
            .take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar() }
            .joinToString("")
            .ifBlank { "?" }
    }

    val badgeBg = accentColor.copy(alpha = 0.18f)
    val actionBg = accentColor.copy(alpha = 0.16f)
    val actionBorder = accentColor.copy(alpha = 0.42f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .testTag("contact_bubble_${message.id}"),
        verticalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 8.dp)
    ) {
        // Header: Avatar + Label + Contact Name + Organization
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(if (isCompact) 38.dp else 44.dp)
                    .clip(CircleShape)
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                if (initials != "?") {
                    Text(
                        text = initials,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (isCompact) 14.sp else 16.sp,
                        color = textColor
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = cardLabel,
                        tint = textColor,
                        modifier = Modifier.size(if (isCompact) 20.dp else 22.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = cardLabel,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textColor.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = contact.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (isCompact) 14.sp else 15.sp,
                    color = textColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                contact.organization?.takeIf { it.isNotBlank() }?.let { org ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 1.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Business,
                            contentDescription = null,
                            tint = textColor.copy(alpha = 0.72f),
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = org,
                            fontSize = 11.5.sp,
                            color = textColor.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = textColor.copy(alpha = 0.16f), thickness = 0.8.dp)

        // Phone numbers & Emails
        if (contact.phones.isEmpty() && contact.emails.isEmpty()) {
            Text(
                text = noDetailsLabel,
                fontSize = 12.sp,
                color = textColor.copy(alpha = 0.7f)
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                contact.phones.forEach { phone ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                if (!ContactAttachmentHelper.dialPhone(context, phone)) {
                                    Toast.makeText(context, dialFailedToast, Toast.LENGTH_SHORT).show()
                                }
                            }
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Phone,
                            contentDescription = null,
                            tint = textColor.copy(alpha = 0.88f),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = phone,
                            fontSize = if (isCompact) 12.5.sp else 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = textColor
                        )
                    }
                }

                contact.emails.forEach { email ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                if (!ContactAttachmentHelper.sendEmailIntent(context, email)) {
                                    Toast.makeText(context, emailFailedToast, Toast.LENGTH_SHORT).show()
                                }
                            }
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Email,
                            contentDescription = null,
                            tint = textColor.copy(alpha = 0.88f),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = email,
                            fontSize = if (isCompact) 12.sp else 13.sp,
                            color = textColor.copy(alpha = 0.92f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Action row: Save to Contacts + Copy
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = actionBg,
                border = BorderStroke(1.dp, actionBorder),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        if (!ContactAttachmentHelper.openSaveContactIntent(context, contact)) {
                            Toast.makeText(context, openSaveFailedToast, Toast.LENGTH_SHORT).show()
                        }
                    }
                    .testTag("btn_save_contact_${message.id}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PersonAdd,
                        contentDescription = null,
                        tint = textColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = saveBtnLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = actionBg,
                border = BorderStroke(1.dp, actionBorder),
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .testTag("btn_copy_contact_${message.id}")
            ) {
                IconButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        clipboard?.setPrimaryClip(
                            ClipData.newPlainText(
                                contact.name,
                                ContactAttachmentHelper.formatClipboardSummary(contact)
                            )
                        )
                        Toast.makeText(context, copiedToast, Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = copyDesc,
                        tint = textColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
