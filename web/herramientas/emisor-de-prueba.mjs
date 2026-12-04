#!/usr/bin/env node
// Emisor de prueba: publica Yapes de mentira (cifrados igual que la app) para probar la web
// sin tocar una vinculación real.
//
//   node web/herramientas/emisor-de-prueba.mjs nuevo
//       → inventa un código nuevo para escribirlo en la web.
//   node web/herramientas/emisor-de-prueba.mjs CODIGO [--monto 12.50] [--nombre "Michael Prueba"]
//        [--tipo pago|oculto|prueba|latido] [--codigo 123] [--hace 0] [--servidor https://ntfy.sh]
//       → manda un evento a ese código. --hace N lo fecha N minutos atrás (más de 10 = no se anuncia).
import { webcrypto } from "node:crypto";
import { crearVinculo, cifrar, codigoVisible, leerEntrada, SERVIDOR } from "../nucleo.js";

const args = process.argv.slice(2);
const opcion = (nombre, base) => {
  const i = args.indexOf(`--${nombre}`);
  return i >= 0 && args[i + 1] !== undefined ? args[i + 1] : base;
};

if (!args[0] || args[0] === "nuevo") {
  const ABC = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
  const azar = webcrypto.getRandomValues(new Uint8Array(24));
  const codigo = Array.from(azar, (b) => ABC[b % 32]).join("");
  console.log(`Código de prueba: ${codigoVisible(codigo)}`);
  console.log(`Escríbelo en la web y luego: node web/herramientas/emisor-de-prueba.mjs ${codigo} --monto 5`);
  process.exit(0);
}

const datos = leerEntrada(args[0], opcion("servidor", SERVIDOR));
if (!datos) { console.error("Ese código no es válido (24 letras y números)."); process.exit(1); }

const tipo = { pago: "pay", oculto: "hidden", prueba: "test", latido: "hb" }[opcion("tipo", "pago")];
if (!tipo) { console.error("--tipo debe ser pago, oculto, prueba o latido."); process.exit(1); }

const evento = {
  v: 1, t: tipo, id: webcrypto.randomUUID(),
  ts: Date.now() - Number(opcion("hace", 0)) * 60_000,
  d: "Emisor de prueba",
};
if (tipo === "pay") {
  evento.a = Math.round(Number(opcion("monto", "5")) * 100);
  evento.n = opcion("nombre", "Michael Prueba");
  const cod = opcion("codigo", null);
  if (cod) evento.c = cod;
}

const vinculo = await crearVinculo(datos);
const r = await fetch(`${vinculo.servidor}/${vinculo.topic}`, { method: "POST", body: await cifrar(vinculo, JSON.stringify(evento)) });
if (!r.ok) { console.error(`El servidor respondió ${r.status}`); process.exit(1); }
console.log(`Enviado: ${JSON.stringify({ ...evento, id: undefined })}`);
