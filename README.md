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
| `sw.js` | Guarda la app en el teléfono para que abra sin internet |
| `manifest.webmanifest`, `icon-*.png` | Para instalarla como app con su ícono |

## Cómo instalarla en el celular
La app tiene que abrirse una vez desde un enlace `https` (por ejemplo GitHub Pages). Ese enlace solo entrega el programa: los datos nunca viajan.

**Android (Chrome):** abrir el enlace → menú ⋮ → **Instalar app** (o "Agregar a pantalla principal").
**iPhone (Safari):** abrir el enlace → botón Compartir → **Agregar a inicio**.

Después de eso se abre desde el ícono "Mis Claves", incluso en modo avión.

> [!warning] Importante para la tía
> - Usarla **siempre desde el ícono**, no desde el navegador: en iPhone, Safari puede borrar los datos de páginas que no están instaladas.
> - No borrar los datos de Chrome/Safari ni desinstalar la app sin antes hacer una **copia de seguridad** (Opciones → Hacer copia de seguridad). La copia va cifrada y solo se abre con la clave maestra.

## Probarla en el PC
```
python -m http.server 8766 --directory .
```
y abrir `http://localhost:8766`.
