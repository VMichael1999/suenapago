package pe.suenapago.core

import org.junit.Assert.assertEquals
import org.junit.Test

class SeenTrackerTest {

    private val now = 1_000_000L

    @Test fun avisoSimpleLuegoAgrupadoNoRepiteElAnterior() {
        // Caso real visto en el Samsung A70: Rosa (single) y luego el mismo aviso agrupado Rosa + Mia.
        val t = SeenTracker()
        assertEquals(listOf("rosa"), t.fresh("k", listOf("rosa"), single = true, whenTs = 1, now = now))
        assertEquals(listOf("mia"), t.fresh("k", listOf("rosa", "mia"), single = false, whenTs = 2, now = now))
    }

    @Test fun mismoAvisoRepublicadoNoSeRepite() {
        val t = SeenTracker()
        assertEquals(listOf("a"), t.fresh("k", listOf("a"), true, 5, now))
        assertEquals(emptyList<String>(), t.fresh("k", listOf("a"), true, 5, now))
    }

    @Test fun pagoIdenticoNuevoReemplazandoElAvisoSeAnuncia() {
        val t = SeenTracker()
        assertEquals(listOf("a"), t.fresh("k", listOf("a"), true, 5, now))
        assertEquals(listOf("a"), t.fresh("k", listOf("a"), true, 9, now))
        // y si luego Yape los agrupa (dos líneas iguales), no repite ninguno
        assertEquals(emptyList<String>(), t.fresh("k", listOf("a", "a"), false, 10, now))
    }

    @Test fun agrupadoCreciente() {
        val t = SeenTracker()
        assertEquals(listOf("a", "b"), t.fresh("k", listOf("a", "b"), false, 1, now).sorted())
        assertEquals(listOf("c"), t.fresh("k", listOf("a", "b", "c"), false, 2, now))
        assertEquals(emptyList<String>(), t.fresh("k", listOf("a", "b", "c"), false, 2, now))
    }

    @Test fun avisosDistintosSonIndependientes() {
        val t = SeenTracker()
        assertEquals(listOf("a"), t.fresh("k1", listOf("a"), true, 1, now))
        assertEquals(listOf("a"), t.fresh("k2", listOf("a"), true, 1, now))
    }

    @Test fun olvidarAlQuitarElAviso() {
        val t = SeenTracker()
        t.fresh("k", listOf("a"), true, 1, now)
        t.forget("k")
        assertEquals(listOf("a"), t.fresh("k", listOf("a"), true, 1, now))
    }

    @Test fun guardaYRecupera() {
        val t = SeenTracker()
        t.fresh("k", listOf("rosa"), true, 7, now)
        val back = SeenTracker.fromJson(t.toJson())
        assertEquals(emptyList<String>(), back.fresh("k", listOf("rosa"), true, 7, now))
        assertEquals(listOf("mia"), back.fresh("k", listOf("rosa", "mia"), false, 8, now))
    }
}
