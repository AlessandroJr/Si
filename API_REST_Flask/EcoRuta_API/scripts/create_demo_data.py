"""
Script para inicializar/restaurar los usuarios y datos de prueba de EcoRuta.
Mantiene los hash pbkdf2:sha256 seguros con contraseña EcoRuta#2026
y asegura una evidencia fotográfica de muestra en uploads/evidencias/.

Ejecutar desde la carpeta EcoRuta_API (con el venv activo):
    python -m scripts.create_demo_data
"""
import sys
import os
import struct
import zlib

# Permite importar database.py desde la raíz del proyecto
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

from werkzeug.security import generate_password_hash
from config import Config
from database import get_connection

USUARIOS = [
    # (correo, password, nombre, rol, foto)
    ("supervisor@ecoruta.com",   "EcoRuta#2026", "Carlos Mendoza Ruiz",   "Supervisor",   "supervisor.png"),
    ("operario@ecoruta.com",     "EcoRuta#2026", "Juan Pérez Sánchez",    "Operario",     "operario.png"),
    ("fiscalizador@ecoruta.com", "EcoRuta#2026", "María López Torres",    "Fiscalizador", "fiscalizador.png"),
]


DEMO_IMG_NAME = "demo_evidencia_incidencia.png"


def asegurar_png_demo(ruta_destino=None):
    """Genera un PNG válido mínimo de muestra (cuadro verde EcoRuta) si no existe."""
    if ruta_destino is None:
        ruta_destino = os.path.join(Config.EVIDENCIA_DIR, DEMO_IMG_NAME)
    if os.path.exists(ruta_destino):
        return ruta_destino
    os.makedirs(os.path.dirname(ruta_destino), exist_ok=True)
    width, height = 64, 64
    raw_data = b"".join(b"\x00" + (b"\x2e\x7d\x32" * width) for _ in range(height))

    def chunk(chunk_type, data):
        c = chunk_type + data
        return struct.pack("!I", len(data)) + c + struct.pack("!I", zlib.crc32(c) & 0xFFFFFFFF)

    png = (
        b"\x89PNG\r\n\x1a\n"
        + chunk(b"IHDR", struct.pack("!IIBBBBB", width, height, 8, 2, 0, 0, 0))
        + chunk(b"IDAT", zlib.compress(raw_data, 9))
        + chunk(b"IEND", b"")
    )
    tmp_path = f"{ruta_destino}.tmp.{os.getpid()}"
    with open(tmp_path, "wb") as f:
        f.write(png)
    os.replace(tmp_path, ruta_destino)
    return ruta_destino


def asegurar_evidencia_demo(cursor):
    """Asegura el PNG de muestra y su registro en `evidencias` para la primera incidencia."""
    asegurar_png_demo(os.path.join(Config.EVIDENCIA_DIR, DEMO_IMG_NAME))

    cursor.execute("SELECT id, id_ruta_punto FROM incidencias ORDER BY id ASC LIMIT 1")
    inc = cursor.fetchone()
    if inc:
        cursor.execute("SELECT COUNT(*) AS total FROM evidencias WHERE id_incidencia = %s", (inc["id"],))
        res = cursor.fetchone()
        if res and res["total"] == 0:
            cursor.execute(
                """
                INSERT INTO evidencias (id_incidencia, id_ruta_punto, tipo_referencia, ruta_archivo)
                VALUES (%s, %s, 'Incidencia', %s)
                """,
                (inc["id"], inc["id_ruta_punto"], f"uploads/evidencias/{DEMO_IMG_NAME}")
            )


def main():
    connection = get_connection()
    cursor = connection.cursor()

    try:
        sql = """
            INSERT INTO usuarios (correo, password_hash, nombre, rol, foto, estado)
            VALUES (%s, %s, %s, %s, %s, 1)
            ON DUPLICATE KEY UPDATE
                password_hash = VALUES(password_hash),
                nombre        = VALUES(nombre),
                rol           = VALUES(rol),
                foto          = VALUES(foto),
                estado        = 1
        """
        for correo, password, nombre, rol, foto in USUARIOS:
            cursor.execute(sql, (
                correo,
                generate_password_hash(password, method="pbkdf2:sha256"),
                nombre,
                rol,
                foto
            ))

        asegurar_evidencia_demo(cursor)

        connection.commit()
        print("[OK] Usuarios y evidencia demo actualizados correctamente.")
        print()
        print("  Correo                     | Contrasena      | Rol")
        print("  ---------------------------|-----------------|-------------")
        for correo, password, _, rol in USUARIOS:
            print(f"  {correo:<26} | {password:<15} | {rol}")

    except Exception as e:
        connection.rollback()
        print(f"[ERROR]: {e}")
        raise

    finally:
        cursor.close()
        connection.close()


if __name__ == "__main__":
    main()
