class PuntoRepository:
    def __init__(self, connection):
        self.connection = connection

    def listar_activos(self):
        cursor = self.connection.cursor()
        try:
            sql = """
                SELECT id, codigo_qr, nombre, direccion, latitud, longitud, radio_validacion, estado
                FROM puntos_recoleccion
                WHERE estado = 1
                ORDER BY id ASC
            """
            cursor.execute(sql)
            return cursor.fetchall()
        finally:
            cursor.close()

    def buscar_por_qr(self, codigo_qr):
        cursor = self.connection.cursor()
        try:
            sql = """
                SELECT
                    id,
                    codigo_qr,
                    nombre,
                    direccion,
                    latitud,
                    longitud,
                    radio_validacion,
                    estado
                FROM puntos_recoleccion
                WHERE codigo_qr = %s
                LIMIT 1
            """
            cursor.execute(sql, (codigo_qr,))
            return cursor.fetchone()
        finally:
            cursor.close()

    def buscar_por_id(self, punto_id):
        cursor = self.connection.cursor()
        try:
            sql = """
                SELECT
                    id,
                    codigo_qr,
                    nombre,
                    direccion,
                    latitud,
                    longitud,
                    radio_validacion,
                    estado
                FROM puntos_recoleccion
                WHERE id = %s
                LIMIT 1
            """
            cursor.execute(sql, (punto_id,))
            return cursor.fetchone()
        finally:
            cursor.close()

    def crear(self, codigo_qr, nombre, direccion, latitud, longitud, radio_validacion=50):
        cursor = self.connection.cursor()
        try:
            sql = """
                INSERT INTO puntos_recoleccion (codigo_qr, nombre, direccion, latitud, longitud, radio_validacion, estado)
                VALUES (%s, %s, %s, %s, %s, %s, 1)
            """
            cursor.execute(sql, (
                codigo_qr,
                nombre,
                direccion,
                latitud,
                longitud,
                radio_validacion
            ))
            nuevo_id = cursor.lastrowid
            return self.buscar_por_id(nuevo_id)
        finally:
            cursor.close()

    def actualizar(self, punto_id, nombre, direccion, latitud, longitud, radio_validacion, estado=1):
        cursor = self.connection.cursor()
        try:
            sql = """
                UPDATE puntos_recoleccion
                SET nombre = %s, direccion = %s, latitud = %s, longitud = %s, radio_validacion = %s, estado = %s
                WHERE id = %s
            """
            cursor.execute(sql, (nombre, direccion, latitud, longitud, radio_validacion, estado, punto_id))
            return cursor.rowcount
        finally:
            cursor.close()

    def eliminar(self, punto_id):
        cursor = self.connection.cursor()
        try:
            cursor.execute("DELETE FROM ruta_puntos WHERE id_punto = %s", (punto_id,))
            cursor.execute("DELETE FROM puntos_recoleccion WHERE id = %s", (punto_id,))
            return cursor.rowcount
        finally:
            cursor.close()

    def obtener_ruta_punto_por_id(self, ruta_punto_id):
        cursor = self.connection.cursor()
        try:
            sql = """
                SELECT
                    rp.id            AS ruta_punto_id,
                    rp.id_ruta,
                    rp.id_punto,
                    rp.orden,
                    rp.estado        AS estado_punto,
                    rp.fecha_atencion,
                    rp.lat_registro,
                    rp.lon_registro,
                    rp.observacion,
                    p.codigo_qr,
                    p.nombre         AS nombre_punto,
                    p.direccion,
                    p.latitud        AS latitud_esperada,
                    p.longitud       AS longitud_esperada,
                    p.radio_validacion,
                    r.codigo         AS codigo_ruta,
                    r.estado         AS estado_ruta,
                    r.id_operario
                FROM ruta_puntos rp
                INNER JOIN puntos_recoleccion p ON p.id = rp.id_punto
                INNER JOIN rutas r              ON r.id = rp.id_ruta
                WHERE rp.id = %s
                LIMIT 1
            """
            cursor.execute(sql, (ruta_punto_id,))
            return cursor.fetchone()
        finally:
            cursor.close()

    def registrar_atencion(self, ruta_punto_id, fecha_atencion, lat_registro, lon_registro, observacion):
        cursor = self.connection.cursor()
        try:
            sql = """
                UPDATE ruta_puntos
                SET
                    estado = 'Atendido',
                    fecha_atencion = %s,
                    lat_registro = %s,
                    lon_registro = %s,
                    observacion = %s
                WHERE id = %s
            """
            cursor.execute(sql, (
                fecha_atencion,
                lat_registro,
                lon_registro,
                observacion,
                ruta_punto_id
            ))
            return cursor.rowcount
        finally:
            cursor.close()

    def guardar_evidencia_atencion(self, id_ruta_punto, ruta_archivo):
        cursor = self.connection.cursor()
        try:
            sql = """
                INSERT INTO evidencias (id_incidencia, id_ruta_punto, tipo_referencia, ruta_archivo)
                VALUES (NULL, %s, 'Atencion', %s)
            """
            cursor.execute(sql, (id_ruta_punto, ruta_archivo))
            return cursor.lastrowid
        finally:
            cursor.close()

    def obtener_primer_punto_previo_pendiente(self, id_ruta, orden_actual):
        cursor = self.connection.cursor()
        try:
            sql = """
                SELECT rp.id, rp.orden, p.nombre
                FROM ruta_puntos rp
                INNER JOIN puntos_recoleccion p ON p.id = rp.id_punto
                WHERE rp.id_ruta = %s
                  AND rp.orden < %s
                  AND rp.estado = 'Pendiente'
                ORDER BY rp.orden ASC
                LIMIT 1
            """
            cursor.execute(sql, (id_ruta, orden_actual))
            return cursor.fetchone()
        finally:
            cursor.close()
