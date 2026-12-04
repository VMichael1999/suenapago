package pe.suenapago.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechAndPairingTest {

    @Test fun montosEnPalabras() {
        assertEquals("un sol", Speech.amountWords(100))
        assertEquals("5 soles", Speech.amountWords(500))
        assertEquals("12 soles con 50 céntimos", Speech.amountWords(1250))
        assertEquals("50 céntimos", Speech.amountWords(50))
        assertEquals("un sol con un céntimo", Speech.amountWords(101))
        assertEquals("20 céntimos", Speech.amountWords(20))
        assertEquals("un sol con 20 céntimos", Speech.amountWords(120))
        assertEquals("1500 soles", Speech.amountWords(150000))
        assertEquals("Recibiste un Yape de 20 céntimos de Ana", Speech.phraseFor(20, "Ana Lop", null, SpeechOptions(nameMode = NameMode.FIRST)))
    }

    @Test fun frases() {
        val o = SpeechOptions()
        assertEquals("Recibiste un Yape de 5 soles de Daniela Tor", Speech.phraseFor(500, "Daniela Tor", "482", o))
        assertEquals("Yape de Daniela Tor, 5 soles", Speech.phraseFor(500, "Daniela Tor", null, o.copy(template = SpeechTemplate.SHORT)))
        assertEquals("5 soles por Yape", Speech.phraseFor(500, "Daniela Tor", null, o.copy(template = SpeechTemplate.AMOUNT_ONLY)))
        assertEquals("Recibiste un Yape de 5 soles", Speech.phraseFor(500, "Daniela Tor", null, o.copy(nameMode = NameMode.NONE)))
        assertEquals("Recibiste un Yape de 5 soles de Daniela", Speech.phraseFor(500, "Daniela Tor", null, o.copy(nameMode = NameMode.FIRST)))
        assertEquals("Yape de Daniela, 5 soles", Speech.phraseFor(500, "Daniela  Tor ", null, o.copy(template = SpeechTemplate.SHORT, nameMode = NameMode.FIRST)))
        assertEquals(
            "Recibiste un Yape de 5 soles de Daniela Tor. Código 4 8 2",
            Speech.phraseFor(500, "Daniela Tor", "482", o.copy(sayCode = true))
        )
    }

    @Test fun nombreHablado() {
        assertEquals("Daniela", Speech.spokenName("Daniela Tor", NameMode.FIRST))
        assertEquals("Daniela Tor", Speech.spokenName("Daniela Tor", NameMode.FULL))
        assertEquals("María José Cas", Speech.spokenName("María José Cas", NameMode.FULL))
        assertNull(Speech.spokenName("Daniela Tor", NameMode.NONE))
        assertNull(Speech.spokenName("  ", NameMode.FIRST))
    }

    @Test fun formatoDinero() {
        assertEquals("S/ 5.00", Speech.money(500))
        assertEquals("S/ 1,250.50", Speech.money(125050))
    }

    @Test fun cifradoIdaYVuelta() {
        val p = Pairing.generate()
        val msg = WireEvent(WireEvent.Type.PAYMENT, "abc", 1L, "Moto G", 500, "Daniela Tor", "482").toJson()
        val enc = p.encrypt(msg)
        assertTrue(!enc.contains("Daniela"))
        assertEquals(msg, p.decrypt(enc))
        assertEquals(WireEvent.fromJson(msg)?.sender, "Daniela Tor")
    }

    /** Vector generado por la versión web (web/nucleo.js): la app debe descifrarlo igual. */
    @Test fun compatibleConLaWeb() {
        val p = Pairing("ABCDEFGHIJKLMNOPQRSTUVWX", Pairing.DEFAULT_SERVER)
        assertEquals("spcad768afd5d5475492de29795545cb02d51d8c00", p.topic)
        val web = "8YOFpbLMjFCYW0KNqisNT6v7DhhAVYNl__OwVQve0viLxYCpuiGzl__X62IHoAyH3oEZ8IKSILUStKTQNIDjH-QexD_1TJwuEneLjgbDYQK35b-eomFkyVzl9F-ekVNFrUWdZFgpQ3J2fUk"
        assertEquals("""{"v":1,"t":"pay","id":"web-1","ts":1700000000000,"a":1250,"n":"Michael Prueba"}""", p.decrypt(web))
    }

    @Test fun otroCodigoNoDescifra() {
        val a = Pairing.generate(); val b = Pairing.generate()
        assertNotEquals(a.topic, b.topic)
        assertNull(b.decrypt(a.encrypt("hola")))
        assertNull(a.decrypt("basura"))
    }

    @Test fun parseQrYCodigoManual() {
        val p = Pairing.generate("https://mi-servidor.pe/")
        assertEquals("https://mi-servidor.pe", p.server)
        val fromQr = Pairing.parse(p.toUri())
        assertEquals(p, fromQr)
        val manual = Pairing.parse(p.displayCode().lowercase(), "mi-servidor.pe")
        assertNotNull(manual)
        assertEquals(p.code, manual!!.code)
        assertEquals(p.topic, manual.topic)
        assertNull(Pairing.parse("ABC"))
    }

    @Test fun topicValidoParaNtfy() {
        val t = Pairing.generate().topic
        assertTrue(t.length <= 64 && t.all { it.isLetterOrDigit() })
    }
}

class CustomPhraseTest {
    @org.junit.Test fun frasePropia() {
        val o = SpeechOptions(custom = "insecto recibiste un yape de {monto} de {nombre}")
        org.junit.Assert.assertEquals("insecto recibiste un yape de 5 soles de Michael", Speech.phraseFor(500, "Michael", null, o))
        org.junit.Assert.assertEquals("insecto recibiste un yape de 5 soles de", Speech.phraseFor(500, "Michael", null, o.copy(nameMode = NameMode.NONE)))
    }
}
