package com.ndregil.inchat.data.network

import android.util.Log
import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.jivesoftware.smack.packet.IQ
import org.jivesoftware.smack.tcp.XMPPTCPConnection
import org.jivesoftware.smack.util.StringUtils
import org.jivesoftware.smackx.search.ReportedData
import org.jivesoftware.smackx.search.UserSearchManager
import org.jivesoftware.smackx.xdata.FormField
import org.jivesoftware.smackx.xdata.form.Form
import org.jivesoftware.smackx.xdata.packet.DataForm
import org.jxmpp.jid.DomainBareJid
import org.jxmpp.jid.impl.JidCreate
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader

data class Xep0055UserResult(
    val jid: String,
    val username: String,
    val displayName: String,
    val email: String? = null,
    val sourceService: String = ""
)

data class Xep0055SearchState(
    val discoveredServices: List<String> = emptyList(),
    val activeService: String = "",
    val currentServerDomain: String = "",
    val detectedFormFormat: String = "",
    val results: List<Xep0055UserResult> = emptyList(),
    val isDiscoveringServices: Boolean = false,
    val isSearching: Boolean = false,
    val hasCompletedDiscovery: Boolean = false,
    val errorMessage: String? = null,
    val hasSearched: Boolean = false,
    val lastQuery: String = ""
)

/**
 * Manager implementing XEP-0055 (Jabber Search / jabber:iq:search) using Smack's
 * [UserSearchManager]:
 * 1. Automatic service discovery via `userSearchManager.searchServices` (`getSearchServices()`).
 * 2. Form retrieval via `userSearchManager.getSearchForm(serviceJid)` for XEP-0004 (`jabber:x:data`),
 *    with seamless fallback to flat legacy XEP-0055 XML tags (`<first>`, `<last>`, `<nick>`, `<email>`).
 * 3. Search execution via `userSearchManager.getSearchResults(...)` for DataForm and `<iq type='set'>`
 *    + `<item>` XML parsing for legacy servers.
 */
class Xep0055UserSearchManager {

    companion object {
        private const val TAG = "Xep0055UserSearch"
        const val FEATURE_JABBER_SEARCH = "jabber:iq:search"
        const val UNSUPPORTED_SERVER_MESSAGE = "Server yang anda gunakan tidak mendukung fitur ini"
        private const val SEARCH_TIMEOUT_MS = 10_000L
        private const val DISCO_TIMEOUT_MS = 8_000L
    }

    /**
     * Discovers XEP-0055 (jabber:iq:search) services via Smack's UserSearchManager.getSearchServices().
     */
    suspend fun discoverSearchServices(conn: XMPPTCPConnection): List<String> = withContext(Dispatchers.IO) {
        val found = linkedSetOf<String>()
        withTimeoutOrNull(DISCO_TIMEOUT_MS) {
            try {
                val userSearchManager = UserSearchManager(conn)
                userSearchManager.searchServices.forEach { svc ->
                    val clean = svc.toString().trim().lowercase()
                    if (clean.isNotBlank()) found.add(clean)
                }
            } catch (e: Exception) {
                Log.d(TAG, "UserSearchManager.getSearchServices failed: ${e.message}")
            }
        }
        found.toList()
    }

    suspend fun searchUsers(
        conn: XMPPTCPConnection,
        rawQuery: String,
        preferredService: String? = null
    ): Result<Triple<String, String, List<Xep0055UserResult>>> = withContext(Dispatchers.IO) {
        val query = rawQuery.trim()
        if (query.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("Masukkan nama, username, atau JID untuk mencari pengguna.")
            )
        }

        val homeDomain = conn.xmppServiceDomain?.toString()?.trim()?.lowercase().orEmpty()
        val cleanPreferred = preferredService
            ?.trim()
            ?.removePrefix("xmpp:")
            ?.substringBefore("/")
            ?.lowercase()
            ?.takeIf { it.isNotBlank() }

        val candidateServices = if (cleanPreferred != null) {
            listOf(cleanPreferred)
        } else {
            discoverSearchServices(conn)
        }
        if (candidateServices.isEmpty()) {
            return@withContext Result.failure(IllegalStateException(UNSUPPORTED_SERVER_MESSAGE))
        }

        val userSearchManager = UserSearchManager(conn)
        var lastServiceError: Throwable? = null

        for (targetServiceStr in candidateServices) {
            val serviceJid: DomainBareJid = try {
                JidCreate.domainBareFrom(targetServiceStr)
            } catch (e: Exception) {
                lastServiceError = IllegalArgumentException("Domain layanan pencarian tidak valid: $targetServiceStr", e)
                continue
            }

            val searchDomainHint = targetServiceStr
                .removePrefix("search.")
                .removePrefix("vjud.")
                .removePrefix("users.")
                .removePrefix("jud.")
                .removePrefix("directory.")
                .ifBlank { homeDomain }

            // 1. Try standard Smack UserSearchManager.getSearchForm(serviceJid) (XEP-0004 jabber:x:data)
            val dataForm: DataForm? = try {
                withTimeoutOrNull(SEARCH_TIMEOUT_MS) {
                    userSearchManager.getSearchForm(serviceJid)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d(TAG, "getSearchForm($targetServiceStr) note: ${e.message}")
                null
            }

            if (dataForm != null) {
                val res = executeDataFormSearch(
                    userSearchManager = userSearchManager,
                    serviceJid = serviceJid,
                    targetServiceStr = targetServiceStr,
                    serverDomainHint = searchDomainHint,
                    rawSearchDataForm = dataForm,
                    query = query
                )
                if (res.isSuccess) return@withContext res
                lastServiceError = res.exceptionOrNull()
                continue
            }

            // 2. Legacy XEP-0055: server returns flat XML tags (<first>, <last>, <nick>, <email>) without jabber:x:data
            val getIq = object : IQ("query", FEATURE_JABBER_SEARCH) {
                override fun getIQChildElementBuilder(xml: IQChildElementXmlStringBuilder): IQChildElementXmlStringBuilder {
                    xml.setEmptyElement()
                    return xml
                }
            }.apply {
                type = IQ.Type.get
                to = serviceJid
            }

            val getResponse: IQ? = try {
                withTimeoutOrNull(SEARCH_TIMEOUT_MS) {
                    conn.sendIqRequestAndWaitForResponse<IQ>(getIq)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Legacy jabber:iq:search GET failed for $targetServiceStr: ${e.message}")
                lastServiceError = IllegalStateException("Layanan $targetServiceStr tidak merespons XEP-0055: ${e.localizedMessage ?: e.message}", e)
                continue
            }

            if (getResponse == null) {
                lastServiceError = IllegalStateException("Permintaan formulir jabber:iq:search ke $targetServiceStr habis waktu.")
                continue
            }

            // In case getResponse actually included a DataForm (top-level or nested inside <query>)
            val fallbackDataForm = extractDataForm(getResponse)
            if (fallbackDataForm != null) {
                val res = executeDataFormSearch(
                    userSearchManager = userSearchManager,
                    serviceJid = serviceJid,
                    targetServiceStr = targetServiceStr,
                    serverDomainHint = searchDomainHint,
                    rawSearchDataForm = fallbackDataForm,
                    query = query
                )
                if (res.isSuccess) return@withContext res
                lastServiceError = res.exceptionOrNull()
                continue
            }

            val responseXml = try { getResponse.toXML().toString() } catch (_: Throwable) { "" }
            val legacyFields = extractLegacySearchFields(responseXml)
            val res = executeLegacyIqSearch(
                conn = conn,
                serviceJid = serviceJid,
                targetServiceStr = targetServiceStr,
                serverDomainHint = searchDomainHint,
                supportedFields = legacyFields,
                query = query
            )
            if (res.isSuccess) return@withContext res
            lastServiceError = res.exceptionOrNull()
        }

        return@withContext Result.failure(
            lastServiceError ?: IllegalStateException(UNSUPPORTED_SERVER_MESSAGE)
        )
    }

    private fun extractDataForm(iq: IQ): DataForm? {
        DataForm.from(iq)?.let { return it }
        return try {
            val xml = iq.toXML().toString()
            val start = xml.indexOf("<x ")
            if (start < 0) return null
            val formIdx = xml.indexOf("jabber:x:data", startIndex = start)
            if (formIdx < 0) return null
            val endTag = xml.indexOf("</x>", startIndex = start)
            if (endTag < 0) return null
            val dataFormXml = xml.substring(start, endTag + 4)
            val parser = org.jivesoftware.smack.util.PacketParserUtils.getParserFor(dataFormXml)
            org.jivesoftware.smackx.xdata.provider.DataFormProvider().parse(parser)
        } catch (_: Throwable) {
            null
        }
    }

    private suspend fun executeDataFormSearch(
        userSearchManager: UserSearchManager,
        serviceJid: DomainBareJid,
        targetServiceStr: String,
        serverDomainHint: String,
        rawSearchDataForm: DataForm,
        query: String
    ): Result<Triple<String, String, List<Xep0055UserResult>>> {
        val searchForm = Form(rawSearchDataForm)
        val fields = searchForm.dataForm.fields
            .filter { it.type != FormField.Type.hidden && it.type != FormField.Type.fixed && it.fieldName != "FORM_TYPE" }
        val fieldNames = fields.map { it.fieldName }

        val aggregated = linkedMapOf<String, Xep0055UserResult>()
        var anySucceeded = false
        var lastError: Exception? = null

        val searchFieldName = fieldNames.firstOrNull { it.equals("search", ignoreCase = true) }
        if (searchFieldName != null) {
            try {
                val answerForm = searchForm.fillableForm
                answerForm.setAnswer(searchFieldName, query)
                // Preserve server defaults for boolean fields instead of blindly forcing all booleans to true.
                val data = withTimeoutOrNull(SEARCH_TIMEOUT_MS) {
                    userSearchManager.getSearchResults(answerForm.dataFormToSubmit, serviceJid)
                }
                if (data != null) {
                    anySucceeded = true
                    parseReportedData(data, targetServiceStr, serverDomainHint).forEach {
                        aggregated[it.jid.lowercase()] = it
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
        } else {
            val candidateFields = buildList {
                val priority = listOf("user", "username", "jid", "nick", "nickname", "fn", "name", "first", "last", "email")
                priority.forEach { p ->
                    val match = fieldNames.firstOrNull { it.equals(p, ignoreCase = true) }
                    if (match != null) add(match)
                }
                if (isEmpty()) {
                    fieldNames.forEach { add(it) }
                }
            }

            val fieldsToQuery = if (query.contains("@")) {
                candidateFields.filter {
                    it.equals("jid", ignoreCase = true) ||
                        it.equals("email", ignoreCase = true) ||
                        it.equals("user", ignoreCase = true) ||
                        it.equals("username", ignoreCase = true)
                }.ifEmpty { candidateFields.take(2) }
            } else {
                candidateFields.take(3)
            }

            for (fieldName in fieldsToQuery) {
                try {
                    val answerForm = searchForm.fillableForm
                    val valueToSet = if (fieldName.equals("user", ignoreCase = true) || fieldName.equals("username", ignoreCase = true)) {
                        query.substringBefore("@")
                    } else {
                        query
                    }
                    answerForm.setAnswer(fieldName, valueToSet)
                    val data = withTimeoutOrNull(SEARCH_TIMEOUT_MS) {
                        userSearchManager.getSearchResults(answerForm.dataFormToSubmit, serviceJid)
                    }
                    if (data != null) {
                        anySucceeded = true
                        parseReportedData(data, targetServiceStr, serverDomainHint).forEach {
                            aggregated.putIfAbsent(it.jid.lowercase(), it)
                        }
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                    Log.d(TAG, "XEP-0004 search on field '$fieldName' at $targetServiceStr: ${e.message}")
                }
            }
        }

        if (!anySucceeded && aggregated.isEmpty() && lastError != null) {
            return Result.failure(
                IllegalStateException("Pencarian di $targetServiceStr gagal: ${lastError.localizedMessage ?: lastError.message}")
            )
        }

        return Result.success(Triple(targetServiceStr, "XEP-0004 (jabber:x:data)", aggregated.values.toList()))
    }

    private suspend fun executeLegacyIqSearch(
        conn: XMPPTCPConnection,
        serviceJid: DomainBareJid,
        targetServiceStr: String,
        serverDomainHint: String,
        supportedFields: List<String>,
        query: String
    ): Result<Triple<String, String, List<Xep0055UserResult>>> {
        val fieldsToTry = buildList {
            val priority = if (query.contains("@")) {
                listOf("email", "jid", "user", "username", "nick")
            } else {
                listOf("nick", "first", "last", "user", "username", "name", "email")
            }
            priority.forEach { p ->
                val match = supportedFields.firstOrNull { it.equals(p, ignoreCase = true) }
                if (match != null) add(match)
            }
            supportedFields.filterNot { contains(it) }.forEach { add(it) }
            if (isEmpty()) add("nick")
        }.take(4)

        val aggregated = linkedMapOf<String, Xep0055UserResult>()
        var anySucceeded = false
        var lastError: Exception? = null

        for (fieldName in fieldsToTry) {
            val valueToSet = if (fieldName.equals("user", ignoreCase = true) || fieldName.equals("username", ignoreCase = true)) {
                query.substringBefore("@")
            } else {
                query
            }
            val setIq = object : IQ("query", FEATURE_JABBER_SEARCH) {
                override fun getIQChildElementBuilder(xml: IQChildElementXmlStringBuilder): IQChildElementXmlStringBuilder {
                    xml.rightAngleBracket()
                    xml.element(fieldName, StringUtils.escapeForXmlText(valueToSet).toString())
                    return xml
                }
            }.apply {
                type = IQ.Type.set
                to = serviceJid
            }

            try {
                val res = withTimeoutOrNull(SEARCH_TIMEOUT_MS) {
                    conn.sendIqRequestAndWaitForResponse<IQ>(setIq)
                }
                if (res != null) {
                    anySucceeded = true
                    val resDataForm = extractDataForm(res)
                    val reported = if (resDataForm != null) {
                        ReportedData.getReportedDataFrom(res)
                    } else null
                    if (reported != null) {
                        parseReportedData(reported, targetServiceStr, serverDomainHint).forEach {
                            aggregated.putIfAbsent(it.jid.lowercase(), it)
                        }
                    } else {
                        val resXml = try { res.toXML().toString() } catch (_: Throwable) { "" }
                        parseLegacySearchItems(resXml, targetServiceStr, serverDomainHint).forEach {
                            aggregated.putIfAbsent(it.jid.lowercase(), it)
                        }
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                Log.d(TAG, "Legacy flat XML search on field '$fieldName' at $targetServiceStr: ${e.message}")
            }
        }

        if (!anySucceeded && aggregated.isEmpty() && lastError != null) {
            return Result.failure(
                IllegalStateException("Pencarian di $targetServiceStr gagal: ${lastError.localizedMessage ?: lastError.message}")
            )
        }

        return Result.success(Triple(targetServiceStr, "XML Datar (XEP-0055 Klasik)", aggregated.values.toList()))
    }

    private fun extractLegacySearchFields(xml: String): List<String> {
        val fields = linkedSetOf<String>()
        runCatching {
            val parser = Xml.newPullParser()
            parser.setInput(StringReader(xml))
            var insideQuery = false
            var queryDepth = -1
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        val tag = parser.name?.lowercase().orEmpty()
                        if (tag == "query" && !insideQuery) {
                            insideQuery = true
                            queryDepth = parser.depth
                        } else if (insideQuery && parser.depth == queryDepth + 1) {
                            if (tag != "instructions" && tag != "x" && tag != "item") {
                                fields.add(parser.name)
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (insideQuery && parser.name?.equals("query", ignoreCase = true) == true && parser.depth == queryDepth) {
                            insideQuery = false
                        }
                    }
                }
                event = parser.next()
            }
        }
        return fields.toList()
    }

    private fun parseLegacySearchItems(
        xml: String,
        serviceJid: String,
        serverDomainHint: String
    ): List<Xep0055UserResult> {
        val out = mutableListOf<Xep0055UserResult>()
        runCatching {
            val parser = Xml.newPullParser()
            parser.setInput(StringReader(xml))
            var inItem = false
            var itemJidAttr = ""
            val firstBuf = StringBuilder()
            val lastBuf = StringBuilder()
            val nickBuf = StringBuilder()
            val emailBuf = StringBuilder()
            val usernameBuf = StringBuilder()
            var currentTag = ""

            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        val tag = parser.name?.lowercase().orEmpty()
                        if (tag == "item") {
                            inItem = true
                            itemJidAttr = parser.getAttributeValue(null, "jid").orEmpty().trim()
                            firstBuf.clear()
                            lastBuf.clear()
                            nickBuf.clear()
                            emailBuf.clear()
                            usernameBuf.clear()
                            currentTag = ""
                        } else if (inItem) {
                            currentTag = tag
                        }
                    }
                    XmlPullParser.TEXT -> {
                        if (inItem && currentTag.isNotBlank()) {
                            val txt = parser.text.orEmpty()
                            if (txt.isNotEmpty()) {
                                when (currentTag) {
                                    "first" -> firstBuf.append(txt)
                                    "last" -> lastBuf.append(txt)
                                    "nick", "name", "fn", "nickname" -> nickBuf.append(txt)
                                    "email" -> emailBuf.append(txt)
                                    "user", "username" -> usernameBuf.append(txt)
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        val tag = parser.name?.lowercase().orEmpty()
                        if (tag == "item" && inItem) {
                            val first = firstBuf.toString().trim()
                            val last = lastBuf.toString().trim()
                            val nick = nickBuf.toString().trim()
                            val email = emailBuf.toString().trim()
                            val username = usernameBuf.toString().trim()
                            val resolvedJid = when {
                                itemJidAttr.contains("@") -> itemJidAttr.substringBefore("/").lowercase()
                                username.contains("@") -> username.substringBefore("/").lowercase()
                                username.isNotBlank() && serverDomainHint.isNotBlank() -> "$username@$serverDomainHint".lowercase()
                                itemJidAttr.isNotBlank() && serverDomainHint.isNotBlank() -> "$itemJidAttr@$serverDomainHint".lowercase()
                                else -> ""
                            }
                            if (resolvedJid.contains("@")) {
                                val cleanUser = username.ifBlank { resolvedJid.substringBefore("@") }
                                val full = listOf(first, last).filter { it.isNotBlank() }.joinToString(" ")
                                val cleanDisplay = nick.ifBlank { full }.ifBlank { cleanUser }
                                out.add(
                                    Xep0055UserResult(
                                        jid = resolvedJid,
                                        username = cleanUser,
                                        displayName = cleanDisplay,
                                        email = email.takeIf { it.isNotBlank() },
                                        sourceService = serviceJid
                                    )
                                )
                            }
                            inItem = false
                            currentTag = ""
                        } else if (inItem) {
                            currentTag = ""
                        }
                    }
                }
                event = parser.next()
            }
        }
        return out.distinctBy { it.jid.lowercase() }
    }

    private fun parseReportedData(
        data: ReportedData,
        serviceJid: String,
        serverDomainHint: String
    ): List<Xep0055UserResult> {
        val out = mutableListOf<Xep0055UserResult>()
        val columnVars = data.columns.mapNotNull { it.variable }

        fun ReportedData.Row.firstValue(vararg keys: String): String {
            for (k in keys) {
                val matchedCol = columnVars.firstOrNull { it.equals(k, ignoreCase = true) } ?: k
                val vals = runCatching { getValues(matchedCol) }.getOrNull()
                val first = vals?.firstOrNull()?.toString()?.trim()
                if (!first.isNullOrBlank()) return first
            }
            return ""
        }

        for (row in data.rows) {
            val rawJid = row.firstValue("jid", "JID")
            val username = row.firstValue("username", "Username", "user")
            val directName = row.firstValue("name", "Name", "fn", "nick", "nickname")
            val firstName = row.firstValue("first", "First")
            val lastName = row.firstValue("last", "Last")
            val fullName = directName.ifBlank {
                listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ")
            }
            val email = row.firstValue("email", "Email").takeIf { it.isNotBlank() }

            val resolvedJid = when {
                rawJid.contains("@") -> rawJid.substringBefore("/").trim().lowercase()
                username.contains("@") -> username.substringBefore("/").trim().lowercase()
                username.isNotBlank() && serverDomainHint.isNotBlank() -> "${username.trim()}@$serverDomainHint".lowercase()
                rawJid.isNotBlank() && serverDomainHint.isNotBlank() -> "${rawJid.trim()}@$serverDomainHint".lowercase()
                else -> ""
            }
            if (resolvedJid.isBlank() || !resolvedJid.contains("@")) continue

            val cleanUsername = username.ifBlank { resolvedJid.substringBefore("@") }
            val cleanDisplay = fullName.ifBlank { cleanUsername }

            out.add(
                Xep0055UserResult(
                    jid = resolvedJid,
                    username = cleanUsername,
                    displayName = cleanDisplay,
                    email = email,
                    sourceService = serviceJid
                )
            )
        }
        return out.distinctBy { it.jid.lowercase() }
    }
}
