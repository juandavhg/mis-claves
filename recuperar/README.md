# Recuperar la clave maestra olvidada

Para cuando alguien (tu tía, tú) olvidó la clave maestra de **Mis Claves** y necesita
volver a entrar. Solo funciona sobre el archivo cifrado de esa misma persona, en tu PC,
sin conexión a nada.

## Paso 1 — Sacar el archivo cifrado del celular (versión 1.3 o más nueva)
En el celular, en la **pantalla de desbloqueo** de la app, tocar abajo:
**"Sacar copia cifrada para recuperarla"** → compartir el archivo por WhatsApp hacia ti.

> La app no se desbloquea y no hace falta la clave. El archivo va cifrado: por sí solo
> no muestra nada. (Si tiene una versión vieja, primero instala el APK 1.3 encima: no borra nada.)

## Paso 2 — Correr el recuperador en tu PC
Una sola vez, instalar la librería de cifrado:
```
python -m pip install cryptography
```
Luego, con el archivo que te mandó (ej. `copia.json`):
```
python recuperar.py copia.json
```
Prueba primero fechas, años y números comunes; después, todos los números de 4 a 8 dígitos.
Puedes dejarlo corriendo. Cuando la encuentra, la muestra en pantalla.

## Hazlo mucho más rápido con pistas
Cada intento es lento a propósito (así protege contra robo). Probar **todos** los números
de 6 dígitos puede tardar varias horas; 7 u 8 dígitos, días. Por eso conviene darle lo que
sepas. Crea un archivo `pistas.txt`, una por línea (fechas, teléfonos, la cédula, números
que ella usa), y:
```
python recuperar.py copia.json --pistas pistas.txt
```

## Opciones
| Opción | Para qué |
|---|---|
| `--pistas pistas.txt` | Prueba primero esa lista (lo más rápido si recuerdas algo) |
| `--solo-pistas` | Solo la lista, sin fuerza bruta |
| `--longitudes 6` | Limita la fuerza bruta a ese largo (ej. solo 6 dígitos) |
| `--con-letras` | Además de números, prueba minúsculas (mucho más lento) |

## Cuánto tarda (aprox., con 7 núcleos ≈ 13 claves/seg)
- **6 dígitos:** hasta ~20 horas (en promedio la encuentra antes).
- **7 dígitos:** varios días.
- **8+ dígitos o con letras:** solo es realista con pistas.

## Cuando entres
Abre la app con la clave encontrada. Luego, en **Opciones → Cambiar clave maestra**, cámbiala
por una **frase corta** (ej. *"mango azul playa"*): es más fácil de recordar y mucho más
segura que un número, y activa la huella / Face ID para no escribirla cada vez.

## Nota de seguridad
Que esto funcione con números cortos muestra justamente por qué una clave de **solo números
es débil**: si a alguien le roban el celular y saca el archivo, podría intentar lo mismo.
Con una frase de 3–4 palabras, este tipo de búsqueda deja de ser viable.
