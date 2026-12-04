// Pruebas del núcleo web, espejo de SpeechAndPairingTest.kt: la web y la app deben decir y descifrar lo mismo.
//   node --test web/herramientas/pruebas.mjs
import { test } from "node:test";
import assert from "node:assert/strict";
import {
  montoEnPalabras, frasePara, nombreHablado, dinero, leerEntrada, limpiarCodigo, codigoVisible,
  crearVinculo, cifrar, descifrar, leerEvento,
} from "../nucleo.js";

const base = { plantilla: "completa", nombre: "completo", propia: "", decirCodigo: false };

test("montos en palabras", () => {
  assert.equal(montoEnPalabras(100), "un sol");
  assert.equal(montoEnPalabras(500), "5 soles");
  assert.equal(montoEnPalabras(1250), "12 soles con 50 céntimos");
  assert.equal(montoEnPalabras(50), "50 céntimos");
  assert.equal(montoEnPalabras(101), "un sol con un céntimo");
  assert.equal(montoEnPalabras(150000), "1500 soles");
  assert.equal(frasePara(20, "Ana Lop", null, { ...base, nombre: "nombre" }), "Recibiste un Yape de 20 céntimos de Ana");
});

test("frases", () => {
  assert.equal(frasePara(500, "Daniela Tor", "482", base), "Recibiste un Yape de 5 soles de Daniela Tor");
  assert.equal(frasePara(500, "Daniela Tor", null, { ...base, plantilla: "corta" }), "Yape de Daniela Tor, 5 soles");
  assert.equal(frasePara(500, "Daniela Tor", null, { ...base, plantilla: "monto" }), "5 soles por Yape");
  assert.equal(frasePara(500, "Daniela Tor", null, { ...base, nombre: "ninguno" }), "Recibiste un Yape de 5 soles");
  assert.equal(frasePara(500, "Daniela  Tor ", null, { ...base, plantilla: "corta", nombre: "nombre" }), "Yape de Daniela, 5 soles");
  assert.equal(frasePara(500, "Daniela Tor", "482", { ...base, decirCodigo: true }), "Recibiste un Yape de 5 soles de Daniela Tor. Código 4 8 2");
  assert.equal(frasePara(500, "Michael Val", null, { ...base, propia: "Insecto, recibiste {monto} de {NOMBRE}" }), "Insecto, recibiste 5 soles de Michael Val");
  assert.equal(frasePara(500, "Michael", null, { ...base, nombre: "ninguno", propia: "Llegaron {monto} de {nombre} ya" }), "Llegaron 5 soles de ya");
});

test("nombre hablado y dinero", () => {
  assert.equal(nombreHablado("María José Cas", "completo"), "María José Cas");
  assert.equal(nombreHablado("  ", "nombre"), null);
  assert.equal(dinero(500), "S/ 5.00");
  assert.equal(dinero(125050), "S/ 1,250.50");
});

test("código escrito y enlace del QR", () => {
  assert.equal(limpiarCodigo("abcd-efgh-ijkl-mnop-qrst-uvwx"), "ABCDEFGHIJKLMNOPQRSTUVWX");
  assert.equal(limpiarCodigo("0BCD EFGH IJKL MNOP QRST UVW1"), "OBCDEFGHIJKLMNOPQRSTUVWI");
  assert.equal(limpiarCodigo("ABCD"), null);
  assert.deepEqual(leerEntrada("suenapago://pair?c=ABCDEFGHIJKLMNOPQRSTUVWX&s=https%3A%2F%2Fmi.servidor%2F"),
    { codigo: "ABCDEFGHIJKLMNOPQRSTUVWX", servidor: "https://mi.servidor" });
  assert.equal(codigoVisible("ABCDEFGHIJKLMNOPQRSTUVWX"), "ABCD-EFGH-IJKL-MNOP-QRST-UVWX");
});

test("descifra lo que cifra la app (mismo vector que compatibleConLaWeb en Kotlin)", async () => {
  const v = await crearVinculo({ codigo: "ABCDEFGHIJKLMNOPQRSTUVWX", servidor: "https://ntfy.sh" });
  assert.equal(v.topic, "spcad768afd5d5475492de29795545cb02d51d8c00");
  const deLaWeb = "8YOFpbLMjFCYW0KNqisNT6v7DhhAVYNl__OwVQve0viLxYCpuiGzl__X62IHoAyH3oEZ8IKSILUStKTQNIDjH-QexD_1TJwuEneLjgbDYQK35b-eomFkyVzl9F-ekVNFrUWdZFgpQ3J2fUk";
  const ev = leerEvento(await descifrar(v, deLaWeb));
  assert.deepEqual(ev, { tipo: "pago", id: "web-1", ts: 1700000000000, dispositivo: "", centimos: 1250, nombre: "Michael Prueba", codigo: null });
  const otro = await crearVinculo({ codigo: "BBCDEFGHIJKLMNOPQRSTUVWX", servidor: "https://ntfy.sh" });
  assert.equal(await descifrar(otro, deLaWeb), null);
  assert.equal(await descifrar(v, await cifrar(v, "hola")), "hola");
});
