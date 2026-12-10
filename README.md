# Mis Claves

Gestor de contraseñas sencillo para el celular. **Todo se queda en el teléfono**: no hay cuentas, servidor ni nube, y la app no puede conectarse a internet (la política de seguridad de la página bloquea cualquier conexión).

## Cómo protege las claves
- Una sola **clave maestra** abre la app. De ella se saca la llave de cifrado (PBKDF2-SHA256, 600 000 iteraciones), y las claves se guardan cifradas con AES-GCM de 256 bits en el almacenamiento del navegador.
- La clave maestra **no se guarda en ningún lado**. Si se olvida, no hay forma de recuperar nada. Lo mejor es anotarla en un papel y guardarlo en la casa.
- Se cierra sola después de 5 minutos sin usarla, o si se sale de la app por más de 2 minutos.

## Archivos
| Archivo | Para qué |
|---|---|
| `index.html` | Toda la app (pantallas, cifrado, lógica) |
| `MisClaves.apk` | La app de Android lista para instalar (no se sube a GitHub) |
| `android/` | La parte Android: `MainActivity.java`, manifiesto, íconos y `build.sh` |
| `sw.js`, `manifest.webmanifest`, `icon-*.png` | Solo para la versión web (instalar desde un enlace) |

## Opción recomendada: APK de Android (sin internet ni servidor)
El APK lleva `index.html` adentro y lo muestra en una ventana propia:
- **No tiene permiso de internet.** Android no le deja conectarse a nada.
- `allowBackup=false`: Android **no** copia sus datos a Google Drive.
- Bloquea capturas de pantalla y la vista previa en "apps recientes".
- La copia de seguridad abre la ventana de Android para elegir dónde guardar el archivo (Descargas, memoria, etc.).
- **Entrar con huella** (desde la versión 1.1, Android 11 o más nuevo). La clave maestra queda cifrada con una llave del almacén seguro de Android (Keystore), y Android solo deja usar esa llave justo después de una huella válida (`Bio.java`). Si alguien registra una huella nueva en el celular, la llave se invalida y hay que volver a entrar con la clave maestra. El rostro solo sirve en celulares donde Android lo considera biometría "fuerte"; en la mayoría solo funciona la huella. La clave maestra sigue sirviendo siempre.

**Instalarlo:** pasarle `MisClaves.apk` al celular (WhatsApp, cable USB o Bluetooth) → tocar el archivo → si pregunta, permitir "Instalar apps desconocidas" para esa app (WhatsApp, Archivos…) → **Instalar**. Si Play Protect avisa que es una app desconocida: **Más detalles → Instalar de todas formas**. Es normal en apps que no vienen de la Play Store.

**Recompilar** (después de cambiar `index.html`):
```
bash android/build.sh
```
Usa Java 17 y las herramientas de Android de `C:\Users\juand\android-tools` (sin Android Studio). Para una actualización, sube `VERSION_CODE` (ej.: `VERSION_CODE=2 VERSION_NAME=1.1 bash android/build.sh`) e instala el APK nuevo encima: las claves se conservan.

> [!warning] No perder `android/firma/misclaves.jks`
> Es la firma de la app. Si se pierde, para actualizarla habría que desinstalar la vieja, y eso **borra las claves** del celular (salvo que haya copia de seguridad).

## iPhone: instalarla desde el enlace
Enlace: **https://juandavhg.github.io/mis-claves/**

Apple no deja instalar apps por fuera de la App Store, así que en iPhone se instala desde Safari. El enlace solo entrega el programa: las claves se guardan cifradas en el iPhone y nunca viajan.

1. Abrir el enlace en **Safari** (no en Chrome ni dentro de WhatsApp; si llega por WhatsApp: mantener presionado → Abrir en Safari).
2. Tocar el botón **Compartir** (cuadrado con flecha hacia arriba).
3. Bajar y tocar **Agregar a inicio** → **Agregar**. Si aparece "Abrir como app web", dejarlo activado.
4. Abrir **Mis Claves desde el ícono** de la pantalla de inicio, crear la clave maestra y anotarla en un papel.
5. Al volver a entrar con la clave maestra, la app pregunta si quiere usar **Face ID**: tocar **Sí, activar Face ID** y mirar el teléfono. iOS va a ofrecer guardar una "llave de acceso" (passkey) de Mis Claves: aceptar, porque es la que permite entrar con Face ID.

Después de eso se abre desde el ícono, incluso en modo avión, y entra con Face ID (o con Touch ID en un iPhone con botón).

> [!warning] Para no perder las claves en iPhone
> - Usarla **siempre desde el ícono**. Si se abre en Safari normal, es otra caja distinta (vacía), y Safari puede borrar los datos de páginas que no están instaladas.
> - No borrar el ícono sin antes hacer una copia de seguridad: al borrar el ícono, iOS borra los datos de la app.
> - Face ID en la app necesita **iOS 18 o más nuevo**. En un iPhone más viejo la opción no aparece y se entra con la clave maestra.

**Seguridad de Face ID aquí:** la clave maestra queda cifrada en el iPhone con un secreto que solo entrega la llave de acceso después de Face ID (extensión PRF de WebAuthn). La llave de acceso se guarda en el Llavero de iCloud, que va cifrado de extremo a extremo; las claves en sí nunca salen del teléfono.

**Android (sin APK):** abrir el enlace en Chrome → menú ⋮ → **Instalar app**. En el APK de Android, la huella la maneja `Bio.java`.

> [!warning] Importante para la tía
> - Usarla **siempre desde el ícono**, no desde el navegador: en iPhone, Safari puede borrar los datos de páginas que no están instaladas.
> - No borrar los datos de Chrome/Safari ni desinstalar la app sin antes hacer una **copia de seguridad** (Opciones → Hacer copia de seguridad). La copia va cifrada y solo se abre con la clave maestra.

## Probarla en el PC
```
python -m http.server 8766 --directory .
```
y abrir `http://localhost:8766`.
