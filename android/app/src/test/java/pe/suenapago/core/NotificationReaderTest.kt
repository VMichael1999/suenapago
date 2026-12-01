package pe.suenapago.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationReaderTest {

    @Test fun avisoSimple() {
        val (pays, _) = NotificationReader.paymentsIn(
            NotificationParts(title = "Confirmación de Pago", text = "Yape! Daniela Tor te envió un pago por S/ 0.20. El cód. de seguridad es: 482")
        )
        assertEquals(1, pays.size)
        assertEquals(20, pays[0].amountCents)
        assertEquals("Daniela Tor", pays[0].sender)
    }

    @Test fun nombreEnElTitulo() {
        val (pays, _) = NotificationReader.paymentsIn(NotificationParts(title = "Luis Paz", text = "Te envió un pago por S/ 1"))
        assertEquals(1, pays.size)
        assertEquals("Luis Paz", pays[0].sender)
        assertEquals(100, pays[0].amountCents)
    }

    @Test fun avisoAgrupadoInbox() {
        // Yape actualiza el mismo aviso con una línea por pago.
        val (pays, _) = NotificationReader.paymentsIn(
            NotificationParts(
                title = "2 pagos recibidos",
                text = "Tienes 2 pagos nuevos",
                lines = listOf(
                    "Yape! Ana Lop te envió un pago por S/ 0.20",
                    "Yape! Luis Paz te envió un pago por S/ 1",
                ),
            )
        )
        assertEquals(listOf(20L, 100L), pays.map { it.amountCents })
    }

    @Test fun avisoAgrupadoTextoLargo() {
        val (pays, _) = NotificationReader.paymentsIn(
            NotificationParts(
                title = "Yape",
                text = "2 pagos",
                big = "Ana Lop te envió un pago por S/ 0.20\nLuis Paz te envió un pago por S/ 1500",
            )
        )
        assertEquals(listOf(20L, 150000L), pays.map { it.amountCents })
    }

    @Test fun mensajes() {
        val (pays, _) = NotificationReader.paymentsIn(
            NotificationParts(title = "Yape", messages = listOf("Ana Lop te envió un pago por S/ 5", "Ana Lop te envió un pago por S/ 5"))
        )
        assertEquals(2, pays.size) // dos pagos iguales siguen siendo dos pagos
    }

    @Test fun ocultoYDesconocido() {
        assertEquals(ParseResult.HiddenContent, NotificationReader.paymentsIn(NotificationParts(title = "Yape", text = "Sensitive notification content hidden")).second)
        val (pays, sum) = NotificationReader.paymentsIn(NotificationParts(title = "Yape", text = "¡Aprovecha las promociones!"))
        assertTrue(pays.isEmpty())
        assertEquals(ParseResult.Unknown, sum)
    }

    @Test fun solicitudNoEsPago() {
        val (pays, sum) = NotificationReader.paymentsIn(NotificationParts(title = "Yape", text = "Rosa Hua te solicita un pago de S/ 30"))
        assertTrue(pays.isEmpty())
        assertTrue(sum is ParseResult.Ignored)
    }
}
