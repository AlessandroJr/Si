from database import get_connection
from repositories.incidencia_repository import IncidenciaRepository
from repositories.punto_repository import PuntoRepository
from repositories.ruta_repository import RutaRepository
from repositories.operacion_repository import OperacionRepository
from utils.upload_security import guardar_imagen_evidencia
from firebase.fcm import notificar_rol, notificar_usuario

TIPOS_PERMITIDOS = (
    "Acceso bloqueado",
    "Contenedor dañado",
    "Vehículo",
    "Otro"
)

ESTADOS_INCIDENCIA = ("Registrada", "Revisada", "Resuelta")


class IncidenciaService:
    def registrar(self, ruta_punto_id, usuario_id, tipo, descripcion, foto_file=None, client_operation_id=None):
        if not tipo or tipo not in TIPOS_PERMITIDOS:
            return None, f"Tipo de incidencia inválido. Permitidos: {list(TIPOS_PERMITIDOS)}", 400

        if not descripcion or not str(descripcion).strip():
            return None, "La descripción de la incidencia es obligatoria", 400

        if not foto_file or not getattr(foto_file, "filename", ""):
            return None, "La evidencia fotográfica es obligatoria para reportar una incidencia", 400

        connection = get_connection()
        try:
            connection.begin()
            op_repo = OperacionRepository(connection)

            # Idempotencia para reintentos de WorkManager (Sección 10)
            if client_operation_id:
                op_previa = op_repo.buscar_por_id(client_operation_id)
                if op_previa:
                    connection.rollback()
                    respuesta = op_previa.get("respuesta") or {
                        "ruta_punto_id": ruta_punto_id,
                        "estado": "Registrada"
                    }
                    respuesta["duplicado_evitado"] = True
                    return respuesta, "Incidencia ya sincronizada previamente (idempotencia)", 200

            punto_repo = PuntoRepository(connection)
            incidencia_repo = IncidenciaRepository(connection)

            rp = punto_repo.obtener_ruta_punto_por_id(ruta_punto_id)
            if not rp:
                connection.rollback()
                return None, "El punto de ruta no existe", 404

            if str(rp["id_operario"]) != str(usuario_id):
                connection.rollback()
                return None, "No puedes registrar incidencias en este punto: no estás asignado a esta ruta", 403

            if rp.get("estado_ruta") == "Finalizada":
                connection.rollback()
                return None, "La ruta ya se encuentra finalizada. No se pueden registrar incidencias", 409

            if rp.get("estado_ruta") == "Observada":
                connection.rollback()
                return None, "La ruta se encuentra en estado 'Observada'. No se pueden registrar incidencias operativas en este estado", 409

            if rp.get("estado_ruta") == "Programada":
                connection.rollback()
                return None, "No puedes reportar incidencias: el recorrido de la ruta aún no ha iniciado", 400

            incidencia_id = incidencia_repo.crear_incidencia(
                id_ruta_punto=ruta_punto_id,
                id_usuario=usuario_id,
                tipo=tipo,
                descripcion=descripcion.strip(),
                estado="Registrada"
            )

            incidencia_repo.marcar_ruta_punto_con_incidencia(ruta_punto_id)

            nombre_archivo_guardado = None
            if foto_file and getattr(foto_file, "filename", ""):
                ruta_relativa, error_foto = guardar_imagen_evidencia(
                    foto_file, prefijo=f"incidencia_{incidencia_id}"
                )
                if error_foto:
                    connection.rollback()
                    return None, error_foto, 400

                incidencia_repo.guardar_evidencia(
                    ruta_archivo=ruta_relativa,
                    tipo_referencia="Incidencia",
                    id_incidencia=incidencia_id,
                    id_ruta_punto=ruta_punto_id
                )
                nombre_archivo_guardado = ruta_relativa

            data = {
                "incidencia_id": incidencia_id,
                "ruta_punto_id": ruta_punto_id,
                "id_ruta": rp["id_ruta"],
                "tipo": tipo,
                "descripcion": descripcion.strip(),
                "estado": "Registrada",
                "evidencia": nombre_archivo_guardado
            }

            if client_operation_id:
                op_repo.registrar(client_operation_id, "INCIDENCIA", incidencia_id, data)

            connection.commit()
            id_ruta = rp["id_ruta"]
            codigo_ruta = rp["codigo_ruta"]
            nombre_punto = rp["nombre_punto"]
        except Exception:
            connection.rollback()
            raise
        finally:
            connection.close()

        # Notificación FCM fuera de la transacción hacia Supervisores y Fiscalizadores cuando se registra una incidencia
        notificar_rol(
            rol="Supervisor",
            id_ruta=id_ruta,
            tipo="INCIDENCIA_REGISTRADA",
            title=f"Incidencia registrada en {codigo_ruta}: {tipo}",
            body=f"{nombre_punto} - {descripcion.strip()[:90]}",
            data_extra={
                "tipo": "INCIDENCIA_REGISTRADA",
                "id_ruta": id_ruta,
                "id_incidencia": incidencia_id
            }
        )

        notificar_rol(
            rol="Fiscalizador",
            id_ruta=id_ruta,
            tipo="INCIDENCIA_REGISTRADA",
            title=f"Nueva incidencia en ruta {codigo_ruta}: {tipo}",
            body=f"Parada: {nombre_punto} - {descripcion.strip()[:90]}",
            data_extra={
                "tipo": "INCIDENCIA_REGISTRADA",
                "id_ruta": id_ruta,
                "id_incidencia": incidencia_id
            }
        )

        return data, "Incidencia registrada correctamente", 201

    def actualizar_estado(self, incidencia_id, nuevo_estado, observacion, usuario_id, rol):
        if nuevo_estado not in ESTADOS_INCIDENCIA:
            return None, f"Estado inválido. Permitidos: {list(ESTADOS_INCIDENCIA)}", 400

        connection = get_connection()
        try:
            connection.begin()
            incidencia_repo = IncidenciaRepository(connection)
            ruta_repo = RutaRepository(connection)

            incidencia = incidencia_repo.buscar_por_id(incidencia_id)
            if not incidencia:
                connection.rollback()
                return None, "Incidencia no encontrada", 404

            obs_limpia = observacion.strip() if observacion and str(observacion).strip() else None
            incidencia_repo.actualizar_estado(incidencia_id, nuevo_estado, obs_limpia)

            if nuevo_estado == "Resuelta":
                incidencia_repo.actualizar_estado_punto(incidencia["id_ruta_punto"], "Atendido")

            ruta_repo.registrar_historial(
                id_ruta=incidencia["id_ruta"],
                id_usuario=usuario_id,
                estado_anterior=incidencia["estado_ruta"],
                estado_nuevo=incidencia["estado_ruta"],
                comentario=f"Incidencia #{incidencia_id} ({incidencia['tipo']}) -> {nuevo_estado}"
                + (f": {obs_limpia}" if obs_limpia else "")
            )
            connection.commit()

            id_ruta = incidencia["id_ruta"]
            codigo_ruta = incidencia["codigo_ruta"]
            operario_id = incidencia["ruta_operario_id"]
        except Exception:
            connection.rollback()
            raise
        finally:
            connection.close()

        # Notificación al Fiscalizador cuando otro rol resuelve una incidencia
        if nuevo_estado == "Resuelta" and rol != "Fiscalizador":
            notificar_rol(
                rol="Fiscalizador",
                id_ruta=id_ruta,
                tipo="INCIDENCIA_RESUELTA",
                title=f"Incidencia resuelta ({codigo_ruta})",
                body=obs_limpia or f"Se ha resuelto la incidencia #{incidencia_id} ({incidencia.get('tipo', '')}) en la ruta {codigo_ruta}.",
                data_extra={
                    "tipo": "INCIDENCIA_RESUELTA",
                    "id_ruta": id_ruta,
                    "id_incidencia": incidencia_id
                },
                exclude_usuario_id=usuario_id
            )

        if rol == "Fiscalizador":
            notificar_rol(
                rol="Supervisor",
                id_ruta=id_ruta,
                tipo="OBSERVACION_FISCALIZADOR",
                title=f"Incidencia {nuevo_estado} ({codigo_ruta})",
                body=obs_limpia or f"El fiscalizador actualizó la incidencia #{incidencia_id}.",
                data_extra={
                    "tipo": "OBSERVACION_FISCALIZADOR",
                    "id_ruta": id_ruta,
                    "id_incidencia": incidencia_id
                },
                exclude_usuario_id=usuario_id
            )
            if operario_id and str(operario_id) != str(usuario_id):
                notificar_usuario(
                    usuario_id=int(operario_id),
                    id_ruta=id_ruta,
                    tipo="OBSERVACION_FISCALIZADOR",
                    title=f"Incidencia {nuevo_estado} ({codigo_ruta})",
                    body=obs_limpia or f"El fiscalizador revisó la incidencia #{incidencia_id}.",
                    data_extra={
                        "tipo": "OBSERVACION_FISCALIZADOR",
                        "id_ruta": id_ruta,
                        "id_incidencia": incidencia_id
                    }
                )
        elif rol in ("Supervisor", "Administrador") and operario_id and str(operario_id) != str(usuario_id):
            notificar_usuario(
                usuario_id=int(operario_id),
                id_ruta=id_ruta,
                tipo="INCIDENCIA_ACTUALIZADA",
                title=f"Incidencia {nuevo_estado} ({codigo_ruta})",
                body=obs_limpia or f"El supervisor actualizó la incidencia #{incidencia_id} a {nuevo_estado}.",
                data_extra={
                    "tipo": "INCIDENCIA_ACTUALIZADA",
                    "id_ruta": id_ruta,
                    "id_incidencia": incidencia_id
                }
            )

        return {
            "incidencia_id": incidencia_id,
            "estado": nuevo_estado,
            "observacion_revision": obs_limpia
        }, "Estado de incidencia actualizado correctamente", 200

    def obtener(self, incidencia_id, rol_usuario=None, usuario_id=None):
        connection = get_connection()
        try:
            incidencia_repo = IncidenciaRepository(connection)
            incidencia = incidencia_repo.buscar_por_id(incidencia_id)
            if not incidencia:
                return None, "Incidencia no encontrada", 404

            if rol_usuario == "Operario" and str(incidencia.get("ruta_operario_id")) != str(usuario_id):
                return None, "Acceso denegado: esta incidencia pertenece a otra ruta", 403

            return incidencia, "Incidencia obtenida correctamente", 200
        finally:
            connection.close()

    def listar_mis_incidencias(self, usuario_id):
        connection = get_connection()
        try:
            incidencia_repo = IncidenciaRepository(connection)
            incidencias = incidencia_repo.listar_por_usuario(usuario_id)
            return incidencias or [], "Incidencias del usuario obtenidas correctamente", 200
        finally:
            connection.close()
