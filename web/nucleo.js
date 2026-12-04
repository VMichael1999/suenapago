// Núcleo de SuenaPago Web: lo mismo que hace la app de Android (core/Pairing.kt, core/WireEvent.kt,
// core/Speech.kt), en JavaScript. Funciona en el navegador y en Node 20+ (para las pruebas).

export const SERVIDOR = "https://ntfy.sh";
const LARGO = 24;
const ALFABETO = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";

// ───────────── Código de vinculación ─────────────

/** Deja solo las 24 letras/números válidos; confunde 0→O, 1→I, 8→B como la app. null si no cuadra. */
export function limpiarCodigo(raw) {
  const c = String(raw).toUpperCase()
    .replace(/0/g, "O").replace(/1/g, "I").replace(/8/g, "B")
    .split("").filter((ch) => ALFABETO.includes(ch)).join("");
  return c.length === LARGO ? c : null;
}

export function normalizarServidor(raw) {
  let s = String(raw ?? "").trim().replace(/\/+$/, "");
  if (!s) return SERVIDOR;
  if (!/^https?:\/\//i.test(s)) s = "https://" + s;
  return s;
}

/** Acepta el código escrito (con o sin guiones) o el enlace del QR (suenapago://pair?c=…&s=…). */
export function leerEntrada(texto, servidor = SERVIDOR) {
  const t = String(texto).trim();
  if (/^suenapago:\/\//i.test(t)) {
    const q = new URLSearchParams(t.split("?")[1] ?? "");
    const codigo = limpiarCodigo(q.get("c") ?? "");
    return codigo ? { codigo, servidor: normalizarServidor(q.get("s") ?? servidor) } : null;
  }
  const codigo = limpiarCodigo(t);
  return codigo ? { codigo, servidor: normalizarServidor(servidor) } : null;
}

/** "ABCD-EFGH-…" para leerlo o dictarlo. */
export const codigoVisible = (c) => c.match(/.{1,4}/g).join("-");

// ───────────── Cifrado (igual que Pairing.kt) ─────────────

const sutil = globalThis.crypto.subtle;
const utf8 = new TextEncoder();

async function sha256(texto) {
  return new Uint8Array(await sutil.digest("SHA-256", utf8.encode(texto)));
}

const hex = (b) => Array.from(b, (x) => x.toString(16).padStart(2, "0")).join("");

export function base64UrlDecodificar(s) {
  const b64 = s.trim().replace(/-/g, "+").replace(/_/g, "/");
  const bin = atob(b64 + "=".repeat((4 - (b64.length % 4)) % 4));
  return Uint8Array.from(bin, (ch) => ch.charCodeAt(0));
}

export function base64UrlCodificar(b) {
  let bin = "";
  for (const x of b) bin += String.fromCharCode(x);
  return btoa(bin).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

/** Canal (topic) y llave AES-256-GCM que salen del código. El servidor nunca ve montos ni nombres. */
export async function crearVinculo({ codigo, servidor }) {
  const topic = "sp" + hex(await sha256(`suenapago-topic-v1|${codigo}`)).slice(0, 40);
  const llave = await sutil.importKey("raw", await sha256(`suenapago-key-v1|${codigo}`), "AES-GCM", false, ["encrypt", "decrypt"]);
  return { codigo, servidor, topic, llave };
}

/** null si el mensaje no fue cifrado con este código (otro emisor, basura, manipulado). */
export async function descifrar(vinculo, payload) {
  try {
    const b = base64UrlDecodificar(payload);
    if (b.length < 12 + 16) return null;
    const plano = await sutil.decrypt({ name: "AES-GCM", iv: b.slice(0, 12) }, vinculo.llave, b.slice(12));
    return new TextDecoder().decode(plano);
  } catch {
    return null;
  }
}

export async function cifrar(vinculo, texto) {
  const iv = globalThis.crypto.getRandomValues(new Uint8Array(12));
  const out = new Uint8Array(await sutil.encrypt({ name: "AES-GCM", iv }, vinculo.llave, utf8.encode(texto)));
  const todo = new Uint8Array(12 + out.length);
  todo.set(iv); todo.set(out, 12);
  return base64UrlCodificar(todo);
}

// ───────────── Evento que viaja del Emisor (igual que WireEvent.kt) ─────────────

const TIPOS = { pay: "pago", hidden: "oculto", test: "prueba", hb: "latido" };

export function leerEvento(json) {
  try {
    const o = JSON.parse(json);
    const tipo = TIPOS[o.t];
    if (!tipo || typeof o.id !== "string" || typeof o.ts !== "number") return null;
    return {
      tipo, id: o.id, ts: o.ts,
      dispositivo: o.d ?? "",
      centimos: Number(o.a ?? 0),
      nombre: o.n ?? "",
      codigo: o.c ?? null,
    };
  } catch {
    return null;
  }
}

// ───────────── Frases (igual que Speech.kt) ─────────────

export const FRASE_OCULTA = "Recibiste un nuevo Yape";
export const FRASE_PRUEBA = "Prueba de SuenaPago. La bocina está funcionando.";
export const HUECO_MONTO = "{monto}";
export const HUECO_NOMBRE = "{nombre}";

/** 500 → "5 soles" · 100 → "un sol" · 1250 → "12 soles con 50 céntimos" · 50 → "50 céntimos" */
export function montoEnPalabras(centimos) {
  const soles = Math.floor(centimos / 100);
  const cts = centimos % 100;
  const s = soles === 0 ? "" : soles === 1 ? "un sol" : `${soles} soles`;
  const c = cts === 0 ? "" : cts === 1 ? "un céntimo" : `${cts} céntimos`;
  if (!s && !c) return "0 soles";
  if (!s) return c;
  if (!c) return s;
  return `${s} con ${c}`;
}

/** modo: "nombre" (solo el primero) · "completo" · "ninguno" */
export function nombreHablado(nombre, modo) {
  const partes = String(nombre).trim().split(/\s+/).filter(Boolean);
  if (modo === "ninguno" || partes.length === 0) return null;
  return modo === "nombre" ? partes[0] : partes.join(" ");
}

function rellenar(plantilla, monto, nombre) {
  return plantilla.replace(/\{monto\}/gi, monto).replace(/\{nombre\}/gi, nombre ?? "").replace(/\s+/g, " ").trim();
}

/** opciones: { plantilla: "completa"|"corta"|"monto", nombre: "nombre"|"completo"|"ninguno", decirCodigo, propia } */
export function frasePara(centimos, nombre, codigo, opciones) {
  const monto = montoEnPalabras(centimos);
  const quien = nombreHablado(nombre, opciones.nombre);
  let base;
  if (opciones.propia?.trim()) base = rellenar(opciones.propia, monto, quien);
  else if (opciones.plantilla === "corta") base = quien ? `Yape de ${quien}, ${monto}` : `Yape, ${monto}`;
  else if (opciones.plantilla === "monto") base = `${monto} por Yape`;
  else base = quien ? `Recibiste un Yape de ${monto} de ${quien}` : `Recibiste un Yape de ${monto}`;
  return opciones.decirCodigo && codigo ? `${base}. Código ${codigo.split("").join(" ")}` : base;
}

/** "S/ 12.50" para mostrar en pantalla. */
export function dinero(centimos) {
  const soles = Math.floor(centimos / 100).toString().replace(/\B(?=(\d{3})+(?!\d))/g, ",");
  return `S/ ${soles}.${String(centimos % 100).padStart(2, "0")}`;
}
