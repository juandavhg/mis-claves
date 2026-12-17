#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
Recuperar la clave maestra de Mis Claves.

Esto es SOLO para el archivo de tu propia caja de claves (o la de un familiar que
te pidió ayuda), cuando se olvidó la clave maestra. Toma el archivo cifrado que la
app saca con "Sacar copia cifrada para recuperarla" y prueba claves hasta dar con
la correcta. Todo pasa en tu PC; no se conecta a nada.

Reproduce exactamente el cifrado de la app:
    clave -> PBKDF2-SHA256 (600.000 vueltas, con la 'salt' del archivo) -> AES-GCM-256

Como cada intento es lento a propósito, conviene usar primero las pistas que conoces
(fechas, números de teléfono, cédula) antes de probar todos los números.

Uso:
    python recuperar.py copia.json                 # prueba pistas + números de 4 a 8 dígitos
    python recuperar.py copia.json --longitudes 6  # solo 6 dígitos
    python recuperar.py copia.json --pistas pistas.txt
    python recuperar.py copia.json --solo-pistas    # solo la lista de pistas, sin fuerza bruta
    python recuperar.py copia.json --con-letras     # además, minúsculas+números (mucho más lento)
"""
import argparse, base64, itertools, json, os, sys, time
from hashlib import pbkdf2_hmac
from multiprocessing import Pool, cpu_count

try:  # que los acentos se vean bien en la consola de Windows
    sys.stdout.reconfigure(encoding="utf-8")
except Exception:
    pass

try:
    from cryptography.hazmat.primitives.ciphers.aead import AESGCM
except ImportError:
    sys.exit("Falta la librería 'cryptography'. Instálala con:  python -m pip install cryptography")

BLOB = {}          # datos del archivo (se comparten con cada proceso)
SALT = IV = CT = b""
ITER = 600000


def init(blob):
    """Se ejecuta una vez en cada proceso trabajador."""
    global BLOB, SALT, IV, CT, ITER
    BLOB = blob
    SALT = base64.b64decode(blob["salt"])
    IV = base64.b64decode(blob["iv"])
    CT = base64.b64decode(blob["ct"])
    ITER = int(blob.get("iter", 600000))


def probar(clave):
    """Devuelve la clave si abre el archivo; si no, None."""
    key = pbkdf2_hmac("sha256", clave.encode("utf-8"), SALT, ITER, dklen=32)
    try:
        pt = AESGCM(key).decrypt(IV, CT, None)          # falla si la clave es incorrecta
        datos = json.loads(pt.decode("utf-8"))
        if isinstance(datos, dict) and "entries" in datos:
            return (clave, datos)
    except Exception:
        return None
    return None


# ----------------------------- generación de candidatos -----------------------------
def desde_pistas(path):
    """Lee un archivo de pistas (una por línea) y arma variantes razonables."""
    if not path or not os.path.exists(path):
        return
    vistos = set()
    for linea in open(path, encoding="utf-8"):
        base = linea.strip()
        if not base:
            continue
        variantes = {base}
        solo_num = "".join(c for c in base if c.isdigit())
        if solo_num:
            variantes.add(solo_num)
        for v in variantes:
            if v and v not in vistos:
                vistos.add(v)
                yield v


def patrones_numericos():
    """Números fáciles de recordar: fechas, años, repeticiones, secuencias."""
    vistos = set()

    def dar(x):
        if x and x not in vistos:
            vistos.add(x)
            return x
        return None

    # Fechas DDMMAAAA / DDMMAA / AAAAMMDD
    for a in range(1940, 2027):
        for m in range(1, 13):
            for d in range(1, 32):
                for f in (f"{d:02d}{m:02d}{a:04d}", f"{d:02d}{m:02d}{a%100:02d}",
                          f"{a:04d}{m:02d}{d:02d}"):
                    r = dar(f)
                    if r:
                        yield r
    # Años y repeticiones/secuencias
    for a in range(1940, 2027):
        r = dar(str(a))
        if r:
            yield r
    for d in "0123456789":
        for n in (4, 5, 6, 7, 8):
            r = dar(d * n)
            if r:
                yield r
    for base in ("123456", "1234567", "12345678", "000000", "111111",
                 "123123", "112233", "121212", "123321", "654321"):
        r = dar(base)
        if r:
            yield r


def fuerza_bruta(charset, longitudes):
    for n in longitudes:
        for combo in itertools.product(charset, repeat=n):
            yield "".join(combo)


def candidatos(args):
    if args.pistas:
        yield from desde_pistas(args.pistas)
    if args.solo_pistas:
        return
    yield from patrones_numericos()
    charset = "0123456789"
    if args.con_letras:
        charset = "0123456789abcdefghijklmnopqrstuvwxyz"
    yield from fuerza_bruta(charset, args.longitudes)


def total_estimado(args):
    charset = 36 if args.con_letras else 10
    t = 0
    if not args.solo_pistas:
        t += sum(charset ** n for n in args.longitudes)
    return t


# --------------------------------------- main ---------------------------------------
def main():
    ap = argparse.ArgumentParser(description="Recuperar la clave maestra de Mis Claves.")
    ap.add_argument("archivo", help="archivo cifrado (mis-claves-copia-....json)")
    ap.add_argument("--pistas", help="archivo de texto con pistas, una por línea")
    ap.add_argument("--solo-pistas", action="store_true", help="probar solo las pistas")
    ap.add_argument("--con-letras", action="store_true", help="además de números, minúsculas (lento)")
    ap.add_argument("--longitudes", type=int, nargs="+", default=[4, 5, 6, 7, 8],
                    help="largos a probar en la fuerza bruta (por defecto 4 5 6 7 8)")
    ap.add_argument("--procesos", type=int, default=max(1, cpu_count() - 1))
    args = ap.parse_args()

    blob = json.load(open(args.archivo, encoding="utf-8"))
    if blob.get("app") != "MisClaves" or "ct" not in blob:
        sys.exit("Ese archivo no es una copia de Mis Claves.")
    if blob.get("hint"):
        print(f"Pista guardada en el archivo: {blob['hint']}\n")

    total = total_estimado(args)
    print(f"Procesos: {args.procesos} | longitudes: {args.longitudes}"
          + (" + letras" if args.con_letras else " (solo números)"))
    if total:
        print(f"Máximo a probar por fuerza bruta: {total:,} claves (las pistas van primero).")
    print("Buscando... (puede dejarlo corriendo; muestra avance cada pocos segundos)\n")

    inicio = time.time()
    hechos = 0
    ultimo = inicio
    with Pool(args.procesos, initializer=init, initargs=(blob,)) as pool:
        for res in pool.imap_unordered(probar, candidatos(args), chunksize=64):
            hechos += 1
            if res:
                clave, datos = res
                seg = time.time() - inicio
                pool.terminate()
                print("\n" + "=" * 50)
                print(f"  CLAVE MAESTRA ENCONTRADA:  {clave}")
                print("=" * 50)
                print(f"(en {seg/60:.1f} min, tras {hechos:,} intentos)\n")
                nombres = [e.get("name", "?") for e in datos.get("entries", [])]
                print(f"Contiene {len(nombres)} clave(s): " + ", ".join(nombres[:40]))
                print("\nAbra la app y entre con esa clave maestra. Luego cámbiela en Opciones")
                print("por una frase (ej.: 'mango azul playa'): es más fácil y mucho más segura.")
                return
            ahora = time.time()
            if ahora - ultimo >= 5:
                vel = hechos / (ahora - inicio) if ahora > inicio else 0
                falta = f", faltan ~{(total - hechos)/vel/3600:.1f} h" if (total and vel) else ""
                print(f"  {hechos:,} intentos | {vel:.0f}/s{falta}")
                ultimo = ahora

    print(f"\nNo se encontró la clave tras {hechos:,} intentos.")
    print("Pruebe con más largos (--longitudes 9 10), agregue pistas, o use --con-letras.")


if __name__ == "__main__":
    main()
