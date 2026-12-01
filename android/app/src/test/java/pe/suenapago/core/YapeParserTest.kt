package pe.suenapago.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YapeParserTest {

    private fun pay(text: String): ParseResult.Payment {
        val r = YapeParser.parse(text)
        assertTrue("Se esperaba pago para: $text, salió $r", r is ParseResult.Payment)
        return r as ParseResult.Payment
    }

    @Test fun formatoClasicoConCodigo() {
        val p = pay("Confirmación de Pago | Yape! Daniela Tor te envió un pago por S/ 5. El cód. de seguridad es: 482")
        assertEquals(500, p.amountCents)
        assertEquals("Daniela Tor", p.sender)
        assertEquals("482", p.securityCode)
    }

    @Test fun tituloYCuerpoSinSeparador() {
        val p = pay("Confirmación de Pago Yape! DANIELA TOR te envió un pago por S/ 5")
        assertEquals("Daniela Tor", p.sender)
    }

    @Test fun conCentimos() {
        assertEquals(1250, pay("Yape! Jorge Qui te envió un pago por S/ 12.50").amountCents)
        assertEquals(1250, pay("Jorge Qui te envió un pago por S/12,5").amountCents)
        assertEquals(5, pay("Ana te envió un pago por S/ 0.05").amountCents)
    }

    // Formatos REALES de Yape 3.70.1 (Samsung A16, Android 15, 30/11/2026). Nombres ficticios.
    @Test fun formatoRealConAsteriscoYCodigo() {
        val p = pay("Daniela Tor* te envió un pago por S/ 4. El cód. de seguridad es: 431")
        assertEquals(400, p.amountCents)
        assertEquals("Daniela Tor", p.sender)
        assertEquals("431", p.securityCode)
        assertEquals(240, pay("Ana Sei* te envió un pago por S/ 2.4. El cód. de seguridad es: 260").amountCents)
        assertEquals(50, pay("Luis Ast* te envió un pago por S/ 0.5. El cód. de seguridad es: 088").amountCents)
        assertEquals(1430, pay("Rosa Mon* te envió un pago por S/ 14.3. El cód. de seguridad es: 040").amountCents)
        assertEquals("Rosa Mon", pay("Confirmación de Pago Rosa Mon* te envió un pago por S/ 1. El cód. de seguridad es: 040").sender)
    }

    @Test fun formatoRealYapeNombreCompletoSinCodigo() {
        val a = pay("Yape! Maria Elena Perez Del campo te envió un pago por S/ 5.5")
        assertEquals(550, a.amountCents)
        assertEquals("Maria Elena Perez Del Campo", a.sender)
        assertEquals(null, a.securityCode)
        assertEquals("Ana Maria Huaman", pay("Yape! ANA MARIA HUAMAN te envió un pago por S/ 100").sender)
        assertEquals("Rosa Elena Turpo Gomez", pay("Yape! Rosa elena  Turpo Gomez te envió un pago por S/ 3").sender)
    }

    @Test fun centimos() {
        // En Perú: 1 sol = 100 céntimos. Por Yape se puede enviar menos de un sol.
        assertEquals(20, pay("Yape! Ana Lop te envió un pago por S/ 0.20").amountCents)
        assertEquals(20, pay("Yape! Ana Lop te envió un pago por S/ 0.2").amountCents)
        assertEquals(10, pay("Yape! Ana Lop te envió un pago por S/0.10. El cód. de seguridad es: 123").amountCents)
        assertEquals(50, pay("Yape! Ana Lop te envió un pago por S/ .50").amountCents)
        assertEquals(1, pay("Yape! Ana Lop te envió un pago por S/ 0.01").amountCents)
        assertEquals(120, pay("Yape! Ana Lop te envió un pago por S/ 1.20").amountCents)
        assertEquals(99, pay("Ana Lop te envió un pago por S/ 0,99").amountCents)
    }

    @Test fun montosGrandes() {
        assertEquals(150000, pay("Yape! Luis Paz te envió un pago por S/ 1500").amountCents)
        assertEquals(150050, pay("Yape! Luis Paz te envió un pago por S/ 1500.50").amountCents)
        assertEquals(200000, pay("Yape! Luis Paz te envió un pago por S/ 2,000.00").amountCents)
        assertEquals(50000, pay("Yape! Luis Paz te envió un pago por S/ 500").amountCents)
        assertEquals(1000, pay("Luis Paz te envió un pago por PEN 10.00").amountCents)
    }

    @Test fun milesConComa() {
        assertEquals(125000, pay("Pedro Ram te envió un pago por S/ 1,250.00").amountCents)
        assertEquals(125000, pay("Pedro Ram te envió un pago por S/ 1.250,00").amountCents)
        assertEquals(125000, pay("Pedro Ram te envió un pago por S/ 1,250").amountCents)
    }

    @Test fun variantesDeVerbo() {
        assertEquals("Luis Paz", pay("Luis Paz te yapeó S/ 20").sender)
        assertEquals(2000, pay("Luis Paz te yapeo S/. 20").amountCents)
        assertEquals("María Cas", pay("María Cas te transfirió S/ 3").sender)
        assertEquals(300, pay("María Cas te ha enviado un pago por S/ 3").amountCents)
    }

    @Test fun recibisteDe() {
        val a = pay("Recibiste un yapeo de S/ 8.00 de Rosa Hua")
        assertEquals(800, a.amountCents); assertEquals("Rosa Hua", a.sender)
        val b = pay("Recibiste un yapeo de Rosa Hua por S/ 8")
        assertEquals(800, b.amountCents); assertEquals("Rosa Hua", b.sender)
    }

    @Test fun solicitudSeIgnora() {
        val r = YapeParser.parse("Yape! Rosa Hua te solicita un pago de S/ 30")
        assertTrue(r is ParseResult.Ignored)
    }

    @Test fun pagoPropioSeIgnora() {
        assertTrue(YapeParser.parse("Yapeaste S/ 10 a Carlos Men") is ParseResult.Ignored)
    }

    @Test fun contenidoOculto() {
        assertEquals(ParseResult.HiddenContent, YapeParser.parse("Sensitive notification content hidden"))
        assertEquals(ParseResult.HiddenContent, YapeParser.parse("Contenido de la notificación sensible oculto"))
        assertEquals(ParseResult.HiddenContent, YapeParser.parse("Se ocultó el contenido de la notificación"))
        assertEquals(ParseResult.HiddenContent, YapeParser.parse("Content hidden"))
    }

    @Test fun promocionNoEsPago() {
        assertEquals(ParseResult.Unknown, YapeParser.parse("¡Yape te regala promociones este fin de semana!"))
        assertEquals(ParseResult.Unknown, YapeParser.parse(""))
        assertEquals(ParseResult.Unknown, YapeParser.parse(null))
    }

    @Test fun montoCero() {
        assertEquals(ParseResult.Unknown, YapeParser.parse("Ana te envió un pago por S/ 0"))
    }

    @Test fun parseAmount() {
        assertEquals(500L, YapeParser.parseAmountCents("5"))
        assertEquals(550L, YapeParser.parseAmountCents("5.5"))
        assertEquals(100000L, YapeParser.parseAmountCents("1 000"))
        assertNull(YapeParser.parseAmountCents(""))
    }
}
