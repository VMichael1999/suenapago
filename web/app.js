// SuenaPago Web: hace de Bocina en el navegador. Escucha el canal cifrado del Emisor (ntfy, por SSE),
// descifra cada Yape y lo dice en voz alta con la voz del sistema (Web Speech API).
import {
  SERVIDOR, leerEntrada, limpiarCodigo, codigoVisible, crearVinculo, descifrar, leerEvento,
  frasePara, dinero, FRASE_OCULTA, FRASE_PRUEBA,
} from "./nucleo.js";

const $ = (s) => document.querySelector(s);

// ───────────── Memoria del navegador ─────────────

const cargar = (k, base) => {
  try { const v = localStorage.getItem("sp." + k); return v == null ? base : JSON.parse(v); } catch { return base; }
};
const guardar = (k, v) => localStorage.setItem("sp." + k, JSON.stringify(v));
const borrar = (k) => localStorage.removeItem("sp." + k);

const AJUSTES_BASE = {
  voz: "", velocidad: 1, repetir: 1, tono: true,
  plantilla: "completa", nombre: "completo", propia: "", decirCodigo: false,
  minimo: 0, pantalla: true,
  vozNube: "", // código o enlace de la voz en la nube; vacío = la del .env del servidor
};
let ajustes = { ...AJUSTES_BASE, ...cargar("ajustes", {}) };
const guardarAjustes = () => guardar("ajustes", ajustes);

let historial = cargar("historial", []); // [{ id, centimos, nombre, codigo, ts, anunciado, oculto }]
const DIAS_GUARDADOS = 30;
function guardarHistorial() {
  const limite = Date.now() - DIAS_GUARDADOS * 86_400_000;
  historial = historial.filter((h) => h.ts >= limite).slice(-1500);
  guardar("historial", historial);
}

// ───────────── Voz ─────────────

let audio = null;          // AudioContext para el tono
let activado = false;      // el navegador ya dejó hablar (hace falta un toque)
let cola = Promise.resolve();
const pausa = (ms) => new Promise((r) => setTimeout(r, ms));

function vocesEnEspanol() {
  return speechSynthesis.getVoices().filter((v) => v.lang?.toLowerCase().startsWith("es"));
}

// Voces "de personaje" de Apple (iPhone y Mac): suenan robóticas para anunciar plata.
const VOCES_RARAS = /^(eddy|flo|grandma|grandpa|reed|rocko|sandy|shelley|bad news|bahh|bells|boing|bubbles|cellos|good news|jester|organ|superstar|trinoids|whisper|wobble|zarvox)\b/i;
const ACENTOS = ["es-pe", "es-419", "es-us", "es-mx", "es-co", "es-cl", "es-ar", "es-es"];

/** La elegida en Ajustes o, si no, la que mejor suena para Perú: acento latino y voz natural. */
function vozActual() {
  const voces = vocesEnEspanol();
  const elegida = voces.find((v) => v.voiceURI === ajustes.voz);
  if (elegida) return elegida;
  const puntaje = (v) => {
    const acento = ACENTOS.indexOf(v.lang.toLowerCase().replace("_", "-"));
    return (VOCES_RARAS.test(v.name) ? 100 : 0)
      - (/(premium|enhanced|mejorada|natural|google)/i.test(v.name) ? 5 : 0)
      + (acento < 0 ? ACENTOS.length : acento);
  };
  return voces.sort((a, b) => puntaje(a) - puntaje(b))[0] ?? null;
}

/** Tiene que llamarse dentro de un toque del usuario (Safari y Chrome lo exigen). */
function desbloquearSonido() {
  try {
    audio ??= new (window.AudioContext || window.webkitAudioContext)();
    audio.resume();
  } catch { /* sin Web Audio: solo no habrá tono */ }
  reproductor.src = SILENCIO;
  reproductor.play().catch(() => {});
  if ("speechSynthesis" in window) {
    const u = new SpeechSynthesisUtterance(" ");
    u.volume = 0;
    speechSynthesis.speak(u);
  }
  activado = true;
  pintarEstado();
}

/** Tono corto de dos notas, como una caja registradora. */
function tono() {
  if (!audio) return;
  const t = audio.currentTime + 0.02;
  [[1318.5, 0], [1760, 0.1]].forEach(([f, d]) => {
    const o = audio.createOscillator();
    const g = audio.createGain();
    o.type = "sine";
    o.frequency.value = f;
    g.gain.setValueAtTime(0.0001, t + d);
    g.gain.exponentialRampToValueAtTime(0.3, t + d + 0.012);
    g.gain.exponentialRampToValueAtTime(0.0001, t + d + 0.4);
    o.connect(g).connect(audio.destination);
    o.start(t + d);
    o.stop(t + d + 0.45);
  });
}

function hablarUnaVez(texto) {
  return new Promise((listo) => {
    if (!("speechSynthesis" in window)) return listo();
    const u = new SpeechSynthesisUtterance(texto);
    const voz = vozActual();
    if (voz) u.voice = voz;
    u.lang = voz?.lang ?? "es-PE";
    u.rate = ajustes.velocidad;
    // Si el navegador nunca avisa que terminó, no dejar la cola trabada.
    const reloj = setTimeout(fin, 3000 + (texto.length * 110) / ajustes.velocidad);
    function fin() { clearTimeout(reloj); listo(); }
    u.onend = fin;
    u.onerror = fin;
    speechSynthesis.speak(u);
  });
}

// ───────────── Voz en la nube (como speech/CloudVoice.kt) ─────────────
// La clave vive en el servidor (web/servidor.mjs lee el .env). Aquí solo se manda el texto y el código
// de la voz. Cada frase se pide una vez y se guarda en el navegador; si falla, habla la voz del sistema.

const nube = { disponible: false, proveedor: "fish", conVozPorDefecto: false, error: null, ultima: null };
const CACHE_VOZ = "suenapago-voz";
const MAX_AUDIOS = 120;
const reproductor = new Audio();
reproductor.preload = "auto";
// 0,05 s de silencio: se toca en el primer toque para que iPhone deje reproducir después sin tocar.
const SILENCIO = "data:audio/wav;base64,UklGRrQBAABXQVZFZm10IBAAAAABAAEAQB8AAEAfAAABAAgAZGF0YZABAACAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgICA";

async function revisarNube() {
  try {
    const r = await fetch("api/voz", { cache: "no-store" });
    if (r.ok && r.headers.get("content-type")?.includes("json")) Object.assign(nube, await r.json());
  } catch { /* página publicada sin servidor: solo la voz del sistema */ }
}

async function claveAudio(texto) {
  const datos = new TextEncoder().encode(`${nube.proveedor}|${ajustes.vozNube.trim()}|${texto}`);
  const h = new Uint8Array(await crypto.subtle.digest("SHA-256", datos));
  return `/voz-guardada/${Array.from(h.slice(0, 20), (b) => b.toString(16).padStart(2, "0")).join("")}.mp3`;
}

/** El audio de [texto]: guardado en el navegador o pedido al servidor. null si no se pudo. */
async function audioDeLaNube(texto) {
  if (!nube.disponible || (!ajustes.vozNube.trim() && !nube.conVozPorDefecto)) return null;
  const clave = await claveAudio(texto);
  const cache = "caches" in window ? await caches.open(CACHE_VOZ).catch(() => null) : null;
  const guardado = await cache?.match(clave);
  if (guardado) { nube.error = null; return guardado.blob(); }
  try {
    const r = await fetch("api/voz", {
      method: "POST", headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ texto, voz: ajustes.vozNube.trim() }),
      signal: AbortSignal.timeout(14_000),
    });
    if (!r.ok) { nube.error = (await r.json().catch(() => ({}))).error ?? `Error ${r.status}`; return null; }
    const blob = await r.blob();
    nube.error = null;
    if (cache) {
      await cache.put(clave, new Response(blob, { headers: { "Content-Type": "audio/mpeg" } }));
      const claves = await cache.keys();
      for (const viejo of claves.slice(0, Math.max(0, claves.length - MAX_AUDIOS))) await cache.delete(viejo);
    }
    return blob;
  } catch {
    nube.error = "Sin conexión con el servicio de voz";
    return null;
  }
}

/** Reproduce el mp3; false si el navegador no lo dejó (y entonces habla la voz del sistema). */
async function reproducir(blob) {
  const url = URL.createObjectURL(blob);
  try {
    reproductor.src = url;
    reproductor.playbackRate = ajustes.velocidad;
    reproductor.preservesPitch = true;
    await reproductor.play();
    await new Promise((listo) => {
      const reloj = setTimeout(listo, ((reproductor.duration || 20) / ajustes.velocidad) * 1000 + 3000);
      reproductor.onended = reproductor.onerror = () => { clearTimeout(reloj); listo(); };
    });
    return true;
  } catch {
    return reproducirConWebAudio(blob);
  } finally {
    URL.revokeObjectURL(url);
  }
}

/** Plan B (iPhone a veces no deja un <audio> sin toque): Web Audio ya quedó habilitado con el primer toque. */
async function reproducirConWebAudio(blob) {
  try {
    if (!audio) return false;
    const buf = await audio.decodeAudioData(await blob.arrayBuffer());
    const src = audio.createBufferSource();
    src.buffer = buf;
    src.connect(audio.destination);
    await new Promise((listo) => { src.onended = listo; src.start(); });
    return true;
  } catch {
    return false;
  }
}

async function contarAudios() {
  if (!("caches" in window)) return 0;
  return (await (await caches.open(CACHE_VOZ)).keys()).length;
}

/** Encola un anuncio; la promesa se cumple cuando terminó de decirlo todas las veces. */
function decir(texto, { veces = 1, conTono = ajustes.tono } = {}) {
  cola = cola.then(async () => {
    const mp3 = await audioDeLaNube(texto);
    nube.ultima = mp3 ? "nube" : "sistema";
    if (conTono) { tono(); await pausa(380); }
    for (let i = 0; i < veces; i++) {
      if (i > 0) await pausa(700);
      if (mp3 && await reproducir(mp3)) continue;
      if (mp3) nube.ultima = "sistema";
      await hablarUnaVez(texto);
    }
  });
  return cola;
}

const opcionesFrase = () => ({
  plantilla: ajustes.plantilla, nombre: ajustes.nombre, propia: ajustes.propia, decirCodigo: ajustes.decirCodigo,
});

// ───────────── Conexión con el Emisor ─────────────

const RECIENTE_MS = 10 * 60_000;     // si llega más viejo, se registra sin anunciar (como la app)
const SILENCIO_MS = 100_000;         // ntfy manda "keepalive" cada ~45 s
const EMISOR_CALLADO_MS = 40 * 60_000;

let vinculo = null;
let fuente = null;
let conexion = "detenida";          // detenida · conectando · escuchando · reconectando · sininternet
let espera = 2000;
let reintento = null;
let ultimaSenal = 0;
let procesando = Promise.resolve();

function conectar() {
  cerrarConexion();
  if (!vinculo) return;
  const desde = cargar("ultimoId", null) ?? "2m";
  conexion = conexion === "escuchando" ? "reconectando" : (conexion === "detenida" ? "conectando" : conexion);
  pintarEstado();
  fuente = new EventSource(`${vinculo.servidor}/${vinculo.topic}/sse?since=${encodeURIComponent(desde)}`);
  const vivo = () => {
    ultimaSenal = Date.now();
    if (conexion !== "escuchando") { conexion = "escuchando"; espera = 2000; pintarEstado(); }
  };
  fuente.addEventListener("open", vivo);
  fuente.addEventListener("keepalive", vivo);
  fuente.onmessage = (e) => {
    vivo();
    // De a uno y en orden, aunque descifrar sea asíncrono.
    procesando = procesando.then(() => alLlegarMensaje(e.data)).catch(() => {});
  };
  fuente.onerror = () => {
    cerrarConexion();
    conexion = navigator.onLine === false ? "sininternet" : "reconectando";
    pintarEstado();
    reintento = setTimeout(conectar, espera);
    espera = Math.min(espera * 2, 30_000);
  };
}

function cerrarConexion() {
  clearTimeout(reintento);
  fuente?.close();
  fuente = null;
}

async function alLlegarMensaje(datos) {
  let o;
  try { o = JSON.parse(datos); } catch { return; }
  if (o.event !== "message" || typeof o.message !== "string") return;
  if (o.id) guardar("ultimoId", o.id);
  const plano = await descifrar(vinculo, o.message);
  const ev = plano && leerEvento(plano);
  if (ev) alLlegarEvento(ev);
}

function alLlegarEvento(ev) {
  guardar("emisorVisto", Date.now());
  if (ev.dispositivo) guardar("emisorNombre", ev.dispositivo);
  const edad = Date.now() - ev.ts;
  if (ev.tipo === "latido") { pintarEstado(); return; }
  if (ev.tipo === "prueba") {
    if (edad < 2 * 60_000) decir(FRASE_PRUEBA, { veces: 1 });
    pintarEstado();
    return;
  }
  if (historial.some((h) => h.id === ev.id)) return;
  const oculto = ev.tipo === "oculto";
  const anunciar = edad < RECIENTE_MS && (oculto || ev.centimos >= ajustes.minimo * 100);
  const entrada = { id: ev.id, centimos: ev.centimos, nombre: ev.nombre, codigo: ev.codigo, ts: ev.ts, anunciado: anunciar, oculto };
  historial.push(entrada);
  guardarHistorial();
  pintarDia(ev.id);
  if (anunciar) anunciarYape(entrada);
}

function textoDe(h) {
  return h.oculto ? FRASE_OCULTA : frasePara(h.centimos, h.nombre, h.codigo, opcionesFrase());
}

function anunciarYape(h) {
  const termino = decir(textoDe(h), { veces: ajustes.repetir });
  mostrarLlegada(h, termino);
}

// ───────────── Pantalla de llegada (igual que ui/LlegadaScreen.kt) ─────────────

const BASES_VU = [.20, .34, .26, .46, .30, .42, .24];

/** Arma la pantalla desde cero para que todas las animaciones vuelvan a empezar. */
function armarLlegada(h) {
  const desde = hoyInicio();
  const total = historial.filter((x) => x.ts >= desde).reduce((s, x) => s + (x.oculto ? 0 : x.centimos), 0);
  // Barras: base·0,6 → base + 0,54 (máx. 1), cada una 90 ms detrás de la anterior.
  const barras = BASES_VU.map((b, i) =>
    `<i style="--b:${b};--min:${(b * 0.6).toFixed(3)};--max:${Math.min(1, b + 0.54).toFixed(3)};--d:${(i * 0.09 - 1.2).toFixed(2)}s"></i>`).join("");
  const monedas = Array.from({ length: 7 }, (_, i) =>
    `<span class="moneda" style="left:${8 + i * 13 + (i % 2 ? 4 : -4)}%;--d:${120 + i * 110}ms"></span>`).join("");
  const monto = h.oculto
    ? `<p class="llegada-monto oculto"><small>S/</small> ?</p>`
    : `<p class="llegada-monto"><small>S/</small> ${dinero(h.centimos).replace("S/ ", "")}</p>`;
  const el = $("#llegada");
  el.classList.remove("saliendo");
  el.setAttribute("aria-label", textoDe(h));
  el.innerHTML = `<div class="aros" aria-hidden="true"><i></i><i></i><i></i></div>${monedas}
    <div class="llegada-contenido">
      <div class="vu" aria-hidden="true">${barras}</div>
      <div class="llegada-textos">
        <p class="ceja-llegada sube" style="--d:100ms">Te yapearon</p>
        ${monto}
        <p class="llegada-nombre sube" style="--d:220ms">${escapar(h.oculto ? "Contenido oculto" : h.nombre || "Sin nombre")}</p>
        <p class="llegada-pie sube" style="--d:320ms">${hora(h.ts)} · total de hoy ${dinero(total).replace("S/ ", "")}</p>
      </div>
    </div>`;
  el.hidden = false;
  // El monto va en una sola línea: si no cabe (montos grandes, pantallas angostas), se achica.
  const m = el.querySelector(".llegada-monto");
  const cabe = el.querySelector(".llegada-textos").clientWidth;
  for (let t = 96; m.scrollWidth > cabe && t > 40; t -= 4) m.style.fontSize = `${t - 4}px`;
}

let llegadaId = 0;
function cerrarLlegada() {
  const el = $("#llegada");
  if (el.hidden || el.classList.contains("saliendo")) return;
  llegadaId++;
  el.classList.add("saliendo");
  setTimeout(() => { if (el.classList.contains("saliendo")) { el.hidden = true; el.classList.remove("saliendo"); } }, 260);
}

async function mostrarLlegada(h, termino) {
  const yo = ++llegadaId;
  armarLlegada(h);
  const inicio = Date.now();
  // Se cierra cuando terminó de hablar (mínimo 2,5 s para leerlo; máximo 15 s pase lo que pase).
  await Promise.race([termino, pausa(15_000)]);
  await pausa(Math.max(0, 2500 - (Date.now() - inicio)));
  if (yo === llegadaId) cerrarLlegada();
}

// ───────────── Pantalla siempre encendida ─────────────

let candado = null;
async function mantenerPantalla() {
  if (!ajustes.pantalla || !vinculo || !("wakeLock" in navigator) || document.visibilityState !== "visible" || candado) return;
  try {
    candado = await navigator.wakeLock.request("screen");
    candado.addEventListener("release", () => { candado = null; });
  } catch { /* p. ej. modo ahorro de batería */ }
}
function soltarPantalla() { candado?.release(); candado = null; }

// ───────────── Pintar ─────────────

const hoyInicio = () => { const d = new Date(); d.setHours(0, 0, 0, 0); return d.getTime(); };
const hora = (ts) => new Date(ts).toLocaleTimeString("es-PE", { hour: "2-digit", minute: "2-digit", hour12: false });
const escapar = (s) => String(s).replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));

function pintarEstado() {
  const lampara = $("#lampara");
  const [estado, palabra] = !activado ? ["warn", "Sin sonido"]
    : conexion === "escuchando" ? ["ok", "Escuchando"]
    : conexion === "sininternet" ? ["bad", "Sin internet"]
    : conexion === "reconectando" ? ["warn", "Reconectando…"]
    : ["warn", "Conectando…"];
  lampara.dataset.estado = estado;
  lampara.querySelector("span").textContent = palabra;
  $("#activar").hidden = activado;

  const nombre = cargar("emisorNombre", "");
  const visto = cargar("emisorVisto", 0);
  $("#emisor").hidden = !nombre;
  if (nombre) $("#emisor span").textContent = `Conectado con ${nombre}`;

  const aviso = $("#aviso");
  if (activado && conexion === "sininternet") {
    aviso.hidden = false;
    $("#aviso-titulo").textContent = "Sin internet";
    $("#aviso-cuerpo").textContent = "Cuando vuelva la conexión se pondrá al día con los Yapes que lleguen.";
  } else if (activado && visto && Date.now() - visto > EMISOR_CALLADO_MS) {
    aviso.hidden = false;
    $("#aviso-titulo").textContent = "El celular con Yape no da señales";
    $("#aviso-cuerpo").textContent = `La última fue a las ${hora(visto)}. Revisa que tenga internet y SuenaPago abierto.`;
  } else {
    aviso.hidden = true;
  }
}

function pintarDia(nuevoId = null) {
  const desde = hoyInicio();
  const hoy = historial.filter((h) => h.ts >= desde).sort((a, b) => b.ts - a.ts);
  const total = hoy.reduce((s, h) => s + (h.oculto ? 0 : h.centimos), 0);
  $("#total-monto").textContent = dinero(total).replace("S/ ", "");
  $("#total-cuantos").textContent = hoy.length === 1 ? "1 Yape" : `${hoy.length} Yapes`;

  // Doce barras, una cada dos horas del día.
  const tramos = Array(12).fill(0);
  hoy.forEach((h) => { tramos[Math.floor(new Date(h.ts).getHours() / 2)] += h.oculto ? 0 : h.centimos; });
  const max = Math.max(...tramos, 1);
  $("#barras").innerHTML = tramos.map((v) =>
    `<i class="${v ? "con" : ""}" style="height:${v ? Math.max(18, (v / max) * 100) : 16}%"></i>`).join("");

  const ultimo = hoy[0];
  $("#ultimo").hidden = !ultimo;
  if (ultimo) {
    $("#ultimo").innerHTML = `<div><small>El último, ${hora(ultimo.ts)}</small><b>${escapar(ultimo.oculto ? "Yape (monto oculto)" : ultimo.nombre || "Sin nombre")}</b></div>
      <span class="mas">${ultimo.oculto ? "" : "+ " + dinero(ultimo.centimos).replace("S/ ", "")}</span>`;
  }
  $("#repetir").disabled = !ultimo;

  $("#vacio").hidden = hoy.length > 0;
  $("#lista").innerHTML = hoy.map((h) => {
    const nombre = h.oculto ? "Yape (monto oculto)" : h.nombre || "Sin nombre";
    const detalle = [hora(h.ts), h.codigo ? `cód. ${h.codigo}` : "", h.anunciado ? "" : "sin anunciar"].filter(Boolean).join(" · ");
    return `<li class="yape${h.anunciado ? "" : " callado"}${h.id === nuevoId ? " nuevo" : ""}">
      <span class="inicial" aria-hidden="true">${escapar((h.oculto ? "Y" : nombre).trim().charAt(0).toUpperCase() || "?")}</span>
      <span class="yape-texto"><b>${escapar(nombre)}</b><small>${escapar(detalle)}</small></span>
      <span class="yape-monto">${h.oculto ? "—" : "+ " + dinero(h.centimos).replace("S/ ", "")}</span></li>`;
  }).join("");
}

function mostrarVista() {
  $("#vista-vincular").hidden = !!vinculo;
  $("#vista-bocina").hidden = !vinculo;
  if (vinculo) { pintarEstado(); pintarDia(); }
}

// ───────────── Vincular ─────────────

function prepararVincular() {
  const campo = $("#codigo");
  const boton = $("#conectar");
  const error = $("#codigo-error");
  campo.addEventListener("input", () => {
    error.hidden = true;
    const v = campo.value;
    if (/^suenapago:/i.test(v.trim())) {
      boton.disabled = !leerEntrada(v);
      $("#contador").textContent = boton.disabled ? "0" : "24";
      return;
    }
    // Formato ABCD-EFGH-…: más fácil de comparar con lo que muestra el otro celular.
    const limpio = v.toUpperCase().replace(/0/g, "O").replace(/1/g, "I").replace(/8/g, "B").replace(/[^A-Z2-7]/g, "").slice(0, 24);
    const bonito = limpio.match(/.{1,4}/g)?.join("-") ?? "";
    if (bonito !== v) campo.value = bonito;
    $("#contador").textContent = limpio.length;
    boton.disabled = limpio.length !== 24;
  });

  $("#form-vincular").addEventListener("submit", async (e) => {
    e.preventDefault();
    const datos = leerEntrada(campo.value, $("#servidor").value || SERVIDOR);
    if (!datos) {
      error.textContent = "Ese código no está completo. Son 24 letras y números.";
      error.hidden = false;
      return;
    }
    desbloquearSonido(); // aprovechar este toque para que la página ya pueda hablar
    guardar("vinculo", datos);
    borrar("ultimoId");
    await empezar(datos);
  });
}

async function empezar(datos) {
  vinculo = await crearVinculo(datos);
  conexion = "detenida";
  mostrarVista();
  conectar();
  mantenerPantalla();
}

function desvincular() {
  if (!confirm("¿Desvincular este navegador?\n\nDejará de anunciar los Yapes hasta que escribas un código. Tu historial y tus ajustes se quedan guardados.")) return;
  cerrarConexion();
  soltarPantalla();
  ["vinculo", "ultimoId", "emisorNombre", "emisorVisto"].forEach(borrar);
  vinculo = null;
  conexion = "detenida";
  $("#ajustes").close();
  $("#codigo").value = "";
  $("#contador").textContent = "0";
  $("#conectar").disabled = true;
  mostrarVista();
}

// ───────────── Ajustes ─────────────

function llenarVoces() {
  const select = $("#a-voz");
  const voces = vocesEnEspanol();
  const auto = vozActual();
  select.innerHTML = `<option value="">Automática${auto && !ajustes.voz ? ` (${escapar(auto.name)})` : ""}</option>` +
    voces.map((v) => `<option value="${escapar(v.voiceURI)}">${escapar(v.name)} · ${escapar(v.lang)}</option>`).join("");
  select.value = voces.some((v) => v.voiceURI === ajustes.voz) ? ajustes.voz : "";
}

function prepararAjustes() {
  const dialogo = $("#ajustes");
  const enlazar = (sel, clave, leer = (el) => el.value) => {
    $(sel).addEventListener("change", (e) => { ajustes[clave] = leer(e.target); guardarAjustes(); pintarDia(); });
  };
  enlazar("#a-voz", "voz");
  enlazar("#a-plantilla", "plantilla");
  enlazar("#a-nombre", "nombre");
  enlazar("#a-propia", "propia", (el) => el.value.trim());
  enlazar("#a-tono", "tono", (el) => el.checked);
  enlazar("#a-codigo", "decirCodigo", (el) => el.checked);
  enlazar("#a-minimo", "minimo", (el) => Math.max(0, Number(el.value) || 0));
  $("#a-voz-nube").addEventListener("change", (e) => {
    ajustes.vozNube = e.target.value.trim();
    guardarAjustes();
    nube.error = null; nube.ultima = null;
    pintarNube();
  });
  $("#a-borrar-audios").addEventListener("click", async () => {
    if ("caches" in window) await caches.delete(CACHE_VOZ);
    await pintarNube("Listo, se borraron los audios guardados.");
  });
  $("#a-velocidad").addEventListener("input", (e) => {
    ajustes.velocidad = Number(e.target.value);
    $("#a-velocidad-valor").textContent = `${ajustes.velocidad.toFixed(1)}×`;
    guardarAjustes();
  });
  document.querySelectorAll('input[name="a-repetir"]').forEach((r) =>
    r.addEventListener("change", () => { ajustes.repetir = Number(r.value); guardarAjustes(); }));
  $("#a-pantalla").addEventListener("change", (e) => {
    ajustes.pantalla = e.target.checked;
    guardarAjustes();
    if (ajustes.pantalla) mantenerPantalla(); else soltarPantalla();
  });
  $("#fila-pantalla").hidden = !("wakeLock" in navigator);
  $("#a-probar").addEventListener("click", probarVoz);
  $("#desvincular").addEventListener("click", desvincular);

  $("#abrir-ajustes").addEventListener("click", () => {
    llenarVoces();
    $("#a-velocidad").value = ajustes.velocidad;
    $("#a-velocidad-valor").textContent = `${Number(ajustes.velocidad).toFixed(1)}×`;
    document.querySelectorAll('input[name="a-repetir"]').forEach((r) => { r.checked = Number(r.value) === ajustes.repetir; });
    $("#a-tono").checked = ajustes.tono;
    $("#a-plantilla").value = ajustes.plantilla;
    $("#a-nombre").value = ajustes.nombre;
    $("#a-propia").value = ajustes.propia;
    $("#a-codigo").checked = ajustes.decirCodigo;
    $("#a-minimo").value = ajustes.minimo;
    $("#a-pantalla").checked = ajustes.pantalla;
    $("#a-voz-nube").value = ajustes.vozNube;
    pintarNube();
    // Solo los extremos: el código completo sirve para escuchar los Yapes.
    const c = codigoVisible(vinculo.codigo).split("-");
    $("#a-vinculo").textContent = `${c[0]} … ${c[5]}`;
    $("#a-servidor").textContent = vinculo.servidor.replace(/^https?:\/\//, "");
    dialogo.showModal();
  });
  // Tocar fuera de la hoja la cierra.
  dialogo.addEventListener("click", (e) => { if (e.target === dialogo) dialogo.close(); });
}

/** Arma la parte "Voz en la nube" de Ajustes: solo aparece si el servidor tiene la clave en el .env. */
async function pintarNube(mensaje = null) {
  $("#grupo-nube").hidden = !nube.disponible;
  $("#titulo-nube").hidden = !nube.disponible;
  $("#a-voz-sistema").textContent = nube.disponible ? "Voz del navegador (si falla la nube)" : "Voz";
  if (!nube.disponible) return;
  const fish = nube.proveedor === "fish";
  $("#a-voz-nube-etiqueta").textContent = fish ? "Enlace o código de la voz" : "Identificador de la voz";
  $("#a-voz-nube").placeholder = nube.conVozPorDefecto ? "Vacío: la voz del .env" : fish ? "fish.audio/m/… o el código" : "Código de la voz";
  $("#a-proveedor").textContent = fish ? "Fish Audio" : "ElevenLabs";
  const estado = $("#a-nube-estado");
  estado.textContent = mensaje ?? nube.error ?? (nube.ultima === "nube" ? "Sonó con la voz en la nube." : "");
  estado.classList.toggle("error", !mensaje && !!nube.error);
  $("#a-borrar-audios").textContent = `Borrar audios guardados (${await contarAudios()})`;
}

async function probarVoz() {
  if (!activado) desbloquearSonido();
  if ($("#ajustes").open && nube.disponible) pintarNube("Probando…");
  await decir(frasePara(500, "Michael", null, opcionesFrase()), { veces: 1 });
  if ($("#ajustes").open) pintarNube();
}

// ───────────── Arranque ─────────────

async function iniciar() {
  prepararVincular();
  prepararAjustes();

  $("#boton-activar").addEventListener("click", () => {
    desbloquearSonido();
    decir("Listo. Te voy a avisar cuando llegue un Yape.", { veces: 1 });
  });
  $("#probar").addEventListener("click", probarVoz);
  $("#repetir").addEventListener("click", () => {
    if (!activado) desbloquearSonido();
    const ultimo = historial.filter((h) => h.ts >= hoyInicio()).sort((a, b) => b.ts - a.ts)[0];
    if (ultimo) anunciarYape(ultimo);
  });
  // Un toque en cualquier parte la cierra (en iPhone las barras de Safari tapan los bordes).
  $("#llegada").addEventListener("click", cerrarLlegada);

  if ("speechSynthesis" in window) speechSynthesis.addEventListener?.("voiceschanged", () => { if ($("#ajustes").open) llenarVoces(); });

  // Al volver a la pestaña: reconectar si la conexión murió mientras estaba oculta, y volver a pedir la pantalla.
  document.addEventListener("visibilitychange", () => {
    if (document.visibilityState !== "visible" || !vinculo) return;
    mantenerPantalla();
    if (!fuente || fuente.readyState === EventSource.CLOSED || Date.now() - ultimaSenal > SILENCIO_MS) conectar();
    pintarEstado();
    pintarDia();
  });
  addEventListener("online", () => { if (vinculo) conectar(); });
  addEventListener("offline", () => { if (vinculo) { conexion = "sininternet"; pintarEstado(); } });

  // Vigilante: conexión callada demasiado tiempo, cambio de día y emisor sin señales.
  setInterval(() => {
    if (!vinculo) return;
    if (fuente && conexion === "escuchando" && Date.now() - ultimaSenal > SILENCIO_MS) conectar();
    pintarEstado();
    pintarDia();
  }, 30_000);

  await revisarNube();
  const guardado = cargar("vinculo", null);
  if (guardado && limpiarCodigo(guardado.codigo)) await empezar(guardado);
  else mostrarVista();
}

iniciar();
