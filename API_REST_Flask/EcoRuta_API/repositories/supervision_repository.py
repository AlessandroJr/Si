class SupervisionRepository:
    def __init__(self, connection):
        self.connection = connection

    def obtener_resumen_kpis(self, fecha):
        cursor = self.connection.cursor()
        try:
            sql_rutas = """
                SELECT
                    COUNT(*)                                          AS total_rutas,
                    COALESCE(SUM(estado = 'Programada'), 0)           AS rutas_programadas,
                    COALESCE(SUM(estado = 'En curso'), 0)             AS rutas_en_curso,
                    COALESCE(SUM(estado = 'Finalizada'), 0)           AS rutas_finalizadas,
                    COALESCE(SUM(estado = 'Observada'), 0)            AS rutas_observadas
                FROM rutas
                WHERE fecha = %s
            """
            cursor.execute(sql_rutas, (fecha,))
            kpis_rutas = cursor.fetchone() or {}

            sql_puntos = """
                SELECT
                    COUNT(rp.id)                                      AS total_puntos,
                    COALESCE(SUM(rp.estado = 'Atendido'), 0)          AS puntos_atendidos,
                    COALESCE(SUM(rp.estado = 'Pendiente'), 0)         AS puntos_pendientes,
                    COALESCE(SUM(rp.estado = 'Con Incidencia'), 0)    AS puntos_con_incidencia,
                    COALESCE(
                        ROUND(
                            SUM(rp.estado = 'Atendido') * 100.0 / NULLIF(COUNT(rp.id), 0),
                            1
                        ),
                        0.0
                    )                                                 AS porcentaje_avance_global
                FROM ruta_puntos rp
                INNER JOIN rutas r ON r.id = rp.id_ruta
                WHERE r.fecha = %s
            """
            cursor.execute(sql_puntos, (fecha,))
            kpis_puntos = cursor.fetchone() or {}

            sql_incidencias = """
                SELECT
                    COUNT(i.id)                                       AS total_incidencias,
                    COALESCE(SUM(i.estado = 'Registrada'), 0)         AS incidencias_registradas,
                    COALESCE(SUM(i.estado = 'Revisada'), 0)           AS incidencias_revisadas,
                    COALESCE(SUM(i.estado = 'Resuelta'), 0)           AS incidencias_resueltas
                FROM incidencias i
                WHERE DATE(i.fecha_registro) = %s
            """
            cursor.execute(sql_incidencias, (fecha,))
            kpis_incidencias = cursor.fetchone() or {}

            sql_incidencias_lista = """
                SELECT
                    i.id AS incidencia_id,
                    i.tipo,
                    i.descripcion,
                    i.estado,
                    i.fecha_registro,
                    r.id AS id_ruta,
                    r.codigo AS codigo_ruta,
                    p.nombre AS nombre_punto,
                    u.nombre AS nombre_operario
                FROM incidencias i
                INNER JOIN ruta_puntos rp       ON rp.id = i.id_ruta_punto
                INNER JOIN rutas r              ON r.id = rp.id_ruta
                INNER JOIN puntos_recoleccion p ON p.id = rp.id_punto
                INNER JOIN usuarios u           ON u.id = i.id_usuario
                ORDER BY i.fecha_registro DESC
                LIMIT 100
            """
            cursor.execute(sql_incidencias_lista)
            incidencias_recientes = cursor.fetchall()

            return {
                "fecha": str(fecha),
                "rutas": kpis_rutas,
                "puntos": kpis_puntos,
                "incidencias": kpis_incidencias,
                "incidencias_recientes": incidencias_recientes
            }
        finally:
            cursor.close()
