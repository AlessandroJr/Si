class RutaRepository:
    def __init__(self, connection):
        self.connection = connection

    def listar(self, id_operario=None, fecha=None, estado=None, turno=None, vigencia=None):
        cursor = self.connection.cursor()
        try:
            sql = """
                SELECT
                    r.id,
                    r.id                                      AS ruta_id,
                    r.codigo,
                    r.codigo                                  AS nombre,
                    r.fecha,
                    r.turno,
                    r.estado,
                    r.hora_inicio,
                    r.hora_fin,
                    r.id_operario,
                    r.id_operario                             AS operario_id,
                    COALESCE(u.nombre, 'Sin asignar')         AS nombre_operario,
                    r.id_vehiculo,
                    r.id_vehiculo                             AS vehiculo_id,
                    COALESCE(v.placa, 'Sin asignar')          AS placa_vehiculo,
                    COALESCE(v.tipo, 'Sin asignar')           AS tipo_vehiculo,
                    COUNT(rp.id)                              AS total_puntos,
                    COALESCE(SUM(rp.estado = 'Atendido'), 0)  AS puntos_atendidos,
                    COALESCE(SUM(rp.estado = 'Con Incidencia'), 0) AS puntos_incidencia,
                    COALESCE(
                        ROUND(
                            SUM(rp.estado = 'Atendido') * 100.0 / NULLIF(COUNT(rp.id), 0),
                            1
                        ),
                        0.0
                    )                                         AS porcentaje_avance
                FROM rutas r
                LEFT  JOIN usuarios  u  ON u.id = r.id_operario
                LEFT  JOIN vehiculos v  ON v.id = r.id_vehiculo
                LEFT  JOIN ruta_puntos rp ON rp.id_ruta = r.id
                WHERE 1 = 1
            """
            params = []

            if id_operario:
                sql += " AND r.id_operario = %s"
                params.append(id_operario)

            if fecha:
                partes = str(fecha).strip().split("-")
                if len(partes) == 3 and len(partes[0]) == 2 and len(partes[2]) == 4:
                    fecha_norm = f"{partes[2]}-{partes[1]}-{partes[0]}"
                else:
                    fecha_norm = str(fecha).strip()
                sql += " AND r.fecha = %s"
                params.append(fecha_norm)

            if estado:
                sql += " AND r.estado = %s"
                params.append(estado)

            if turno:
                sql += " AND r.turno = %s"
                params.append(turno)

            if vigencia in ("hoy", "today"):
                sql += " AND r.fecha = CURDATE()"
            elif vigencia in ("vigente", "vigentes", "futuras"):
                sql += " AND r.fecha >= CURDATE() AND r.estado IN ('Programada', 'En curso')"
            elif vigencia in ("pasada", "pasadas", "vencida", "vencidas"):
                sql += " AND r.fecha < CURDATE()"

            sql += " GROUP BY r.id ORDER BY r.fecha DESC, r.id DESC"

            cursor.execute(sql, tuple(params))
            return cursor.fetchall()
        finally:
            cursor.close()

    def obtener_por_id(self, ruta_id):
        cursor = self.connection.cursor()
        try:
            sql = """
                SELECT
                    r.id,
                    r.id                                      AS ruta_id,
                    r.codigo,
                    r.codigo                                  AS nombre,
                    r.fecha,
                    r.turno,
                    r.estado,
                    r.hora_inicio,
                    r.hora_fin,
                    r.fecha_creacion,
                    r.id_operario,
                    r.id_operario                             AS operario_id,
                    COALESCE(u.nombre, 'Sin asignar')         AS nombre_operario,
                    COALESCE(u.correo, 'Sin asignar')         AS correo_operario,
                    r.id_vehiculo,
                    r.id_vehiculo                             AS vehiculo_id,
                    COALESCE(v.placa, 'Sin asignar')          AS placa_vehiculo,
                    COALESCE(v.tipo, 'Sin asignar')           AS tipo_vehiculo,
                    COALESCE(v.capacidad, 0)                  AS capacidad_vehiculo,
                    COUNT(rp.id)                              AS total_puntos,
                    COALESCE(SUM(rp.estado = 'Atendido'), 0)  AS puntos_atendidos,
                    COALESCE(SUM(rp.estado = 'Con Incidencia'), 0) AS puntos_incidencia,
                    COALESCE(
                        ROUND(
                            SUM(rp.estado = 'Atendido') * 100.0 / NULLIF(COUNT(rp.id), 0),
                            1
                        ),
                        0.0
                    )                                         AS porcentaje_avance
                FROM rutas r
                LEFT  JOIN usuarios  u  ON u.id = r.id_operario
                LEFT  JOIN vehiculos v  ON v.id = r.id_vehiculo
                LEFT  JOIN ruta_puntos rp ON rp.id_ruta = r.id
                WHERE r.id = %s
                GROUP BY r.id
                LIMIT 1
            """
            cursor.execute(sql, (ruta_id,))
            return cursor.fetchone()
        finally:
            cursor.close()

    def obtener_puntos_de_ruta(self, ruta_id):
        cursor = self.connection.cursor()
        try:
            sql = """
                SELECT
                    rp.id            AS ruta_punto_id,
                    rp.id_ruta,
                    rp.id_punto,
                    rp.orden,
                    rp.estado,
                    rp.fecha_atencion,
                    rp.lat_registro,
                    rp.lon_registro,
                    rp.observacion,
                    p.codigo_qr,
                    p.nombre         AS nombre_punto,
                    p.direccion,
                    p.latitud,
                    p.longitud,
                    p.radio_validacion,
                    (
                        SELECT e.ruta_archivo
                        FROM evidencias e
                        WHERE e.id_ruta_punto = rp.id
                        ORDER BY e.id DESC
                        LIMIT 1
                    )                AS foto_evidencia,
                    (
                        SELECT i.estado
                        FROM incidencias i
                        WHERE i.id_ruta_punto = rp.id
                        ORDER BY i.id DESC
                        LIMIT 1
                    )                AS estado_incidencia
                FROM ruta_puntos rp
                INNER JOIN puntos_recoleccion p ON p.id = rp.id_punto
                WHERE rp.id_ruta = %s
                ORDER BY rp.orden ASC
            """
            cursor.execute(sql, (ruta_id,))
            return cursor.fetchall()
        finally:
            cursor.close()

    def asignar(self, ruta_id, id_operario, id_vehiculo):
        cursor = self.connection.cursor()
        try:
            sql = """
                UPDATE rutas
                SET id_operario = %s, id_vehiculo = %s
                WHERE id = %s
            """
            cursor.execute(sql, (id_operario, id_vehiculo, ruta_id))
            return cursor.rowcount
        finally:
            cursor.close()

    def iniciar(self, ruta_id, hora_inicio=None):
        cursor = self.connection.cursor()
        try:
            sql = """
                UPDATE rutas
                SET estado = 'En curso', hora_inicio = COALESCE(%s, hora_inicio, NOW())
                WHERE id = %s
            """
            cursor.execute(sql, (hora_inicio, ruta_id))
            return cursor.rowcount
        finally:
            cursor.close()

    def finalizar(self, ruta_id):
        cursor = self.connection.cursor()
        try:
            sql = """
                UPDATE rutas
                SET estado = 'Finalizada', hora_fin = NOW()
                WHERE id = %s
            """
            cursor.execute(sql, (ruta_id,))
            return cursor.rowcount
        finally:
            cursor.close()

    def actualizar_estado(self, ruta_id, nuevo_estado, fecha=None, turno=None):
        cursor = self.connection.cursor()
        try:
            campos = ["estado = %s"]
            valores = [nuevo_estado]
            if fecha:
                campos.append("fecha = %s")
                valores.append(str(fecha).strip())
            if turno:
                campos.append("turno = %s")
                valores.append(str(turno).strip())
            if nuevo_estado == "Programada":
                campos.append("hora_inicio = NULL")
                campos.append("hora_fin = NULL")
            elif nuevo_estado == "En curso":
                campos.append("hora_fin = NULL")

            valores.append(ruta_id)
            sql = f"UPDATE rutas SET {', '.join(campos)} WHERE id = %s"
            cursor.execute(sql, tuple(valores))
            return cursor.rowcount
        finally:
            cursor.close()

    def contar_puntos_pendientes(self, ruta_id):
        cursor = self.connection.cursor()
        try:
            sql = """
                SELECT COUNT(*) AS pendientes
                FROM ruta_puntos
                WHERE id_ruta = %s AND estado = 'Pendiente'
            """
            cursor.execute(sql, (ruta_id,))
            resultado = cursor.fetchone()
            return resultado["pendientes"] if resultado else 0
        finally:
            cursor.close()

    def registrar_historial(self, id_ruta, id_usuario, estado_anterior, estado_nuevo, comentario=None):
        cursor = self.connection.cursor()
        try:
            sql = """
                INSERT INTO historial_ruta (
                    id_ruta,
                    id_usuario,
                    estado_anterior,
                    estado_nuevo,
                    comentario
                ) VALUES (%s, %s, %s, %s, %s)
            """
            cursor.execute(sql, (
                id_ruta,
                id_usuario,
                estado_anterior,
                estado_nuevo,
                comentario
            ))
            return cursor.lastrowid
        finally:
            cursor.close()

    def obtener_historial(self, ruta_id):
        cursor = self.connection.cursor()
        try:
            sql = """
                SELECT
                    h.id,
                    h.id_ruta,
                    h.id_usuario,
                    u.nombre          AS usuario_nombre,
                    u.rol             AS usuario_rol,
                    h.estado_anterior,
                    h.estado_nuevo,
                    h.comentario,
                    h.fecha_registro
                FROM historial_ruta h
                INNER JOIN usuarios u ON u.id = h.id_usuario
                WHERE h.id_ruta = %s
                ORDER BY h.fecha_registro DESC
            """
            cursor.execute(sql, (ruta_id,))
            return cursor.fetchall()
        finally:
            cursor.close()

    def eliminar(self, ruta_id):
        cursor = self.connection.cursor()
        try:
            sql = "DELETE FROM rutas WHERE id = %s"
            cursor.execute(sql, (ruta_id,))
            return cursor.rowcount
        finally:
            cursor.close()

    def crear(self, codigo, fecha, turno, id_operario, id_vehiculo, estado='Programada'):
        cursor = self.connection.cursor()
        try:
            sql = """
                INSERT INTO rutas (codigo, fecha, turno, id_operario, id_vehiculo, estado)
                VALUES (%s, %s, %s, %s, %s, %s)
            """
            cursor.execute(sql, (codigo, fecha, turno, id_operario, id_vehiculo, estado))
            return cursor.lastrowid
        finally:
            cursor.close()

    def agregar_punto(self, id_ruta, id_punto, orden, estado='Pendiente'):
        cursor = self.connection.cursor()
        try:
            sql = """
                INSERT INTO ruta_puntos (id_ruta, id_punto, orden, estado)
                VALUES (%s, %s, %s, %s)
            """
            cursor.execute(sql, (id_ruta, id_punto, orden, estado))
            return cursor.lastrowid
        finally:
            cursor.close()

    def buscar_por_codigo(self, codigo):
        cursor = self.connection.cursor()
        try:
            sql = "SELECT id, codigo FROM rutas WHERE codigo = %s LIMIT 1"
            cursor.execute(sql, (codigo,))
            return cursor.fetchone()
        finally:
            cursor.close()

    def eliminar(self, ruta_id):
        cursor = self.connection.cursor()
        try:
            cursor.execute("DELETE FROM evidencias WHERE id_ruta_punto IN (SELECT id FROM ruta_puntos WHERE id_ruta = %s)", (ruta_id,))
            cursor.execute("DELETE FROM incidencias WHERE id_ruta_punto IN (SELECT id FROM ruta_puntos WHERE id_ruta = %s)", (ruta_id,))
            cursor.execute("DELETE FROM historial_ruta WHERE id_ruta = %s", (ruta_id,))
            cursor.execute("DELETE FROM ruta_puntos WHERE id_ruta = %s", (ruta_id,))
            cursor.execute("DELETE FROM rutas WHERE id = %s", (ruta_id,))
            return cursor.rowcount
        finally:
            cursor.close()
