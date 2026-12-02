class UsuarioRepository:
    def __init__(self, connection):
        self.connection = connection

    def buscar_por_correo(self, correo):
        cursor = self.connection.cursor()
        try:
            sql = """
                SELECT
                    id,
                    nombre,
                    correo,
                    password_hash,
                    rol,
                    fcm_token,
                    estado,
                    fecha_creacion
                FROM usuarios
                WHERE correo = %s
                LIMIT 1
            """
            cursor.execute(sql, (correo,))
            return cursor.fetchone()
        finally:
            cursor.close()

    def buscar_por_id(self, usuario_id):
        cursor = self.connection.cursor()
        try:
            sql = """
                SELECT
                    id,
                    nombre,
                    correo,
                    rol,
                    fcm_token,
                    estado,
                    foto,
                    fecha_creacion
                FROM usuarios
                WHERE id = %s
                LIMIT 1
            """
            cursor.execute(sql, (usuario_id,))
            return cursor.fetchone()
        except Exception:
            # Fallback seguro si la columna 'foto' aún no se migró
            sql_fallback = """
                SELECT
                    id,
                    nombre,
                    correo,
                    rol,
                    fcm_token,
                    estado,
                    fecha_creacion
                FROM usuarios
                WHERE id = %s
                LIMIT 1
            """
            cursor.execute(sql_fallback, (usuario_id,))
            row = cursor.fetchone()
            if row:
                row["foto"] = "default.png"
            return row
        finally:
            cursor.close()

    def obtener_foto_por_usuario(self, usuario_id):
        """
        Devuelve únicamente los datos necesarios para autorizar
        y localizar la foto del usuario autenticado (idéntico a CampusGO).
        """
        cursor = self.connection.cursor()
        try:
            sql = """
                SELECT id, foto, estado
                FROM usuarios
                WHERE id = %s
                LIMIT 1
            """
            cursor.execute(sql, (usuario_id,))
            return cursor.fetchone()
        except Exception:
            sql_fallback = """
                SELECT id, estado
                FROM usuarios
                WHERE id = %s
                LIMIT 1
            """
            cursor.execute(sql_fallback, (usuario_id,))
            row = cursor.fetchone()
            if row:
                row["foto"] = "default.png"
            return row
        finally:
            cursor.close()

    def actualizar_fcm_token(self, usuario_id, fcm_token):
        cursor = self.connection.cursor()
        try:
            if fcm_token:
                # Evitar que un mismo dispositivo quede asociado a otra cuenta anterior
                cursor.execute(
                    "UPDATE usuarios SET fcm_token = NULL WHERE fcm_token = %s AND id != %s",
                    (fcm_token, usuario_id)
                )
            sql = """
                UPDATE usuarios
                SET fcm_token = %s
                WHERE id = %s
            """
            cursor.execute(sql, (fcm_token, usuario_id))
            return cursor.rowcount
        finally:
            cursor.close()

    def listar_operarios(self):
        cursor = self.connection.cursor()
        try:
            sql = """
                SELECT
                    id,
                    nombre,
                    correo,
                    rol,
                    fcm_token,
                    estado
                FROM usuarios
                WHERE rol = 'Operario' AND estado = 1
                ORDER BY nombre ASC
            """
            cursor.execute(sql)
            return cursor.fetchall()
        finally:
            cursor.close()

    def listar_por_rol(self, rol):
        cursor = self.connection.cursor()
        try:
            sql = """
                SELECT
                    id,
                    nombre,
                    correo,
                    rol,
                    fcm_token,
                    estado
                FROM usuarios
                WHERE rol = %s AND estado = 1
                ORDER BY nombre ASC
            """
            cursor.execute(sql, (rol,))
            return cursor.fetchall()
        finally:
            cursor.close()

    def crear_usuario(self, nombre, correo, password_hash, rol, estado=1, foto="default.png"):
        cursor = self.connection.cursor()
        try:
            val_estado = 1 if estado in (1, True, "1", "true", "True", "ACTIVO") else 0
            sql = """
                INSERT INTO usuarios (nombre, correo, password_hash, rol, estado, foto, fecha_creacion)
                VALUES (%s, %s, %s, %s, %s, %s, NOW())
            """
            cursor.execute(sql, (nombre, correo, password_hash, rol, val_estado, foto))
            return cursor.lastrowid
        finally:
            cursor.close()

    def listar_todos(self, rol=None, estado=None):
        cursor = self.connection.cursor()
        try:
            sql = """
                SELECT
                    id,
                    nombre,
                    correo,
                    rol,
                    estado,
                    foto,
                    fecha_creacion
                FROM usuarios
                WHERE 1 = 1
            """
            params = []
            if rol:
                sql += " AND LOWER(rol) = LOWER(%s)"
                params.append(rol)
            if estado is not None:
                sql += " AND estado = %s"
                params.append(1 if estado in (1, True, "1", "true", "True", "ACTIVO") else 0)

            sql += " ORDER BY id ASC"
            cursor.execute(sql, tuple(params))
            return cursor.fetchall()
        finally:
            cursor.close()

    def actualizar_usuario(self, usuario_id, nombre, correo, rol):
        cursor = self.connection.cursor()
        try:
            sql = """
                UPDATE usuarios
                SET nombre = %s, correo = %s, rol = %s
                WHERE id = %s
            """
            cursor.execute(sql, (nombre, correo, rol, usuario_id))
            return cursor.rowcount
        finally:
            cursor.close()

    def actualizar_estado(self, usuario_id, estado):
        cursor = self.connection.cursor()
        try:
            val = 1 if estado in (1, True, "1", "true", "True", "ACTIVO") else 0
            sql = """
                UPDATE usuarios
                SET estado = %s
                WHERE id = %s
            """
            cursor.execute(sql, (val, usuario_id))
            return cursor.rowcount
        finally:
            cursor.close()

    def actualizar_foto(self, usuario_id, foto_filename):
        cursor = self.connection.cursor()
        try:
            sql = """
                UPDATE usuarios
                SET foto = %s
                WHERE id = %s
            """
            cursor.execute(sql, (foto_filename, usuario_id))
            return cursor.rowcount
        finally:
            cursor.close()

    def actualizar_password(self, usuario_id, password_hash):
        cursor = self.connection.cursor()
        try:
            sql = "UPDATE usuarios SET password_hash = %s WHERE id = %s"
            cursor.execute(sql, (password_hash, usuario_id))
            return cursor.rowcount
        finally:
            cursor.close()

    def eliminar(self, usuario_id):
        cursor = self.connection.cursor()
        try:
            cursor.execute("UPDATE rutas SET id_operario = NULL WHERE id_operario = %s", (usuario_id,))
            cursor.execute("DELETE FROM historial_ruta WHERE id_usuario = %s", (usuario_id,))
            cursor.execute("DELETE FROM usuarios WHERE id = %s", (usuario_id,))
            return cursor.rowcount
        finally:
            cursor.close()
