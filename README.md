<div align="center">

<img src="docs/icon-512.png" width="124" height="124" alt="Ícono 3D de SuenaPago" />

# SuenaPago

**App Android que anuncia en voz alta cada Yape que recibes.**

![Kotlin](https://img.shields.io/badge/Kotlin-2.x-7F52FF?logo=kotlin&logoColor=white)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-UI-4285F4?logo=jetpackcompose&logoColor=white)
![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?logo=android&logoColor=white)
![Target](https://img.shields.io/badge/targetSdk-35-3DDC84)
![TTS](https://img.shields.io/badge/voz-Text--to--Speech-orange)
![Tests](https://img.shields.io/badge/tests-unitarios-success)
![Version](https://img.shields.io/badge/version-0.5.2-blue)

</div>

---

App Android que anuncia en voz alta cada Yape que recibes. Puede leerlos en el mismo celular donde está Yape o enviarlos a otro celular que funciona como **bocina**.

> "Recibiste un Yape de 5 soles de Michael"

SuenaPago no es una app oficial de Yape ni del BCP. "SuenaPago" es un nombre de trabajo: no uses el nombre ni el logo de Yape si la publicas.

---

## Capturas

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/01-bienvenida.png" width="200" alt="Bienvenida" /><br /><sub><b>Bienvenida</b><br />una sola pregunta</sub></td>
    <td align="center"><img src="docs/screenshots/02-paso-configuracion.png" width="200" alt="Configuración paso a paso" /><br /><sub><b>Paso a paso</b><br />un paso a la vez</sub></td>
    <td align="center"><img src="docs/screenshots/03-hoy-bocina.png" width="200" alt="Pantalla Hoy de la bocina" /><br /><sub><b>Hoy</b><br />total del día y acciones</sub></td>
    <td align="center"><img src="docs/screenshots/05-llegada.png" width="200" alt="Llegada de un Yape" /><br /><sub><b>Llegada</b><br />cuando suena un Yape</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/04-mostrador.png" width="200" alt="Modo mostrador" /><br /><sub><b>Mostrador</b><br />el total, grande</sub></td>
    <td align="center"><img src="docs/screenshots/06-historial.png" width="200" alt="Historial" /><br /><sub><b>Historial</b><br />por día</sub></td>
    <td align="center"><img src="docs/screenshots/09-frase-personalizada.png" width="200" alt="Frase personalizada" /><br /><sub><b>Tu propia frase</b><br />con {monto} y {nombre}</sub></td>
    <td align="center"><img src="docs/screenshots/10-voz.png" width="200" alt="Voz en la nube" /><br /><sub><b>Voz</b><br />cambiable</sub></td>
  </tr>
</table>

**Celular con Yape (Emisor)**, desde un Motorola:

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/13-emisor-todo-listo.png" width="200" alt="Emisor: todo listo" /><br /><sub><b>Todo listo</b><br />el Emisor activo</sub></td>
    <td align="center"><img src="docs/screenshots/11-emisor-ajustes.png" width="200" alt="Ajustes del Emisor" /><br /><sub><b>Ajustes</b><br />cómo se escucha</sub></td>
    <td align="center"><img src="docs/screenshots/12-emisor-voz.png" width="200" alt="Voz en el Emisor" /><br /><sub><b>Voz</b><br />código de la voz</sub></td>
  </tr>
</table>

Los datos de las capturas son ficticios o están recortados: del celular con Yape solo se muestran pantallas sin nombres ni montos reales.

---

## Instalar

El APK **no está en el repositorio**: se compila desde el código (ver [Compilar desde el código](#compilar-desde-el-código)). Está firmado con la llave propia de SuenaPago y optimizado con R8.

1. Copia el APK a cada celular Android (Android 8 o superior).
2. Ábrelo y permite "Instalar apps desconocidas" cuando el celular lo pida.

O desde la Mac, con el celular conectado por USB y la depuración USB activada:

```bash
adb install -r android/app/build/outputs/apk/release/app-release.apk
```

> **Actualizar:** se instala encima y conserva todo si se firma con la misma llave. Si tenías una versión de prueba por USB, desinstálala primero: estaba firmada con otra llave.

## Usar

Desde la versión 0.5.0 la app **guía paso a paso**. Primero pregunta "¿En este celular tienes Yape?". Luego muestra un solo paso a la vez, con un botón grande y ayuda si algo no deja:
- **Celular con Yape:** 1) permitir ver los avisos de Yape, 2) que nunca se apague, 3) ajuste especial de la marca (Samsung, Xiaomi…), 4) probar el sonido.
- **Bocina:** 1) escanear el código del celular con Yape, 2) que nunca se apague, 3) ajuste de la marca, 4) probar el sonido.

Cuando todo está listo aparece **"Todo listo"** (o "Escuchando" en la bocina) y los Yapes del día. Todo viene con los valores recomendados.

**Ajustes simples:** qué nombre decir, cuántas veces (1, 2 o 3) y velocidad (Lenta, Normal, Rápida). Lo técnico está en **"Opciones avanzadas"**, cerrado, con aviso y con "Restablecer valores recomendados".

Detalle de cada pantalla:

### Celular con Yape (Emisor)
1. Abre SuenaPago y elige **Emisor**. Este celular **habla por defecto** ("Hablar en este celular": activado), pero en cuanto abres **"Vincular bocina"** (paso 4) se apaga solo para que el Yape no suene doble: en el celular con Yape y en la bocina. Puedes volver a activarlo con el interruptor de esa pantalla o en Ajustes.
2. En la lista de control toca **Activar** en "Acceso a notificaciones" y enciende SuenaPago.
   - **Si el interruptor sale gris o bloqueado** (pasa en Android 13+ cuando el APK se instala desde WhatsApp, un navegador o el gestor de archivos): toca **Abrir app** en la fila "¿El interruptor sale gris?", luego **⋮** (arriba a la derecha) y **Permitir ajustes restringidos**. Vuelve y toca Activar.
   - En la lista de control, **"Voz en español"** debe estar en verde. Si no, toca Abrir e instala la voz en español (o instala "Servicios de voz de Google").
3. Toca **Permitir** en "Batería sin restricciones".
4. Toca **Mostrar código para conectar**: aparecen un QR y un código de 24 caracteres. Al abrir esta pantalla el celular deja de hablar (ver arriba).
5. Si no tienes otra bocina, enciende "Hablar en este celular" (en esa pantalla o en Ajustes).
6. Con una bocina vinculada, toca **Probar bocina** (en la tarjeta "¿Quieres que también suene en otro celular?") para enviarle un aviso de prueba.

### Celular bocina
1. Abre SuenaPago y elige **Bocina**.
2. Toca **Escanear QR** y apunta al QR del Emisor, o escribe el código.
3. Acepta las notificaciones (aparece un aviso fijo de "Bocina activa") y quita la restricción de batería.
4. En el Emisor toca **Probar bocina**: la bocina dirá "Prueba de SuenaPago…". La bocina no tiene botón de prueba propio: la prueba siempre sale del Emisor.

Puedes vincular varias bocinas al mismo Emisor. Todas suenan.

### Bocina web (iPhone, tablet o computadora)
Cualquier navegador puede hacer de bocina: la carpeta [`web/`](web/) es una página que escucha el mismo canal cifrado que la app y dice cada Yape con la voz del sistema o con tu voz en la nube. Sirve para un iPhone, que no puede instalar el APK.

1. Abre la página (ver "Publicar la web" abajo) y escribe el **código de 24 caracteres** que muestra el Emisor en "Mostrar código para conectar". La web no escanea el QR.
2. Toca **Conectar**. Si recargas la página, toca **Activar sonido**: los navegadores no dejan hablar a una página hasta que la tocas una vez.
3. En el Emisor toca **Probar bocina** para comprobarlo.
4. Para usar otro código: **Ajustes → Conexión → Desvincular este navegador**. Vuelve a la pantalla del código; el historial y los ajustes se quedan.

En iPhone conviene **Compartir → Agregar a inicio**: se abre a pantalla completa, como una app. Ajustes de la web: voz del sistema (elige sola la más natural en español), velocidad, cuántas veces lo dice, tono, frase, nombre, frase propia, monto mínimo y pantalla siempre encendida. El historial queda en el navegador (30 días).

Limitaciones: la página tiene que estar **abierta y a la vista**. En iPhone, si bloqueas la pantalla o cambias de app, Safari la congela; al volver se pone al día y lo que llegó queda en la lista (lo de hace más de 10 minutos, sin anunciar).

**Voz en la nube en la web:** igual que en la app. La clave sigue en el `.env` de la raíz y **nunca llega al navegador**: la página la usa a través de [`web/servidor.mjs`](web/servidor.mjs), un servidor pequeño de Node (sin dependencias) que lee el `.env`, pide el audio a Fish Audio o ElevenLabs y lo devuelve. En **Ajustes → Voz en la nube** de la web solo se pega el código (o el enlace) de la voz; vacío, usa el `VOICE_ID` del `.env`. Cada frase se guarda en el servidor y en el navegador, así que solo la primera vez gasta créditos. Si falla la clave, se acaban los créditos o no hay internet, habla la voz del sistema y el motivo aparece en Ajustes.

```bash
node web/servidor.mjs
```

Y abre `http://localhost:8790`. Para usarla desde el iPhone en la misma red: `HOST=0.0.0.0 node web/servidor.mjs` (ojo: fuera de `localhost` el navegador exige HTTPS).

**Publicar la web:** necesita HTTPS (el cifrado del navegador no funciona sin él, salvo en `localhost`). Con voz en la nube hay que publicarla en un hosting que ejecute Node (Render, Railway, Fly.io o un VPS) y poner la clave como variable de entorno del hosting, nunca en el repositorio. Sin voz en la nube basta un hosting estático gratuito (GitHub Pages, Netlify, Cloudflare Pages) apuntando a `web/`: la página detecta que no hay servidor y usa la voz del sistema. Para probar sin el celular con Yape hay un emisor de mentira que publica Yapes cifrados igual que la app:

```bash
node web/herramientas/emisor-de-prueba.mjs nuevo
node web/herramientas/emisor-de-prueba.mjs CODIGO --monto 12.50 --nombre "Michael Prueba"
```

Las pruebas de la web (`node --test web/herramientas/pruebas.mjs`) y la de Android `compatibleConLaWeb` usan el mismo mensaje cifrado, para que la app y la web nunca dejen de entenderse.

### Ajustes de voz
- **Nombre de quien te yapea:** solo nombre ("…de Michael"), nombre y apellido ("…de Michael Valdiviezo") o no decirlo.
- **Tu propia frase (opcional):** escribe lo que quieras con dos huecos fijos que la app rellena sola: `{monto}` ("5 soles") y `{nombre}`. Por ejemplo, `Atención, llegó un yape de {monto} de {nombre}`. Los botones **+ monto** y **+ nombre** los insertan. Vacía, se usa la frase normal.
- **Repetir el anuncio:** se activa o desactiva. Si está activo, cada Yape se dice 2 o 3 veces, con una pausa corta entre cada una. Las pruebas se dicen una sola vez.
- Tipo de frase, velocidad, tono antes de hablar, código de seguridad y monto mínimo.

### Voz en la nube (opcional)
Por defecto habla la voz del celular (gratis y sin internet). Se puede cambiar por una voz en la nube de [Fish Audio](https://fish.audio) o de [ElevenLabs](https://elevenlabs.io):

1. Crea tu clave de API en el proveedor y copia el código de la voz que quieras (en Fish Audio sirve el enlace completo de la voz).
2. Copia `.env.example` como `.env` en la raíz del proyecto y rellena `VOICE_PROVIDER`, la clave y `VOICE_ID`. El `.env` **no se sube a git**.
3. Compila e instala. La clave queda dentro del APK: no lo compartas.
4. En **Ajustes → Voz** cada persona puede cambiar el código de la voz y probarla. La bocina web usa el mismo `.env` a través de `web/servidor.mjs` (ver "Bocina web").

Cada frase nueva se pide una vez y se guarda en el celular. Si falla la clave o no hay internet, habla la voz del celular y el motivo queda en Diagnóstico. SuenaPago **no trae ninguna voz**: usa solo voces que tengas derecho a usar.

### Desvincular
En **Ajustes → Conexión → Desvincular este celular** se corta la conexión sin borrar nada: el historial y los ajustes se quedan, y la app vuelve a preguntar si este celular recibe los Yapes o es la bocina. Si desvinculas el celular con Yape, las bocinas dejan de sonar, y al volver a elegirlo se crea un código nuevo.

### Historial
La pantalla principal muestra los Yapes de **hoy**. "Historial (N días)" abre todo agrupado por fecha (Hoy, Ayer, "Jueves 26 de noviembre"…), con la cantidad y el total de cada día. Puedes borrar un Yape (ícono de papelera), un día completo o todo el historial. Siempre pide confirmación.

### Montos
En Perú, 1 sol = 100 céntimos. Por Yape no hay redondeo, así que se leen los céntimos exactos: "S/ 0.20" se dice "20 céntimos", "S/ 1.20" se dice "un sol con 20 céntimos" y "S/ 1,500.00" se dice "1500 soles".

### Siempre activa
Tanto en Emisor como en Bocina, SuenaPago muestra un aviso fijo ("SuenaPago · Emisor" o "Bocina activa") que la mantiene viva en segundo plano. Si la cierras desde recientes o Android mata el proceso, vuelve sola en segundos. Un vigilante revisa cada 15 minutos y la app también arranca al encender el celular.

**En Xiaomi, Redmi, POCO, Oppo, Vivo y Huawei** además debes activar **Inicio automático**. En la lista de control hay un botón "Abrir" que lleva a esa pantalla. Sin ese permiso, esas marcas cierran la app por completo y Android no deja que nada la vuelva a abrir hasta que la abras tú.

### Primera prueba real (importante)
El texto exacto de la notificación de Yape no está publicado en ninguna parte. Por eso el lector se escribió con patrones flexibles. Para confirmarlo:

1. Pide que te yapeen **1 sol**.
2. En el Emisor abre **Diagnóstico** y revisa "Avisos capturados".
   - Si dice `PAGO S/ 1.00 de …`, todo funciona.
   - Si dice `NO RECONOCIDO` o `CONTENIDO OCULTO`, toca **Copiar todo** y pega ese texto en el chat. Con eso se ajusta el patrón en minutos.
3. Si en "Yape en este celular" aparece "No se encontró", el paquete de Yape es otro. En Diagnóstico aparece el paquete real: cópialo en Ajustes > Avanzado > Paquetes de Yape.

---

## Cómo funciona

```
Celular A (Yape + SuenaPago Emisor)                         Celular B (SuenaPago Bocina)
NotificationListenerService ─► YapeParser ─► cifra AES-GCM ─► relay ntfy ─► servicio en primer plano ─► TextToSpeech
                                   │                                                     │
                                   └─► (opcional) habla en este mismo celular            └─► historial + total del día
```

| Pieza | Archivo |
|---|---|
| Lector del texto de Yape (monto, nombre, código, ignora solicitudes y pagos que tú haces) | `android/app/src/main/java/pe/suenapago/core/YapeParser.kt` |
| Frases y montos en palabras ("12 soles con 50 céntimos") | `core/Speech.kt` |
| Código de vinculación, canal y cifrado AES-256-GCM | `core/Pairing.kt` |
| Formato del evento que viaja | `core/WireEvent.kt` |
| Lectura de notificaciones de Yape (y recuperación al reconectar) | `emisor/YapeListenerService.kt` |
| Pagos dentro de un aviso, incluso agrupado | `core/NotificationReader.kt` |
| Registro de actividad y control de repetidos | `data/EventLog.kt` |
| Historial por fechas | `ui/HistoryScreen.kt` |
| Envío, reintentos sin internet y latido cada 15 min | `emisor/Dispatcher.kt` |
| Conexión al relay (publicar y escuchar con reconexión) | `relay/RelayClient.kt` |
| Servicio de la bocina | `bocina/BocinaService.kt` |
| Servicio fijo del emisor | `emisor/EmisorService.kt` |
| Mantener viva la app e inicio automático por marca | `KeepAlive.kt` |
| Voz | `speech/Announcer.kt` |
| Pantallas (Compose) | `ui/` |

### Decisiones tomadas
- **Kotlin nativo + Jetpack Compose.** Leer notificaciones, el servicio en primer plano y la voz son APIs nativas de Android. Flutter habría agregado una capa sin beneficio.
- **El relay es [ntfy](https://ntfy.sh) en lugar de Firebase.** Funciona sin crear cuentas ni proyectos, es gratis y de código abierto, y se puede instalar en un servidor propio (Ajustes > Avanzado > Servidor). El emisor y la bocina pueden estar en redes distintas (4G / WiFi).
- **Cifrado de extremo a extremo.** Cada aviso viaja cifrado con una llave que solo está en el código de vinculación. El servidor solo ve texto ilegible: ni montos ni nombres. El canal también se deriva del código (120 bits), así que no se puede adivinar.
- **No se repiten anuncios:** cada aviso tiene un id estable. Si Yape actualiza la misma notificación, no se vuelve a anunciar.
- **Avisos atrasados:** si la bocina estuvo sin conexión, al reconectar recupera lo perdido (hasta 12 h). Solo anuncia lo de los últimos 10 minutos; lo más antiguo queda en el historial sin anunciarse.
- **Seguridad ante estafas:** solo lee notificaciones del paquete oficial de Yape, nunca anuncia "te solicita un pago" ni los pagos que tú haces, y opcionalmente lee el código de seguridad de 3 dígitos.

---

## Qué se probó

En el emulador Pixel con Android 17 (API 37) y con 19 pruebas unitarias:

- ✅ El lector reconoce variantes del texto, como "te envió un pago por", "te yapeó" y "Recibiste un yapeo de", además de céntimos, miles y nombres en MAYÚSCULAS. Detecta el código de seguridad e ignora solicitudes y pagos propios.
- ✅ Emisor: con avisos simulados detectó 2 pagos, ignoró la solicitud y los entregó cifrados al relay (marcados "enviado").
- ✅ Bocina: recibió los pagos del Emisor y uno enviado desde la Mac, y los anunció ("Recibiste un Yape de 20 soles de Lucía Fer"). Mostró total, historial y la última señal del emisor.
- ✅ La bocina siguió recibiendo con la app cerrada, gracias al servicio en primer plano.
- ✅ Un mensaje cifrado con otro código no llegó.
- ✅ El aviso de "contenido oculto" se anuncia como "Recibiste un nuevo Yape".
- ✅ QR de vinculación, modo claro y oscuro, y la pantalla se conserva al cambiar de tema.
- ✅ Repetir anuncio (2 o 3 veces), selector de nombre y switches apagados visibles en modo oscuro.
- ✅ La app quitada de recientes sigue activa. Con el proceso matado a la fuerza, Android la levanta sola en unos 3 s.
- ✅ v0.3.0 con la pantalla apagada y la app en segundo plano: leyó S/ 0.20, S/ 1.00 y S/ 1,500.00. Cuando el mismo aviso se actualizó agrupando dos pagos, anunció solo el nuevo.
- ✅ Con el proceso matado y con "forzar detención", el lector se reconectó y leyó el siguiente Yape.
- ✅ Historial agrupado por fecha y borrado con confirmación.
- ✅ v0.4.0 con instalación limpia, eligiendo solo "Emisor": habla sin tocar nada más (voz de Google es-PE). Leyó dos pagos idénticos seguidos de S/ 0.50 que reemplazaron el mismo aviso.
- ✅ Instalada y abierta en un Xiaomi 23028RA60L con Android 15, donde se confirmó el paquete de Yape `com.bcp.innovacxion.yapeapp`.

**Falta probar con un Yape real** (ver "Primera prueba real"). El emulador no reproduce sonido, así que solo se verificó que la voz se conecta al motor de Google, no cómo suena.

## Riesgos conocidos
- **Yape puede cambiar el texto de sus notificaciones.** Diagnóstico muestra el texto crudo para ajustar el lector rápido.
- **Android 15 o superior puede ocultar notificaciones con códigos.** Si pasa, la bocina dice "Recibiste un nuevo Yape" sin monto. Desactiva la opción en Ajustes si prefieres silencio.
- **Xiaomi, Huawei, Oppo y Samsung cierran apps en segundo plano.** Además de "Batería sin restricciones", activa "Inicio automático" (botón en la lista de control). En Xiaomi también conviene bloquear la app en recientes: mantén presionada la tarjeta y toca el candado.
- **"Forzar detención" desde Ajustes del sistema** detiene la app hasta que la vuelvas a abrir. Es una regla de Android y ninguna app la puede saltar.
- **El Emisor no sabe si hay una bocina conectada.** Por eso se silencia al abrir "Vincular bocina", aunque nunca llegues a vincular nada. Si el celular con Yape queda mudo, activa "Hablar en este celular".
- **El relay público está en EE. UU.** `ntfy.sh` corre en servidores de DigitalOcean (Nueva Jersey). Solo ve el nombre del canal, la hora y el tamaño de cada mensaje, no montos ni nombres, pero depende de un tercero. Para no depender de él, usa tu propio servidor.
- **Límites de ntfy.sh gratuito:** unos 60 avisos seguidos y luego 1 cada 5 s, suficiente para un negocio pequeño. Para más volumen, instala tu propio servidor ntfy.

## Compilar desde el código

```bash
cd android
```

```bash
JAVA_HOME=~/Library/Java/JavaVirtualMachines/jdk-21.0.12.1+1/Contents/Home ./gradlew testDebugUnitTest assembleRelease
```

La voz en la nube es opcional: sin `.env` la app compila igual y usa la voz del celular (ver [Voz en la nube](#voz-en-la-nube-opcional)).

El APK queda en `app/build/outputs/apk/release/app-release.apk`. También se puede abrir la carpeta `android/` en Android Studio.

### Llave de firma (importante)
El release se firma con `android/keystore/suenapago-release.jks`. Las contraseñas están en `android/keystore.properties`. Ninguno de los dos se sube a git.

**Guarda una copia de seguridad de ambos archivos** (USB, nube privada o gestor de contraseñas). Sin ellos no podrás publicar actualizaciones que se instalen encima de esta versión. Si `keystore.properties` no existe, Gradle firma el release con la llave de depuración.

## Siguientes pasos sugeridos
1. Prueba con un Yape real de 1 sol y ajusta el lector si hace falta.
2. Si se publica en Play Store: generar un AAB (`./gradlew bundleRelease`) y la declaración de uso del acceso a notificaciones.
3. Opcional: widget con el total del día, soporte para Plin.
4. **Diseño adaptativo en horizontal:** hecho (riel lateral y dos paneles en Hoy, Historial, Ajustes, Mostrador y Llegada). Falta revisarlo en tablets.
5. **Versión web para vincular:** hecha como bocina web en [`web/`](web/) (ver "Bocina web"). Falta publicarla en un hosting con HTTPS.
