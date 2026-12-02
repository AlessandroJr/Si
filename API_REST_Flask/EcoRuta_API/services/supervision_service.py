from datetime import date
from database import get_connection
from repositories.supervision_repository import SupervisionRepository
from services.ruta_service import RutaService


class SupervisionService:
    def obtener_resumen(self, fecha=None):
        RutaService().verificar_rutas_fuera_de_horario()
        fecha_consulta = fecha if fecha else date.today().strftime("%Y-%m-%d")

        connection = get_connection()
        try:
            repository = SupervisionRepository(connection)
            resumen = repository.obtener_resumen_kpis(fecha_consulta)
            return resumen, "Resumen de supervisión obtenido correctamente", 200
        finally:
            connection.close()

    def obtener_rutas_activas(self):
        RutaService().verificar_rutas_fuera_de_horario()
        connection = get_connection()
        try:
            from repositories.ruta_repository import RutaRepository
            repo = RutaRepository(connection)
            rutas = repo.listar(estado="En curso")

            cursor = connection.cursor()
            try:
                for r in rutas:
                    r_id = r["id"]
                    cursor.execute("""
                        SELECT 
                            rp.id,
                            rp.orden,
                            rp.estado,
                            rp.fecha_atencion,
                            COALESCE(rp.lat_registro, p.latitud) AS lat_punto,
                            COALESCE(rp.lon_registro, p.longitud) AS lon_punto,
                            p.nombre AS nombre_punto,
                            p.direccion
                        FROM ruta_puntos rp
                        INNER JOIN puntos_recoleccion p ON p.id = rp.id_punto
                        WHERE rp.id_ruta = %s
                        ORDER BY rp.orden ASC
                    """, (r_id,))
                    puntos = cursor.fetchall()

                    ultimo_atendido = None
                    siguiente_pendiente = None
                    for pt in puntos:
                        if pt["estado"] in ("Atendido", "Con Incidencia"):
                            ultimo_atendido = pt
                        elif pt["estado"] == "Pendiente" and siguiente_pendiente is None:
                            siguiente_pendiente = pt

                    pto_ref = ultimo_atendido or (puntos[0] if puntos else None)

                    if pto_ref and pto_ref.get("lat_punto") is not None and pto_ref.get("lon_punto") is not None:
                        hora_reg = pto_ref.get("fecha_atencion")
                        hora_str = hora_reg.strftime("%H:%M:%S") if hasattr(hora_reg, "strftime") else str(hora_reg or r.get("hora_inicio") or "")
                        r["ubicacion_actual"] = {
                            "latitud": float(pto_ref["lat_punto"]),
                            "longitud": float(pto_ref["lon_punto"]),
                            "ultimo_punto": ultimo_atendido["nombre_punto"] if ultimo_atendido else "Saliendo hacia primera parada",
                            "siguiente_punto": siguiente_pendiente["nombre_punto"] if siguiente_pendiente else "Todas las paradas recorridas",
                            "direccion": pto_ref.get("direccion", ""),
                            "hora_registro": hora_str
                        }
                    else:
                        r["ubicacion_actual"] = None
            finally:
                cursor.close()

            return rutas, "Rutas activas en curso obtenidas correctamente", 200
        finally:
            connection.close()

    def obtener_incidencias_recientes(self):
        RutaService().verificar_rutas_fuera_de_horario()
        connection = get_connection()
        try:
            repository = SupervisionRepository(connection)
            resumen = repository.obtener_resumen_kpis(date.today().strftime("%Y-%m-%d"))
            incidencias = resumen.get("incidencias_recientes", [])
            return incidencias, "Incidencias recientes obtenidas correctamente", 200
        finally:
            connection.close()
