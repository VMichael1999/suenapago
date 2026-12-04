#!/usr/bin/env node
// Servidor de SuenaPago Web: sirve la página y hace de puente con la voz en la nube.
//
// La clave de Fish Audio / ElevenLabs se queda AQUÍ, leída del .env de la raíz del proyecto
// (o de variables de entorno): nunca llega al navegador. La página solo manda el texto y el código
// de la voz, y recibe el audio. Lo mismo que hace speech/CloudVoice.kt en la app.
//
//   node web/servidor.mjs              → http://localhost:8790
//   PORT=9000 HOST=0.0.0.0 node web/servidor.mjs
//
// Sin dependencias: solo Node 20+.
import { createServer } from "node:http";
import { readFile, writeFile, mkdir, readdir, stat, unlink, rename } from "node:fs/promises";
import { existsSync, readFileSync } from "node:fs";
import { createHash } from "node:crypto";
import { tmpdir } from "node:os";
import { join, normalize, extname, dirname, sep } from "node:path";
import { fileURLToPath } from "node:url";

const AQUI = dirname(fileURLToPath(import.meta.url));
const PUERTO = Number(process.env.PORT ?? 8790);
const HOST = process.env.HOST ?? "127.0.0.1";

// ───────────── Configuración: .env de la raíz + variables de entorno ─────────────

function leerEnv(ruta) {
  if (!existsSync(ruta)) return {};
  const out = {};
  for (const linea of readFileSync(ruta, "utf8").split(/\r?\n/)) {
    const m = linea.match(/^\s*([A-Z0-9_]+)\s*=\s*(.*?)\s*$/);
    if (m) out[m[1]] = m[2].replace(/^(['"])(.*)\1$/, "$2");
  }
  return out;
}
const env = { ...leerEnv(join(AQUI, "..", ".env")), ...process.env };
const FISH = (env.VOICE_PROVIDER ?? "fish").toLowerCase() !== "eleven";
const CLAVE = (FISH ? env.FISH_API_KEY : env.ELEVEN_API_KEY) ?? "";
const VOZ_POR_DEFECTO = env.VOICE_ID ?? "";

// ───────────── Voz en la nube (igual que CloudVoice.kt) ─────────────

const MAX_TEXTO = 300;
const MAX_CACHE = 300;
const PAUSA_MS = 15 * 60_000;          // tras quedarse sin créditos o con la clave mala
const POR_HORA = 120;                  // audios nuevos por hora y por dirección (los guardados no cuentan)
const CACHE = join(tmpdir(), "suenapago-voz");
let pausaHasta = 0;
const pedidos = new Map();             // ip → [marcas de tiempo]

/** Fish Audio: acepta el código solo, fish.audio/m/<código> o …?modelId=<código>. */
function idDeVoz(raw) {
  const t = String(raw ?? "").trim();
  if (!FISH) return t;
  const m = t.match(/[?&]modelId=([0-9a-fA-F]+)/);
  if (m) return m[1];
  return t.split("?")[0].replace(/\/+$/, "").split("/").pop();
}

const ERRORES = {
  401: "La clave no es válida", 403: "La clave no es válida",
  402: "Se acabaron los créditos del servicio de voz",
  400: "No se encontró esa voz", 404: "No se encontró esa voz", 422: "No se encontró esa voz",
  429: "Se acabó el límite de tu plan",
};

async function pedirAudio(voz, texto) {
  const url = FISH ? "https://api.fish.audio/v1/tts"
    : `https://api.elevenlabs.io/v1/text-to-speech/${encodeURIComponent(voz)}?output_format=mp3_44100_64`;
  const r = await fetch(url, {
    method: "POST",
    headers: {
      ...(FISH ? { Authorization: `Bearer ${CLAVE}` } : { "xi-api-key": CLAVE }),
      "Content-Type": "application/json", Accept: "audio/mpeg",
    },
    body: JSON.stringify(FISH ? { text: texto, reference_id: voz, format: "mp3" } : { text: texto, model_id: "eleven_multilingual_v2" }),
    signal: AbortSignal.timeout(12_000),
  });
  if (!r.ok) {
    if ([401, 402, 403, 429].includes(r.status)) pausaHasta = Date.now() + PAUSA_MS;
    throw Object.assign(new Error(ERRORES[r.status] ?? `El servicio respondió con error ${r.status}`), { codigo: r.status });
  }
  const audio = Buffer.from(await r.arrayBuffer());
  if (!audio.length) throw new Error("Audio vacío");
  pausaHasta = 0;
  return audio;
}

async function recortarCache() {
  const archivos = (await readdir(CACHE)).filter((f) => f.endsWith(".mp3"));
  if (archivos.length <= MAX_CACHE) return;
  const conFecha = await Promise.all(archivos.map(async (f) => ({ f, t: (await stat(join(CACHE, f))).mtimeMs })));
  conFecha.sort((a, b) => a.t - b.t).slice(0, archivos.length - MAX_CACHE).forEach(({ f }) => unlink(join(CACHE, f)).catch(() => {}));
}

function permitido(ip) {
  const ahora = Date.now();
  const lista = (pedidos.get(ip) ?? []).filter((t) => ahora - t < 3_600_000);
  if (lista.length >= POR_HORA) { pedidos.set(ip, lista); return false; }
  lista.push(ahora);
  pedidos.set(ip, lista);
  return true;
}

async function apiVoz(req, res) {
  if (req.method === "GET") return json(res, 200, { disponible: !!CLAVE, proveedor: FISH ? "fish" : "eleven", conVozPorDefecto: !!VOZ_POR_DEFECTO });
  if (req.method !== "POST") return json(res, 405, { error: "Método no permitido" });
  // Solo la propia página puede pedir audio (los navegadores mandan Origin; otro sitio no pasa).
  const origen = req.headers.origin;
  if (origen && new URL(origen).host !== req.headers.host) return json(res, 403, { error: "Origen no permitido" });
  if (!CLAVE) return json(res, 503, { error: "Este servidor no tiene clave de voz en el .env" });

  let cuerpo;
  try { cuerpo = JSON.parse(await leerCuerpo(req, 4096)); } catch { return json(res, 400, { error: "Pedido inválido" }); }
  const texto = String(cuerpo.texto ?? "").trim();
  const voz = idDeVoz(cuerpo.voz || VOZ_POR_DEFECTO);
  if (!texto || texto.length > MAX_TEXTO) return json(res, 400, { error: "Texto vacío o muy largo" });
  if (!/^[A-Za-z0-9_-]{1,80}$/.test(voz)) return json(res, 400, { error: "Código de voz inválido" });

  const nombre = createHash("sha256").update(`${voz}|${texto}`).digest("hex").slice(0, 40) + ".mp3";
  const ruta = join(CACHE, nombre);
  try {
    const guardado = await readFile(ruta);
    return audio(res, guardado);
  } catch { /* no estaba guardado */ }

  if (Date.now() < pausaHasta) return json(res, 503, { error: "Voz en la nube en pausa: sin créditos o clave mala. Se reintenta en unos minutos." });
  if (!permitido(req.socket.remoteAddress ?? "?")) return json(res, 429, { error: "Demasiados audios nuevos en una hora" });
  try {
    const mp3 = await pedirAudio(voz, texto);
    await mkdir(CACHE, { recursive: true });
    await writeFile(ruta + ".tmp", mp3);
    await rename(ruta + ".tmp", ruta);
    recortarCache().catch(() => {});
    return audio(res, mp3);
  } catch (e) {
    return json(res, e.codigo ? 502 : 504, { error: e.codigo ? e.message : "Sin conexión con el servicio de voz", codigo: e.codigo });
  }
}

// ───────────── HTTP ─────────────

function leerCuerpo(req, max) {
  return new Promise((ok, mal) => {
    let datos = "";
    req.on("data", (c) => { datos += c; if (datos.length > max) { mal(new Error("grande")); req.destroy(); } });
    req.on("end", () => ok(datos));
    req.on("error", mal);
  });
}

function json(res, estado, cuerpo) {
  res.writeHead(estado, { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store" });
  res.end(JSON.stringify(cuerpo));
}

function audio(res, buf) {
  res.writeHead(200, { "Content-Type": "audio/mpeg", "Content-Length": buf.length, "Cache-Control": "no-store" });
  res.end(buf);
}

const TIPOS = {
  ".html": "text/html; charset=utf-8", ".js": "text/javascript; charset=utf-8", ".mjs": "text/javascript; charset=utf-8",
  ".css": "text/css; charset=utf-8", ".png": "image/png", ".ttf": "font/ttf", ".webmanifest": "application/manifest+json",
};

async function estatico(req, res) {
  let ruta = decodeURIComponent(new URL(req.url, "http://x").pathname);
  if (ruta.endsWith("/")) ruta += "index.html";
  const archivo = normalize(join(AQUI, ruta));
  // Nada fuera de web/, ni el propio servidor, ni archivos ocultos.
  if (!archivo.startsWith(AQUI + sep) || archivo.includes(`${sep}.`) || archivo === fileURLToPath(import.meta.url) || !TIPOS[extname(archivo)]) {
    res.writeHead(404); return res.end("No encontrado");
  }
  try {
    const datos = await readFile(archivo);
    res.writeHead(200, { "Content-Type": TIPOS[extname(archivo)], "Cache-Control": "no-cache" });
    res.end(datos);
  } catch {
    res.writeHead(404); res.end("No encontrado");
  }
}

createServer((req, res) => {
  const ruta = new URL(req.url, "http://x").pathname;
  (ruta === "/api/voz" ? apiVoz(req, res) : estatico(req, res)).catch(() => { if (!res.headersSent) json(res, 500, { error: "Error interno" }); });
}).listen(PUERTO, HOST, () => {
  console.log(`SuenaPago Web en http://${HOST === "0.0.0.0" ? "localhost" : HOST}:${PUERTO}`);
  console.log(CLAVE ? `Voz en la nube: ${FISH ? "Fish Audio" : "ElevenLabs"} (clave leída del .env)` : "Voz en la nube: apagada (no hay clave en el .env)");
});
