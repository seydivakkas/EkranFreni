package com.ekranfreni.app.privacy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SensitiveRuleEngineTest {

    @Test
    fun `gecerli TCKN dogrulanir`() {
        val matches = SensitiveRuleEngine.findMatches("T.C. Kimlik: 10000000146")
        assertEquals(1, matches.count { it.type == SensitiveType.TCKN })
    }

    @Test
    fun `sifir ile baslayan veya checksum hatali 11 haneli sayi TCKN sayilmaz`() {
        val text = "Siparis: 00000000146 | Yanlis10: 10000000156 | Yanlis11: 10000000147 | Sirali: 12345678901"
        val matches = SensitiveRuleEngine.findMatches(text)
        assertTrue(matches.none { it.type == SensitiveType.TCKN })
    }

    @Test
    fun `bosluklu veya bitisik gecerli TR IBAN yakalanir`() {
        val spaced = "IBAN: TR20 0000 0000 0000 0000 0000 01"
        val compact = "tr200000000000000000000001"

        assertEquals(1, SensitiveRuleEngine.findMatches(spaced).count { it.type == SensitiveType.IBAN })
        assertEquals(1, SensitiveRuleEngine.findMatches(compact).count { it.type == SensitiveType.IBAN })
    }

    @Test
    fun `mod 97 dogrulamasindan gecmeyen TR IBAN reddedilir`() {
        val invalidIban = "TR21 0000 0000 0000 0000 0000 01"
        assertFalse(SensitiveRuleEngine.isValidTurkishIban(invalidIban))
        assertTrue(SensitiveRuleEngine.findMatches(invalidIban).none { it.type == SensitiveType.IBAN })
    }

    @Test
    fun `farkli formatlardaki ve parantezli Turk cep telefonlari yakalanir`() {
        val line = "Tel1: 0555 123 45 67 | Tel2: +90 532 123 45 67 | Tel3: 505-987-65-43 | Tel4: 0 (542) 111 22 33 | Tel5: +90 (530) 999-88-77"
        val phones = SensitiveRuleEngine.findMatches(line).filter { it.type == SensitiveType.PHONE }
        assertEquals(5, phones.size)
    }

    @Test
    fun `tarih veya kargo takip numarasi telefon olarak isaretlenmez`() {
        val line = "Tarih: 2026-12-15 | Takip No: 123456789"
        assertTrue(SensitiveRuleEngine.findMatches(line).none { it.type == SensitiveType.PHONE })
    }

    @Test
    fun `Luhn gecen kart numarasi yakalanir ve maskeli kart hata vermez`() {
        val validCard = "Kart: 4111 1111 1111 1111"
        val invalidCard = "Kart: 4111 1111 1111 1112"
        val maskedCard = "Kart: 4543 60** **** 1234"

        assertEquals(1, SensitiveRuleEngine.findMatches(validCard).count { it.type == SensitiveType.CREDIT_CARD })
        assertTrue(SensitiveRuleEngine.findMatches(invalidCard).none { it.type == SensitiveType.CREDIT_CARD })
        assertTrue(SensitiveRuleEngine.findMatches(maskedCard).none { it.type == SensitiveType.CREDIT_CARD })
    }

    @Test
    fun `e-Devlet veya siparis ozeti benzeri karmasik metinde tum alanlar yakalanir`() {
        val ocrSample = """
            Ad Soyad: Ahmet Örnek
            T.C. No: 10000000146
            Telefon: +90 532 111 22 33
            E-posta: ahmet.ornek@example.com.tr
            Ödeme IBAN: TR20 0000 0000 0000 0000 0000 01
            Son IP: 192.168.1.45 (Geçersiz: 999.10.0.1)
        """.trimIndent()

        val foundTypes = SensitiveRuleEngine.findMatches(ocrSample).map { it.type }.toSet()

        assertTrue(SensitiveType.TCKN in foundTypes)
        assertTrue(SensitiveType.PHONE in foundTypes)
        assertTrue(SensitiveType.EMAIL in foundTypes)
        assertTrue(SensitiveType.IBAN in foundTypes)
        assertTrue(SensitiveType.IP_ADDRESS in foundTypes)
        assertEquals(1, SensitiveRuleEngine.findMatches(ocrSample).count { it.type == SensitiveType.IP_ADDRESS })
    }

    @Test
    fun `ayni satirdaki Ad Soyad ve cok satirli Adres etiketleri dogru yakalanir`() {
        val lines = listOf(
            "Sipariş detayları",
            "Ad Soyad: Ahmet Örnek",
            "Teslimat Adresi:",
            "Örnek Mah. 12. Sok. No: 4",
            "Kadıköy / İstanbul",
            "Sipariş Durumu: Tamamlandı"
        )

        val matches = SensitiveRuleEngine.findLabeledMatches(lines)

        assertEquals(1, matches.count { it.type == SensitiveType.FULL_NAME && it.lineIndex == 1 })
        assertEquals(2, matches.count { it.type == SensitiveType.ADDRESS })
        assertTrue(matches.none { it.lineIndex == 5 })

        val nameMatch = matches.first { it.type == SensitiveType.FULL_NAME }
        assertEquals("Ahmet Örnek", lines[nameMatch.lineIndex].substring(nameMatch.charRange))
    }

    @Test
    fun `iki noktasiz alt alta yazilan Alici etiketi de yakalanir`() {
        val lines = listOf(
            "Alıcı",
            "Ayşe Yılmaz",
            "Kargo Firması: Örnek Kargo"
        )

        val matches = SensitiveRuleEngine.findLabeledMatches(lines)
        assertEquals(1, matches.size)
        assertEquals(SensitiveType.FULL_NAME, matches.first().type)
        assertEquals("Ayşe Yılmaz", lines[matches.first().lineIndex])
    }

    @Test
    fun `iki sutunlu etiket ve adres devam yardimcilari dogru calisir`() {
        assertEquals(SensitiveType.FULL_NAME, SensitiveRuleEngine.matchLabel("Ad Soyad"))
        assertEquals(SensitiveType.ADDRESS, SensitiveRuleEngine.matchLabel("Teslimat Adresi:"))
        assertTrue(SensitiveRuleEngine.isAddressContinuation("Kadıköy / İstanbul"))
        assertTrue(SensitiveRuleEngine.isAddressContinuation("Örnek Mah. 12. Sok. No: 4"))
        assertFalse(SensitiveRuleEngine.isNewFieldHeader("Örnek Mah. 12. Sok. No: 4"))
        assertFalse(SensitiveRuleEngine.isAddressContinuation("Sipariş Durumu: Tamamlandı"))
    }

    @Test
    fun `IBAN icindeki sifirlar yanlislikla kredi karti olarak isaretlenmez`() {
        val text = "IBAN: TR20 0000 0000 0000 0000 0000 01"
        val matches = SensitiveRuleEngine.findMatches(text)
        assertEquals(1, matches.count { it.type == SensitiveType.IBAN })
        assertTrue(matches.none { it.type == SensitiveType.CREDIT_CARD })
    }

    @Test
    fun `tum haneleri ayni sayilar Luhn kart numarasi sayilmaz`() {
        assertFalse(SensitiveRuleEngine.isValidLuhn("0000 0000 0000 0000"))
    }
}
