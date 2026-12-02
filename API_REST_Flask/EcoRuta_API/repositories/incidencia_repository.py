class IncidenciaRepository:
    def __init__(self, connection):
        self.connection = connection

    def crear_incidencia(self, id_ruta_punto, id_usuario, tipo, descripcion, estado="Registrada"):
        cursor = self.connection.cursor()
        try:
            sql = """
                INSERT INTO incidencias (
                    id_ruta_punto,
                    id_usuario,
                    tipo,
                    descripcion,
                    estado
                ) VALUES (%s, %s, %s, %s, %s)
            """
            cursor.execute(sql, (
                id_ruta_punto,
                id_usuario,
                tipo,
                descripcion,
                estado
            ))
            return cursor.lastrowid
        finally:
            cursor.close()

    def marcar_ruta_punto_con_incidencia(self, id_ruta_punto):
        cursor = self.connection.cursor()
        try:
            sql = """
                UPDATE ruta_puntos
                SET estado = 'Con Incidencia'
                WHERE id = %s
            """
            cursor.execute(sql, (id_ruta_punto,))
            return cursor.rowcount
        finally:
            cursor.close()

    def actualizar_estado_punto(self, id_ruta_punto, nuevo_estado):
        cursor = self.connection.cursor()
        try:
            sql = """
                UPDATE ruta_puntos
                SET estado = %s
                WHERE id = %s
            """
            cursor.execute(sql, (nuevo_estado, id_ruta_punto))
            return cursor.rowcount
        finally:
            cursor.close()

    def guardar_evidencia(self, ruta_archivo, tipo_referencia="Incidencia", id_incidencia=None, id_ruta_punto=None):
        cursor = self.connection.cursor()
        try:
            sql = """
                INSERT INTO evidencias (
                    id_incidencia,
                    id_ruta_punto,
                    tipo_referencia,
                    ruta_archivo
                ) VALUES (%s, %s, %s, %s)
            """
            cursor.execute(sql, (
                id_incidencia,
                id_ruta_punto,
                tipo_referencia,
                ruta_archivo
            ))
            return cursor.lastrowid
        finally:
            cursor.close()

    def listar_por_ruta(self, ruta_id):
        cursor = self.connection.cursor()
        try:
            sql = """
                SELECT
                    i.id             AS incidencia_id,
                    i.id_ruta_punto,
                    i.id_usuario,
                    u.nombre         AS nombre_usuario,
                    u.rol            AS rol_usuario,
                    i.tipo,
                    i.descripcion,
                    i.estado,
                    i.observacion_revision,
                    i.fecha_registro,
                    rp.id_ruta,
                    rp.orden         AS orden_punto,
                    p.nombre         AS nombre_punto,
                    p.direccion      AS direccion_punto
                FROM incidencias i
                INNER JOIN ruta_puntos rp       ON rp.id = i.id_ruta_punto
                INNER JOIN puntos_recoleccion p ON p.id = rp.id_punto
                INNER JOIN usuarios u           ON u.id = i.id_usuario
                WHERE rp.id_ruta = %s
                ORDER BY i.fecha_registro DESC
            """
            cursor.execute(sql, (ruta_id,))
            incidencias = cursor.fetchall()

            for inc in incidencias:
                sql_ev = """
                    SELECT id, id_incidencia, id_ruta_punto, ruta_archivo, fecha_registro
                    FROM evidencias
                    WHERE id_incidencia = %s
                """
                cursor.execute(sql_ev, (inc["incidencia_id"],))
                inc["evidencias"] = cursor.fetchall()

            return incidencias
        finally:
            cursor.close()

    def listar_por_usuario(self, usuario_id):
        cursor = self.connection.cursor()
        try:
            sql = """
                SELECT
                    i.id             AS incidencia_id,
                    i.id_ruta_punto,
                    i.id_usuario,
                    u.nombre         AS nombre_usuario,
                    u.rol            AS rol_usuario,
                    i.tipo,
                    i.descripcion,
                    i.estado,
                    i.observacion_revision,
                    i.fecha_registro,
                    rp.id_ruta,
                    r.codigo         AS codigo_ruta,
                    rp.orden         AS orden_punto,
                    p.nombre         AS nombre_punto,
                    p.direccion      AS direccion_punto
                FROM incidencias i
                INNER JOIN ruta_puntos rp       ON rp.id = i.id_ruta_punto
                INNER JOIN rutas r              ON r.id = rp.id_ruta
                INNER JOIN puntos_recoleccion p ON p.id = rp.id_punto
                INNER JOIN usuarios u           ON u.id = i.id_usuario
                WHERE i.id_usuario = %s OR r.id_operario = %s
                ORDER BY i.fecha_registro DESC
            """
            cursor.execute(sql, (usuario_id, usuario_id))
            incidencias = cursor.fetchall()

            for inc in incidencias:
                sql_ev = """
                    SELECT id, id_incidencia, id_ruta_punto, ruta_archivo, fecha_registro
                    FROM evidencias
                    WHERE id_incidencia = %s
                """
                cursor.execute(sql_ev, (inc["incidencia_id"],))
                inc["evidencias"] = cursor.fetchall()

            return incidencias
        finally:
            cursor.close()

    def buscar_por_id(self, incidencia_id):
        cursor = self.connection.cursor()
        try:
            sql = """
                SELECT
                    i.id             AS incidencia_id,
                    i.id_ruta_punto,
                    i.id_usuario,
                    u.nombre         AS nombre_usuario,
                    i.tipo,
                    i.descripcion,
                    i.estado,
                    i.observacion_revision,
                    i.fecha_registro,
                    rp.id_ruta,
                    r.id_operario    AS ruta_operario_id,
                    r.codigo         AS codigo_ruta,
                    r.estado         AS estado_ruta,
                    p.nombre         AS nombre_punto
                FROM incidencias i
                INNER JOIN ruta_puntos rp       ON rp.id = i.id_ruta_punto
                INNER JOIN rutas r              ON r.id = rp.id_ruta
                INNER JOIN puntos_recoleccion p ON p.id = rp.id_punto
                INNER JOIN usuarios u           ON u.id = i.id_usuario
                WHERE i.id = %s
                LIMIT 1
            """
            cursor.execute(sql, (incidencia_id,))
            incidencia = cursor.fetchone()
            if incidencia:
                sql_ev = """
                    SELECT id, id_incidencia, id_ruta_punto, ruta_archivo, fecha_registro
                    FROM evidencias
                    WHERE id_incidencia = %s
                """
                cursor.execute(sql_ev, (incidencia_id,))
                incidencia["evidencias"] = cursor.fetchall()
            return incidencia
        finally:
            cursor.close()

    def actualizar_estado(self, incidencia_id, nuevo_estado, observacion_revision=None):
        cursor = self.connection.cursor()
        try:
            sql = """
                UPDATE incidencias
                SET estado = %s,
                    observacion_revision = COALESCE(%s, observacion_revision)
                WHERE id = %s
            """
            cursor.execute(sql, (nuevo_estado, observacion_revision, incidencia_id))
            return cursor.rowcount
        finally:
            cursor.close()
