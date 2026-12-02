class NotificacionRepository:
    def __init__(self, connection):
        self.connection = connection

    def obtener_tokens_por_rol(self, rol):
        cursor = self.connection.cursor()
        try:
            sql = """
                SELECT id, nombre, fcm_token
                FROM usuarios
                WHERE rol = %s AND estado = 1
            """
            cursor.execute(sql, (rol,))
            return cursor.fetchall()
        finally:
            cursor.close()

    def obtener_usuarios_por_rol(self, rol):
        return self.obtener_tokens_por_rol(rol)

    def obtener_token_usuario(self, usuario_id):
        cursor = self.connection.cursor()
        try:
            sql = """
                SELECT id, nombre, fcm_token
                FROM usuarios
                WHERE id = %s AND estado = 1
                LIMIT 1
            """
            cursor.execute(sql, (usuario_id,))
            return cursor.fetchone()
        finally:
            cursor.close()

    def registrar_log(self, id_usuario, id_ruta, tipo, mensaje, fcm_result):
        cursor = self.connection.cursor()
        try:
            sql = """
                INSERT INTO notificaciones_log (id_usuario, id_ruta, tipo, mensaje, fcm_result)
                VALUES (%s, %s, %s, %s, %s)
            """
            cursor.execute(sql, (id_usuario, id_ruta, tipo, mensaje, fcm_result))
            return cursor.lastrowid
        finally:
            cursor.close()
