package com.ndregil.inchat

import com.ndregil.inchat.ui.components.ContactAttachmentData
import com.ndregil.inchat.ui.components.ContactAttachmentHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactAttachmentHelperTest {

    @Test
    fun formatAndParseRoundTripPreservesAllFields() {
        val original = ContactAttachmentData(
            name = "Budi *Santoso*",
            phones = listOf("+62 812-3456-7890", "08551234567"),
            emails = listOf("budi@example.com", "budi.work@company.co.id"),
            organization = "Engineer • PT Maju Jaya"
        )
        val formatted = ContactAttachmentHelper.formatContactMessage(original)
        assertTrue(ContactAttachmentHelper.isContactMessage(formatted))

        val parsed = ContactAttachmentHelper.parseContactMessage(formatted)
        assertNotNull(parsed)
        assertEquals("Budi *Santoso*", parsed!!.name)
        assertEquals(listOf("+62 812-3456-7890", "08551234567"), parsed.phones)
        assertEquals(listOf("budi@example.com", "budi.work@company.co.id"), parsed.emails)
        assertEquals("Engineer • PT Maju Jaya", parsed.organization)
    }

    @Test
    fun parseLegacyAndLocalizedContactMessages() {
        val legacyId = """
            👤 [Kirim Kontak Ponsel]
            Nama: Siti Aminah
            Telepon: 081299887766
        """.trimIndent()
        assertTrue(ContactAttachmentHelper.isContactMessage(legacyId))
        val parsedId = ContactAttachmentHelper.parseContactMessage(legacyId)!!
        assertEquals("Siti Aminah", parsedId.name)
        assertEquals(listOf("081299887766"), parsedId.phones)

        val localizedEn = """
            👤 [Send Phone Contact]
            Name: John Doe
            Phone: +1 555-0199
            Email: john@example.org
        """.trimIndent()
        assertTrue(ContactAttachmentHelper.isContactMessage(localizedEn))
        val parsedEn = ContactAttachmentHelper.parseContactMessage(localizedEn)!!
        assertEquals("John Doe", parsedEn.name)
        assertEquals(listOf("+1 555-0199"), parsedEn.phones)
        assertEquals(listOf("john@example.org"), parsedEn.emails)
    }

    @Test
    fun parseVCardPayload() {
        val vcard = """
            BEGIN:VCARD
            VERSION:3.0
            FN:Andi Wijaya
            TEL;TYPE=CELL:+628111222333
            TEL;TYPE=HOME:+62 811-1222-333
            EMAIL:andi@domain.id
            ORG:InChat Studio
            END:VCARD
        """.trimIndent()
        assertTrue(ContactAttachmentHelper.isContactMessage(vcard))
        val parsed = ContactAttachmentHelper.parseContactMessage(vcard)!!
        assertEquals("Andi Wijaya", parsed.name)
        assertEquals(listOf("+628111222333"), parsed.phones)
        assertEquals(listOf("andi@domain.id"), parsed.emails)
        assertEquals("InChat Studio", parsed.organization)
    }

    @Test
    fun ignoresPlainChatMessages() {
        val normal = "👤 Halo semua, apa kabar hari ini?"
        assertFalse(ContactAttachmentHelper.isContactMessage(normal))
        assertNull(ContactAttachmentHelper.parseContactMessage(normal))
    }
}
