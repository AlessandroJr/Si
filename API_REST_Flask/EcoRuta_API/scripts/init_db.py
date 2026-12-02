"""
Inicialización idempotente del esquema y datos semilla de EcoRuta para Railway
(ejecutado vía Pre-Deploy Command: `python -m scripts.init_db`).

Si la tabla `usuarios` no existe en la base de datos configurada, carga todas las
tablas y datos de demostración desde `sql/ecoruta_db.sql` dentro de la BD activa
y asegura la evidencia PNG de ejemplo. Si ya existen tablas, no altera datos.
"""
import os
import shutil
import sys
import time

sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

from config import BASE_DIR, Config
from database import get_connection
from scripts.create_demo_data import asegurar_evidencia_demo


def asegurar_fotos_perfil_en_volumen():
    """Copia los avatares demo desde la carpeta del proyecto hacia el volumen persistente."""
    try:
        os.makedirs(Config.PROFILE_PHOTO_DIR, exist_ok=True)
        origen = os.path.join(BASE_DIR, "uploads", "perfiles")
        if os.path.isdir(origen):
            for archivo in os.listdir(origen):
                src = os.path.join(origen, archivo)
                dst = os.path.join(Config.PROFILE_PHOTO_DIR, archivo)
                if os.path.isfile(src) and (not os.path.exists(dst) or os.path.getsize(dst) == 0):
                    shutil.copy2(src, dst)
                    print(f"[init_db] Foto de perfil asegurada: {archivo}")
    except Exception as ex:
        print(f"[init_db] Advertencia al copiar fotos de perfil: {ex}")


def migrar_columna_foto(cursor, connection):
    """Añade columna foto a usuarios y asocia fotos demo si la tabla ya existía."""
    try:
        cursor.execute("SHOW COLUMNS FROM usuarios LIKE 'foto'")
        col = cursor.fetchone()
        if not col:
            cursor.execute("ALTER TABLE usuarios ADD COLUMN foto VARCHAR(100) DEFAULT 'default.png'")
            print("[init_db] Columna 'foto' añadida a tabla usuarios.")

        cursor.execute(
            "UPDATE usuarios SET foto = 'supervisor.png' "
            "WHERE correo = 'supervisor@ecoruta.com' AND (foto IS NULL OR foto = 'default.png')"
        )
        cursor.execute(
            "UPDATE usuarios SET foto = 'operario.png' "
            "WHERE correo = 'operario@ecoruta.com' AND (foto IS NULL OR foto = 'default.png')"
        )
        cursor.execute(
            "UPDATE usuarios SET foto = 'fiscalizador.png' "
            "WHERE correo = 'fiscalizador@ecoruta.com' AND (foto IS NULL OR foto = 'default.png')"
        )
        connection.commit()
    except Exception as ex:
        print(f"[init_db] Error al migrar columna foto: {ex}")


def migrar_rutas_sin_asignar(cursor, connection):
    """
    Permite NULL en id_operario e id_vehiculo en la tabla rutas,
    y asegura que exista la ruta sin operario 'RUT-USAT-04' para que el
    supervisor pueda asignarla desde cero.
    """
    try:
        cursor.execute("ALTER TABLE rutas MODIFY id_operario INT NULL")
        cursor.execute("ALTER TABLE rutas MODIFY id_vehiculo INT NULL")
        print("[init_db] Columnas id_operario e id_vehiculo actualizadas a NULL.")

        cursor.execute("SELECT id FROM rutas WHERE codigo = 'RUT-USAT-04'")
        ruta_existente = cursor.fetchone()

        if not ruta_existente:
            cursor.execute(
                """
                INSERT INTO rutas (codigo, fecha, turno, id_operario, id_vehiculo, estado)
                VALUES ('RUT-USAT-04', CURDATE(), 'Mañana', NULL, NULL, 'Programada')
                """
            )
            cursor.execute("SELECT id FROM rutas WHERE codigo = 'RUT-USAT-04'")
            fila = cursor.fetchone()
            nueva_id = fila["id"] if isinstance(fila, dict) else fila[0]

            cursor.execute(
                """
                INSERT INTO ruta_puntos (id_ruta, id_punto, orden, estado) VALUES
                (%s, 1, 1, 'Pendiente'),
                (%s, 2, 2, 'Pendiente'),
                (%s, 3, 3, 'Pendiente'),
                (%s, 4, 4, 'Pendiente')
                """,
                (nueva_id, nueva_id, nueva_id, nueva_id)
            )
            print(f"[init_db] Nueva ruta sin operario 'RUT-USAT-04' (ID {nueva_id}) creada con 4 puntos pendientes.")
        connection.commit()
    except Exception as ex:
        print(f"[init_db] Error al migrar rutas sin asignar: {ex}")
        connection.rollback()


def migrar_rol_administrador(cursor, connection):
    """
    Asegura que la columna 'rol' en la tabla 'usuarios' incluya el rol 'Administrador'
    y crea o asegura el usuario administrador por defecto (admin@ecoruta.com).
    """
    try:
        cursor.execute(
            "ALTER TABLE usuarios MODIFY COLUMN rol ENUM('Supervisor', 'Operario', 'Fiscalizador', 'Administrador') NOT NULL"
        )
        print("[init_db] Columna 'rol' de usuarios actualizada con 'Administrador'.")

        cursor.execute("SELECT id FROM usuarios WHERE correo = 'admin@ecoruta.com'")
        admin_row = cursor.fetchone()

        from werkzeug.security import generate_password_hash
        admin_pass_hash = generate_password_hash("EcoRuta#2026")

        if not admin_row:
            cursor.execute(
                """
                INSERT INTO usuarios (nombre, correo, password_hash, rol, foto, estado, fecha_creacion)
                VALUES (%s, %s, %s, %s, %s, 1, NOW())
                """,
                ("Administrador EcoRuta", "admin@ecoruta.com", admin_pass_hash, "Administrador", "default.png")
            )
            print("[init_db] Usuario 'admin@ecoruta.com' creado exitosamente con rol Administrador.")
        else:
            admin_id = admin_row["id"] if isinstance(admin_row, dict) else admin_row[0]
            cursor.execute(
                """
                UPDATE usuarios 
                SET rol = 'Administrador', password_hash = %s, estado = 1 
                WHERE id = %s
                """,
                (admin_pass_hash, admin_id)
            )
            print(f"[init_db] Usuario 'admin@ecoruta.com' (ID {admin_id}) actualizado con rol Administrador.")

        connection.commit()
    except Exception as ex:
        print(f"[init_db] Error al migrar rol administrador: {ex}")
        connection.rollback()


def migrar_llaves_foraneas_evidencias(cursor, connection):
    """
    Asegura que la tabla evidencias cuente con llaves foráneas formales hacia
    ruta_puntos (id_ruta_punto) e incidencias (id_incidencia) con eliminación en cascada.
    """
    try:
        cursor.execute(
            """
            SELECT CONSTRAINT_NAME 
            FROM information_schema.TABLE_CONSTRAINTS 
            WHERE TABLE_SCHEMA = DATABASE() 
              AND TABLE_NAME = 'evidencias' 
              AND CONSTRAINT_TYPE = 'FOREIGN KEY'
            """
        )
        fks_existentes = [
            row["CONSTRAINT_NAME"] if isinstance(row, dict) else row[0]
            for row in cursor.fetchall()
        ]

        if "fk_evidencia_rutapunto" not in fks_existentes:
            cursor.execute(
                """
                ALTER TABLE evidencias 
                ADD CONSTRAINT fk_evidencia_rutapunto 
                FOREIGN KEY (id_ruta_punto) REFERENCES ruta_puntos(id) ON DELETE CASCADE
                """
            )
            print("[init_db] Llave foránea 'fk_evidencia_rutapunto' agregada a tabla evidencias.")

        if "fk_evidencia_incidencia" not in fks_existentes:
            cursor.execute(
                """
                ALTER TABLE evidencias 
                ADD CONSTRAINT fk_evidencia_incidencia 
                FOREIGN KEY (id_incidencia) REFERENCES incidencias(id) ON DELETE CASCADE
                """
            )
            print("[init_db] Llave foránea 'fk_evidencia_incidencia' agregada a tabla evidencias.")

        connection.commit()
    except Exception as ex:
        print(f"[init_db] Error o advertencia al migrar llaves foráneas de evidencias: {ex}")
        connection.rollback()


def extraer_sentencias_sql(ruta_sql):
    """Lee `ecoruta_db.sql`, omite comentarios y sentencias CREATE DATABASE / USE."""
    with open(ruta_sql, "r", encoding="utf-8") as f:
        lineas = [
            linea for linea in f.read().splitlines()
            if not linea.lstrip().startswith("--")
        ]

    contenido = "\n".join(lineas)
    sentencias = []
    for bloque in contenido.split(";"):
        stmt = bloque.strip()
        if not stmt:
            continue
        upper = " ".join(stmt.upper().split())
        if upper.startswith("CREATE DATABASE") or upper.startswith("USE "):
            continue
        sentencias.append(stmt)
    return sentencias


def inicializar_si_vacia(max_reintentos=5):
    """Espera conectividad con MySQL y crea el esquema si la BD está vacía."""
    connection = None
    for intento in range(1, max_reintentos + 1):
        try:
            connection = get_connection()
            break
        except Exception as ex:
            if intento == max_reintentos:
                raise
            print(f"[init_db] Esperando MySQL ({intento}/{max_reintentos}): {ex}")
            time.sleep(3)

    cursor = connection.cursor()
    try:
        cursor.execute("SET time_zone = '-05:00'")
        cursor.execute("SHOW TABLES LIKE 'usuarios'")
        existe = cursor.fetchone()
        if existe:
            print(f"[init_db] Base '{Config.MYSQL_DATABASE}' ya inicializada; verificando migraciones.")
            migrar_columna_foto(cursor, connection)
            migrar_rutas_sin_asignar(cursor, connection)
            migrar_rol_administrador(cursor, connection)
            migrar_llaves_foraneas_evidencias(cursor, connection)
            asegurar_fotos_perfil_en_volumen()
            return False

        ruta_sql = os.path.join(BASE_DIR, "sql", "ecoruta_db.sql")
        sentencias = extraer_sentencias_sql(ruta_sql)
        for stmt in sentencias:
            cursor.execute(stmt)

        asegurar_evidencia_demo(cursor)
        asegurar_fotos_perfil_en_volumen()
        connection.commit()
        print(f"[init_db] Esquema y datos semilla creados en '{Config.MYSQL_DATABASE}' ({len(sentencias)} sentencias).")
        return True
    except Exception:
        connection.rollback()
        raise
    finally:
        cursor.close()
        connection.close()


if __name__ == "__main__":
    inicializar_si_vacia()
