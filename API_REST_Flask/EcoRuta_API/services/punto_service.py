from datetime import datetime
from database import get_connection
from repositories.punto_repository import PuntoRepository
from repositories.ruta_repository import RutaRepository
from repositories.operacion_repository import OperacionRepository
from utils.geo import calcular_distancia_metros
from utils.upload_security import guardar_imagen_evidencia


class PuntoService:
    def listar_activos(self):
        connection = get_connection()
        try:
            repository = PuntoRepository(connection)
            puntos = repository.listar_activos()
            return puntos, "Puntos de recolección obtenidos correctamente", 200
        finally:
            connection.close()

    def buscar_por_qr(self, codigo_qr):
        if not codigo_qr:
            return None, "El código QR es obligatorio", 400

        connection = get_connection()
        try:
            repository = PuntoRepository(connection)
            punto = repository.buscar_por_qr(codigo_qr)
            if not punto:
                return None, "Punto de recolección no encontrado", 404
            return punto, "Punto obtenido correctamente", 200
        finally:
            connection.close()

    def crear_punto(
        self,
        codigo_qr,
        nombre,
        direccion,
        latitud,
        longitud,
        radio_validacion,
        rol
    ):
        rol_sol = str(rol or "").strip().capitalize()
        if rol_sol not in ("Supervisor", "Administrador"):
            return None, "Acceso denegado: solo Supervisor o Administrador pueden registrar nuevos puntos de recolección", 403

        if not nombre or not str(nombre).strip():
            return None, "El nombre del punto es obligatorio", 400

        if not direccion or not str(direccion).strip():
            return None, "La dirección o referencia del punto es obligatoria", 400

        if latitud is None or longitud is None:
            return None, "Las coordenadas GPS (latitud y longitud) son obligatorias", 400

        try:
            lat_num = float(latitud)
            lon_num = float(longitud)
        except (TypeError, ValueError):
            return None, "Las coordenadas GPS deben ser valores numéricos válidos", 400

        try:
            radio_num = int(radio_validacion) if radio_validacion else 50
            if radio_num <= 0:
                radio_num = 50
        except (TypeError, ValueError):
            radio_num = 50

        connection = get_connection()
        try:
            connection.begin()
            repository = PuntoRepository(connection)

            # Validar que no exista un punto duplicado (mismo nombre o misma ubicación)
            nombre_norm = str(nombre).strip().lower()
            for p in repository.listar_activos():
                if str(p.get("nombre") or "").strip().lower() == nombre_norm:
                    connection.rollback()
                    return None, f"Ya existe un punto registrado con el nombre '{str(nombre).strip()}'", 409
                try:
                    if calcular_distancia_metros(lat_num, lon_num, float(p["latitud"]), float(p["longitud"])) < 2:
                        connection.rollback()
                        return None, f"Ya existe un punto registrado en esa ubicación ('{p.get('nombre')}')", 409
                except (TypeError, ValueError):
                    pass

            # Generar código QR si viene vacío
            if not codigo_qr or not str(codigo_qr).strip():
                cursor = connection.cursor()
                try:
                    cursor.execute("SELECT codigo_qr FROM puntos_recoleccion")
                    rows = cursor.fetchall() or []
                finally:
                    cursor.close()

                max_num = 0
                import re
                for row in rows:
                    q = str(row.get("codigo_qr") or "")
                    m = re.search(r"QR_PUNTO_(\d+)", q, re.IGNORECASE)
                    if m:
                        try:
                            num = int(m.group(1))
                            if num > max_num:
                                max_num = num
                        except ValueError:
                            pass
                nuevo_num = max(max_num + 1, len(rows) + 1)
                codigo_qr = f"QR_PUNTO_{nuevo_num:03d}"
                while repository.buscar_por_qr(codigo_qr):
                    nuevo_num += 1
                    codigo_qr = f"QR_PUNTO_{nuevo_num:03d}"
            else:
                codigo_qr = str(codigo_qr).strip().upper()
                # Validar que el código QR no exista ya
                existente = repository.buscar_por_qr(codigo_qr)
                if existente:
                    connection.rollback()
                    return None, f"Ya existe un punto registrado con el código QR '{codigo_qr}'", 409

            punto_creado = repository.crear(
                codigo_qr=codigo_qr,
                nombre=str(nombre).strip(),
                direccion=str(direccion).strip(),
                latitud=lat_num,
                longitud=lon_num,
                radio_validacion=radio_num
            )
            connection.commit()

            # Generar automáticamente la imagen del código QR en las carpetas de recursos
            try:
                from utils.qr_generator import generar_tarjeta_qr
                generar_tarjeta_qr(
                    codigo_qr=codigo_qr,
                    nombre=str(nombre).strip(),
                    direccion=str(direccion).strip(),
                    latitud=lat_num,
                    longitud=lon_num
                )
                punto_creado["qr_imagen_url"] = f"/api/puntos/{codigo_qr}/qr-imagen"
            except Exception as ex:
                print(f"[WARN] Error generando imagen QR de {codigo_qr}: {ex}")

            return punto_creado, "Punto de recolección creado exitosamente", 201

        except Exception:
            connection.rollback()
            raise
        finally:
            connection.close()

    def actualizar_punto(
        self,
        punto_id,
        nombre,
        direccion,
        latitud,
        longitud,
        radio_validacion=50,
        estado=1,
        rol=None
    ):
        rol_sol = str(rol or "").strip().capitalize()
        if rol_sol not in ("Supervisor", "Administrador"):
            return None, "Acceso denegado: solo Supervisor o Administrador pueden modificar puntos de recolección", 403

        if not nombre or not str(nombre).strip():
            return None, "El nombre del punto es obligatorio", 400

        if not direccion or not str(direccion).strip():
            return None, "La dirección o referencia del punto es obligatoria", 400

        try:
            lat_num = float(latitud)
            lon_num = float(longitud)
        except (TypeError, ValueError):
            return None, "Las coordenadas GPS deben ser valores numéricos válidos", 400

        try:
            radio_num = int(radio_validacion) if radio_validacion else 50
            if radio_num <= 0:
                radio_num = 50
        except (TypeError, ValueError):
            radio_num = 50

        estado_val = 1 if estado in (1, True, "1", "true", "True") else 0

        connection = get_connection()
        try:
            connection.begin()
            repository = PuntoRepository(connection)
            punto = repository.buscar_por_id(punto_id)
            if not punto:
                connection.rollback()
                return None, "Punto de recolección no encontrado", 404

            repository.actualizar(punto_id, str(nombre).strip(), str(direccion).strip(), lat_num, lon_num, radio_num, estado_val)
            connection.commit()

            return {
                "id": punto_id,
                "codigo_qr": punto.get("codigo_qr"),
                "nombre": str(nombre).strip(),
                "direccion": str(direccion).strip(),
                "latitud": lat_num,
                "longitud": lon_num,
                "radio_validacion": radio_num,
                "estado": estado_val
            }, "Punto de recolección actualizado correctamente", 200
        except Exception:
            connection.rollback()
            raise
        finally:
            connection.close()

    def eliminar_punto(self, punto_id, rol=None):
        rol_sol = str(rol or "").strip().capitalize()
        if rol_sol not in ("Supervisor", "Administrador"):
            return None, "Acceso denegado: solo Supervisor o Administrador pueden eliminar puntos de recolección", 403

        connection = get_connection()
        try:
            connection.begin()
            repository = PuntoRepository(connection)
            punto = repository.buscar_por_id(punto_id)
            if not punto:
                connection.rollback()
                return None, "Punto de recolección no encontrado", 404

            repository.eliminar(punto_id)
            connection.commit()

            return {"id": punto_id}, f"Punto '{punto.get('nombre')}' eliminado correctamente", 200
        except Exception:
            connection.rollback()
            raise
        finally:
            connection.close()

    def atender_punto(
        self,
        ruta_punto_id,
        codigo_qr,
        lat_registro,
        lon_registro,
        observacion,
        usuario_id,
        foto_file=None,
        client_operation_id=None
    ):
        if not codigo_qr:
            return None, "Debe escanear el código QR del punto", 400

        if lat_registro is None or lon_registro is None:
            return None, "Debe enviar las coordenadas GPS actuales (latitud y longitud)", 400

        try:
            lat_num = float(lat_registro)
            lon_num = float(lon_registro)
        except (TypeError, ValueError):
            return None, "Las coordenadas GPS deben ser numéricas válidas", 400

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
                        "estado": "Atendido"
                    }
                    respuesta["duplicado_evitado"] = True
                    return respuesta, "Operación ya sincronizada previamente (idempotencia)", 200

            punto_repo = PuntoRepository(connection)
            ruta_repo = RutaRepository(connection)

            rp = punto_repo.obtener_ruta_punto_por_id(ruta_punto_id)
            if not rp:
                connection.rollback()
                return None, "El registro de punto en la ruta no existe", 404

            if str(rp["id_operario"]) != str(usuario_id):
                connection.rollback()
                return None, "No puedes atender este punto: no estás asignado a esta ruta", 403

            if rp.get("estado_ruta") == "Finalizada":
                connection.rollback()
                return None, "La ruta ya se encuentra finalizada. No se permiten más atenciones de puntos", 409

            if rp.get("estado_ruta") == "Observada":
                connection.rollback()
                return None, "La ruta se encuentra en estado 'Observada'. No se pueden atender puntos hasta que sea subsanada o reabierta por el Supervisor", 409

            if rp.get("estado_ruta") == "Programada":
                connection.rollback()
                return None, "El recorrido de la ruta aún no ha iniciado. Debe iniciar la ruta antes de atender paradas", 400

            if rp["estado_punto"] == "Atendido":
                connection.rollback()
                return None, "Este punto ya ha sido atendido previamente", 409

            # Validación de secuencia obligatoria: no puede atender si paradas anteriores siguen pendientes
            punto_previo = punto_repo.obtener_primer_punto_previo_pendiente(rp["id_ruta"], rp["orden"])
            if punto_previo:
                connection.rollback()
                return None, (
                    f"No puede atender esta parada (orden #{rp['orden']}: {rp['nombre_punto']}) "
                    f"porque la parada previa #{punto_previo['orden']} ({punto_previo['nombre']}) "
                    f"aún se encuentra pendiente. Debe atender los puntos en orden secuencial o reportar su incidencia."
                ), 400

            # 1. Validación de correspondencia QR
            if str(rp["codigo_qr"]).strip() != str(codigo_qr).strip():
                connection.rollback()
                return None, f"El código QR escaneado ({codigo_qr}) no corresponde a este punto ({rp['nombre_punto']})", 400

            # 2. Validación de proximidad geográfica (Haversine)
            lat_esp = float(rp["latitud_esperada"])
            lon_esp = float(rp["longitud_esperada"])
            radio_max = int(rp["radio_validacion"] or 50)

            distancia = calcular_distancia_metros(lat_num, lon_num, lat_esp, lon_esp)
            if distancia > radio_max:
                connection.rollback()
                return None, f"Ubicación fuera del radio permitido: te encuentras a {distancia:.1f} m (radio permitido: {radio_max} m)", 400

            # 3. Validación y guardado opcional de foto de evidencia (multipart)
            ruta_foto = None
            if foto_file and getattr(foto_file, "filename", ""):
                ruta_foto, error_foto = guardar_imagen_evidencia(foto_file, prefijo=f"atencion_{ruta_punto_id}")
                if error_foto:
                    connection.rollback()
                    return None, error_foto, 400
                punto_repo.guardar_evidencia_atencion(ruta_punto_id, ruta_foto)

            # 4. Registrar atención transaccionalmente
            ahora = datetime.now()
            punto_repo.registrar_atencion(
                ruta_punto_id=ruta_punto_id,
                fecha_atencion=ahora,
                lat_registro=lat_num,
                lon_registro=lon_num,
                observacion=observacion
            )

            if rp["estado_ruta"] == "Programada":
                ruta_repo.iniciar(rp["id_ruta"])
                ruta_repo.registrar_historial(
                    id_ruta=rp["id_ruta"],
                    id_usuario=usuario_id,
                    estado_anterior="Programada",
                    estado_nuevo="En curso",
                    comentario="Inicio automático al atender primer punto"
                )

            data = {
                "ruta_punto_id": ruta_punto_id,
                "id_ruta": rp["id_ruta"],
                "estado": "Atendido",
                "fecha_atencion": ahora.strftime("%Y-%m-%d %H:%M:%S"),
                "distancia_metros": distancia,
                "evidencia": ruta_foto
            }

            if client_operation_id:
                op_repo.registrar(client_operation_id, "ATENDER_PUNTO", ruta_punto_id, data)

            connection.commit()
            return data, "Atención de punto confirmada exitosamente", 200

        except Exception:
            connection.rollback()
            raise
        finally:
            connection.close()
