package com.ndregil.inchat.util

import com.ndregil.inchat.data.local.entity.AccountEntity
import com.ndregil.inchat.data.model.XmppAccount

object MentionDetector {

    fun detect(
        body: String,
        roomNickname: String?,
        account: AccountEntity?
    ): Boolean = detect(
        body = body,
        roomNickname = roomNickname,
        accountNickname = account?.nickname,
        accountUsername = account?.username,
        accountJid = account?.jid
    )

    fun detect(
        body: String,
        roomNickname: String?,
        account: XmppAccount?
    ): Boolean = detect(
        body = body,
        roomNickname = roomNickname,
        accountNickname = account?.nickname,
        accountUsername = account?.username,
        accountJid = account?.jid
    )

    fun detect(
        body: String,
        roomNickname: String?,
        accountNickname: String?,
        accountUsername: String?,
        accountJid: String?
    ): Boolean {
        if (body.isBlank()) return false
        val cleanJid = accountJid?.trim()?.substringBefore("/")
        val candidates = listOfNotNull(
            roomNickname,
            accountNickname,
            accountUsername,
            cleanJid,
            cleanJid?.substringBefore("@")
        )
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        return candidates.any { candidate ->
            val startsWithWord = candidate.first().isLetterOrDigit() || candidate.first() == '_'
            val endsWithWord = candidate.last().isLetterOrDigit() || candidate.last() == '_'
            if (startsWithWord && endsWithWord) {
                val pattern = Regex("(?i)(?:^|[^A-Za-z0-9_])${Regex.escape(candidate)}(?:$|[^A-Za-z0-9_])")
                pattern.containsMatchIn(body)
            } else {
                body.contains(candidate, ignoreCase = true)
            }
        }
    }
}
