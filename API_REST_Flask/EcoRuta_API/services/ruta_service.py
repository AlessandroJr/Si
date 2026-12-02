from datetime import date, datetime, timezone, timedelta
from database import get_connection
from repositories.ruta_repository import RutaRepository
from repositories.incidencia_repository import IncidenciaRepository
from repositories.usuario_repository import UsuarioRepository
from repositories.vehiculo_repository import VehiculoRepository
from firebase.fcm import notificar_usuario, notificar_rol

_TRACKING_CACHE = {}


class RutaService:
    def _verificar_acceso_ruta(self, ruta, rol_usuario, usuario_id):
        """Previene acceso BOLA/IDOR: un Operario solo accede a sus rutas asignadas."""
        if rol_usuario == "Operario" and str(ruta["id_operario"]) != str(usuario_id):
            return False
        return True

    def verificar_rutas_fuera_de_horario(self, connection=None):
        """
        Evalúa todas las rutas en estado 'Programada'.
        Si una ruta supera el horario límite de su turno programado sin haber sido iniciada:
          1. Pasa a estado 'Observada'.
          2. Registra el cambio en 'historial_ruta'.
          3. Registra una incidencia genérica en el primer punto de la ruta (orden más bajo)
             indicando que la ruta no se inició.
          4. Actualiza el estado del primer punto a 'Con Incidencia'.
        """
        conn = connection or get_connection()
        debe_cerrar = connection is None
        try:
            ahora_peru = datetime.now(timezone(timedelta(hours=-5)))
            hoy_peru = ahora_peru.date()
            hora_minutos = ahora_peru.hour * 60 + ahora_peru.minute
            hora_str = ahora_peru.strftime("%H:%M")

            cursor = conn.cursor()
            cursor.execute("""
                SELECT id, codigo, fecha, turno, id_operario
                FROM rutas
                WHERE estado = 'Programada'
            """)
            rutas_programadas = cursor.fetchall()

            rutas_observadas = []

            for r in rutas_programadas:
                fecha_val = r.get("fecha")
                if isinstance(fecha_val, (date, datetime)):
                    fecha_obj = fecha_val if isinstance(fecha_val, date) else fecha_val.date()
                else:
                    fecha_str = str(fecha_val or "").strip()
                    fecha_obj = None
                    for fmt in ("%Y-%m-%d", "%d-%m-%Y", "%Y/%m/%d", "%d/%m/%Y"):
                        try:
                            fecha_obj = datetime.strptime(fecha_str, fmt).date()
                            break
                        except Exception:
                            pass
                    if fecha_obj is None:
                        fecha_obj = hoy_peru

                expirada = False
                motivo = ""
                limite_str = ""

                if fecha_obj < hoy_peru:
                    turno = str(r.get("turno", "")).strip()
                    # Si es turno Noche y corresponde a ayer, el turno culmina a las 06:00 am de hoy
                    if turno == "Noche" and fecha_obj == hoy_peru - timedelta(days=1) and hora_minutos < 360:
                        expirada = False
                    else:
                        expirada = True
                        motivo = f"Ruta no iniciada: correspondía a la fecha pasada {fecha_obj.strftime('%Y-%m-%d')}."
                        limite_str = "Fecha pasada"
                elif fecha_obj == hoy_peru:
                    turno = str(r.get("turno", "")).strip()
                    # Horarios oficiales:
                    # - Mañana: 07:00 a 13:00 (13:00 = 780 min)
                    # - Tarde:  13:00 a 18:00 (18:00 = 1080 min)
                    # - Noche:  18:00 a 06:00 (se extiende hasta las 06:00 am del día siguiente)
                    if turno == "Mañana" and hora_minutos >= 780:
                        expirada = True
                        motivo = f"Ruta no iniciada: superó el límite del turno Mañana (13:00). Hora actual: {hora_str}."
                        limite_str = "13:00"
                    elif turno == "Tarde" and hora_minutos >= 1080:
                        expirada = True
                        motivo = f"Ruta no iniciada: superó el límite del turno Tarde (18:00). Hora actual: {hora_str}."
                        limite_str = "18:00"
                    elif turno == "Noche":
                        # Durante el mismo día (18:00 a 23:59), el turno Noche está activo y nunca expira antes de medianoche
                        expirada = False

                if expirada:
                    ruta_id = r["id"]
                    usuario_id = r.get("id_operario") or 1

                    # 1. Actualizar estado de la ruta a Observada
                    cursor.execute("""
                        UPDATE rutas
                        SET estado = 'Observada'
                        WHERE id = %s AND estado = 'Programada'
                    """, (ruta_id,))

                    # 2. Registrar en historial de la ruta
                    cursor.execute("""
                        INSERT INTO historial_ruta (
                            id_ruta, id_usuario, estado_anterior, estado_nuevo, comentario
                        ) VALUES (%s, %s, 'Programada', 'Observada', %s)
                    """, (ruta_id, usuario_id, f"Ruta marcada como Observada automáticamente: {motivo}"))

                    # 3. Buscar el primer punto de la ruta (orden más bajo)
                    cursor.execute("""
                        SELECT id, id_punto, orden, estado
                        FROM ruta_puntos
                        WHERE id_ruta = %s
                        ORDER BY orden ASC
                        LIMIT 1
                    """, (ruta_id,))
                    primer_punto = cursor.fetchone()

                    if primer_punto:
                        rp_id = primer_punto["id"]

                        # Verificar si ya tiene registrada esta incidencia para no duplicar
                        cursor.execute("""
                            SELECT id FROM incidencias
                            WHERE id_ruta_punto = %s AND descripcion LIKE %s
                            LIMIT 1
                        """, (rp_id, "%no se inició%"))
                        inc_existente = cursor.fetchone()

                        if not inc_existente:
                            desc_inc = (
                                f"Incidencia automática: La ruta no se inició. "
                                f"No se inició el recorrido dentro del horario programado para el turno {r.get('turno', '')} "
                                f"(límite: {limite_str})."
                            )
                            cursor.execute("""
                                INSERT INTO incidencias (
                                    id_ruta_punto, id_usuario, tipo, descripcion, estado, observacion_revision
                                ) VALUES (%s, %s, 'Otro', %s, 'Registrada', %s)
                            """, (
                                rp_id,
                                usuario_id,
                                desc_inc,
                                "Generada automáticamente por el sistema al superar la hora límite sin iniciar la ruta."
                            ))

                            cursor.execute("""
                                UPDATE ruta_puntos
                                SET estado = 'Con Incidencia'
                                WHERE id = %s
                            """, (rp_id,))

                    rutas_observadas.append(r)

            if rutas_observadas:
                conn.commit()

            cursor.close()
            return rutas_observadas
        except Exception as e:
            if conn:
                try:
                    conn.rollback()
                except Exception:
                    pass
            print(f"[WARN] Error en verificar_rutas_fuera_de_horario: {e}")
            return []
        finally:
            if debe_cerrar and conn:
                conn.close()

    def listar(self, filtros, rol_usuario=None, usuario_id=None):
        self.verificar_rutas_fuera_de_horario()
        connection = get_connection()
        try:
            repository = RutaRepository(connection)
            id_operario = usuario_id if rol_usuario == "Operario" else filtros.get("id_operario")

            rutas = repository.listar(
                id_operario=id_operario,
                fecha=filtros.get("fecha"),
                estado=filtros.get("estado"),
                turno=filtros.get("turno"),
                vigencia=filtros.get("vigencia")
            )
            return rutas, "Rutas obtenidas correctamente", 200
        finally:
            connection.close()

    def _calcular_ubicacion_operario(self, ruta, connection):
        ruta_id = ruta["id"]
        cached = _TRACKING_CACHE.get(ruta_id)
        if cached and cached.get("latitud") is not None and cached.get("longitud") is not None:
            return cached

        cursor = connection.cursor()
        try:
            cursor.execute("""
                SELECT 
                    rp.id,
                    rp.orden,
                    rp.estado,
                    rp.fecha_atencion,
                    rp.lat_registro,
                    rp.lon_registro,
                    p.latitud AS lat_punto,
                    p.longitud AS lon_punto,
                    p.nombre AS nombre_punto,
                    p.direccion
                FROM ruta_puntos rp
                INNER JOIN puntos_recoleccion p ON p.id = rp.id_punto
                WHERE rp.id_ruta = %s
                ORDER BY rp.orden ASC
            """, (ruta_id,))
            puntos = cursor.fetchall()
        finally:
            cursor.close()

        if not puntos:
            return None

        # Identificar siguiente parada pendiente
        siguiente_pendiente = None
        for pt in puntos:
            if pt["estado"] == "Pendiente" and siguiente_pendiente is None:
                siguiente_pendiente = pt

        # Buscar el punto atendido más reciente que cuente con coordenadas GPS registradas
        pto_con_gps = None
        for pt in reversed(puntos):
            if pt["estado"] in ("Atendido", "Con Incidencia"):
                if pt.get("lat_registro") is not None and pt.get("lon_registro") is not None:
                    pto_con_gps = pt
                    break

        # Si no tiene lat_registro explícito pero sí está atendido, buscar por orden
        if not pto_con_gps:
            for pt in reversed(puntos):
                if pt["estado"] in ("Atendido", "Con Incidencia"):
                    if pt.get("lat_punto") is not None and pt.get("lon_punto") is not None:
                        pto_con_gps = pt
                        break

        ahora_peru = datetime.now(timezone(timedelta(hours=-5)))

        if pto_con_gps:
            lat_final = float(pto_con_gps["lat_registro"] if pto_con_gps.get("lat_registro") is not None else pto_con_gps["lat_punto"])
            lon_final = float(pto_con_gps["lon_registro"] if pto_con_gps.get("lon_registro") is not None else pto_con_gps["lon_punto"])
            hora_reg = pto_con_gps.get("fecha_atencion")
            hora_str = hora_reg.strftime("%H:%M:%S") if hasattr(hora_reg, "strftime") else ahora_peru.strftime("%H:%M:%S")
            sig_nombre = f"{siguiente_pendiente.get('orden')}° {siguiente_pendiente.get('nombre_punto')}" if siguiente_pendiente else "Recorrido completado"

            tracking_dict = {
                "latitud": lat_final,
                "longitud": lon_final,
                "es_gps_real": True,
                "ultimo_punto": f"{pto_con_gps.get('orden')}° {pto_con_gps.get('nombre_punto')}",
                "siguiente_punto": sig_nombre,
                "direccion": pto_con_gps.get("direccion", ""),
                "hora_actualizacion": hora_str,
                "en_tiempo_real": (ruta.get("estado") == "En curso")
            }
            _TRACKING_CACHE[ruta_id] = tracking_dict
            return tracking_dict

        # Si aún no atiende ningún punto (ruta recién iniciada), se ubica en el punto inicial
        pto_inicio = puntos[0]
        lat_ini = float(pto_inicio["lat_registro"] or pto_inicio["lat_punto"]) if (pto_inicio.get("lat_registro") or pto_inicio.get("lat_punto")) is not None else None
        lon_ini = float(pto_inicio["lon_registro"] or pto_inicio["lon_punto"]) if (pto_inicio.get("lon_registro") or pto_inicio.get("lon_punto")) is not None else None
        sig_ini = f"1° {pto_inicio.get('nombre_punto')}"

        tracking_dict = {
            "latitud": lat_ini,
            "longitud": lon_ini,
            "es_gps_real": True,
            "ultimo_punto": f"Partida: {pto_inicio.get('nombre_punto')}",
            "siguiente_punto": sig_ini,
            "direccion": pto_inicio.get("direccion", ""),
            "hora_actualizacion": ahora_peru.strftime("%H:%M:%S"),
            "en_tiempo_real": (ruta.get("estado") == "En curso")
        }
        _TRACKING_CACHE[ruta_id] = tracking_dict
        return tracking_dict

    def obtener(self, ruta_id, rol_usuario=None, usuario_id=None):
        self.verificar_rutas_fuera_de_horario()
        connection = get_connection()
        try:
            repository = RutaRepository(connection)
            ruta = repository.obtener_por_id(ruta_id)

            if ruta is None:
                return None, "Ruta no encontrada", 404

            if not self._verificar_acceso_ruta(ruta, rol_usuario, usuario_id):
                return None, "Acceso denegado: esta ruta pertenece a otro operario", 403

            if ruta.get("estado") == "En curso" or ruta.get("id_operario"):
                ruta["ubicacion_operario"] = self._calcular_ubicacion_operario(ruta, connection)

            return ruta, "Ruta obtenida correctamente", 200
        finally:
            connection.close()

    def obtener_puntos(self, ruta_id, rol_usuario=None, usuario_id=None):
        self.verificar_rutas_fuera_de_horario()
        connection = get_connection()
        try:
            repository = RutaRepository(connection)
            ruta = repository.obtener_por_id(ruta_id)
            if ruta is None:
                return None, "Ruta no encontrada", 404

            if not self._verificar_acceso_ruta(ruta, rol_usuario, usuario_id):
                return None, "Acceso denegado: no puedes consultar puntos de una ruta ajena", 403

            puntos = repository.obtener_puntos_de_ruta(ruta_id)
            return puntos, "Puntos de la ruta obtenidos correctamente", 200
        finally:
            connection.close()

    def asignar(self, ruta_id, id_operario, id_vehiculo, supervisor_id):
        if not id_operario or not id_vehiculo:
            return None, "Debe indicar el id_operario y el id_vehiculo", 400

        connection = get_connection()
        try:
            connection.begin()
            ruta_repo = RutaRepository(connection)
            usuario_repo = UsuarioRepository(connection)
            vehiculo_repo = VehiculoRepository(connection)

            ruta = ruta_repo.obtener_por_id(ruta_id)
            if ruta is None:
                connection.rollback()
                return None, "Ruta no encontrada", 404

            if ruta["estado"] == "Finalizada":
                connection.rollback()
                return None, "No se puede reasignar una ruta que ya está finalizada", 409

            operario = usuario_repo.buscar_por_id(id_operario)
            if not operario or operario["rol"] != "Operario":
                connection.rollback()
                return None, "El usuario asignado no existe o no tiene el rol Operario", 400

            vehiculo = vehiculo_repo.buscar_por_id(id_vehiculo)
            if not vehiculo:
                connection.rollback()
                return None, "El vehículo seleccionado no existe", 404

            ruta_repo.asignar(ruta_id, id_operario, id_vehiculo)
            ruta_repo.registrar_historial(
                id_ruta=ruta_id,
                id_usuario=supervisor_id,
                estado_anterior=ruta["estado"],
                estado_nuevo=ruta["estado"],
                comentario=f"Asignado operario {operario['nombre']} y vehículo {vehiculo['placa']}"
            )
            connection.commit()
            codigo_ruta = ruta["codigo"]
        except Exception:
            connection.rollback()
            raise
        finally:
            connection.close()

        # Notificación FCM fuera de la transacción (Sesión 23)
        notificar_usuario(
            usuario_id=int(id_operario),
            id_ruta=ruta_id,
            tipo="NUEVA_RUTA",
            title="Nueva ruta asignada",
            body=f"Se te ha asignado la ruta {codigo_ruta} con el vehículo {vehiculo['placa']}.",
            data_extra={"tipo": "NUEVA_RUTA", "id_ruta": ruta_id}
        )

        return {
            "ruta_id": ruta_id,
            "id_operario": id_operario,
            "nombre_operario": operario["nombre"],
            "id_vehiculo": id_vehiculo,
            "placa_vehiculo": vehiculo["placa"]
        }, "Operario y vehículo asignados correctamente", 200

    def iniciar(self, ruta_id, usuario_id, rol_usuario, fecha_inicio=None):
        if not fecha_inicio:
            self.verificar_rutas_fuera_de_horario()
        connection = get_connection()
        try:
            connection.begin()
            ruta_repo = RutaRepository(connection)

            ruta = ruta_repo.obtener_por_id(ruta_id)
            if ruta is None:
                connection.rollback()
                return None, "Ruta no encontrada", 404

            if rol_usuario not in ("Operario", "Administrador"):
                connection.rollback()
                return None, "Acceso denegado: se requiere rol Operario para iniciar la ruta", 403

            if rol_usuario == "Operario" and str(ruta["id_operario"]) != str(usuario_id):
                connection.rollback()
                return None, "No estás asignado a esta ruta", 403

            if ruta["estado"] == "En curso":
                connection.rollback()
                return {"ruta_id": ruta_id, "estado": "En curso"}, "La ruta ya se encuentra en curso", 200

            if ruta["estado"] == "Finalizada":
                connection.rollback()
                return None, "La ruta ya está finalizada", 409

            # Validación de fecha y horario de turno (hora oficial de Perú UTC-5)
            ahora_peru = datetime.now(timezone(timedelta(hours=-5)))

            # Si se envía fecha_inicio offline, evaluar turno y registrar según el momento exacto en campo
            dt_offline = None
            if fecha_inicio:
                try:
                    fecha_inicio_str = str(fecha_inicio).strip()
                    for fmt in ("%Y-%m-%d %H:%M:%S", "%Y-%m-%d %H:%M", "%Y-%m-%d"):
                        try:
                            dt_offline = datetime.strptime(fecha_inicio_str, fmt)
                            break
                        except Exception:
                            pass
                except Exception:
                    dt_offline = None

            eval_peru = dt_offline if dt_offline else ahora_peru
            hoy_peru = eval_peru.date()
            hora_str = eval_peru.strftime("%H:%M")
            hora_minutos = eval_peru.hour * 60 + eval_peru.minute

            if ruta["estado"] == "Observada" and not dt_offline:
                connection.rollback()
                return None, "No puede iniciar esta ruta: ha pasado a estado 'Observada' debido a que superó el horario del turno programado sin iniciarse.", 400

            fecha_val = ruta.get("fecha")
            if isinstance(fecha_val, (date, datetime)):
                fecha_ruta_obj = fecha_val if isinstance(fecha_val, date) else fecha_val.date()
                fecha_ruta_val = fecha_ruta_obj.strftime("%Y-%m-%d")
            else:
                fecha_ruta_val = str(fecha_val or "").strip()
                fecha_ruta_obj = None
                for fmt in ("%Y-%m-%d", "%d-%m-%Y", "%Y/%m/%d", "%d/%m/%Y"):
                    try:
                        fecha_ruta_obj = datetime.strptime(fecha_ruta_val, fmt).date()
                        break
                    except Exception:
                        pass
                if fecha_ruta_obj is None:
                    fecha_ruta_obj = hoy_peru

            if fecha_ruta_obj > hoy_peru:
                connection.rollback()
                return None, f"No puede iniciar esta ruta: está programada para una fecha futura ({fecha_ruta_val}).", 400

            if fecha_ruta_obj < hoy_peru:
                turno_check = str(ruta.get("turno", "")).strip()
                es_noche_madrugada = (turno_check == "Noche" and fecha_ruta_obj == hoy_peru - timedelta(days=1) and hora_minutos < 360)
                if not es_noche_madrugada:
                    connection.rollback()
                    return None, f"No puede iniciar esta ruta: correspondía a una fecha pasada ({fecha_ruta_val}). Solo puede iniciar rutas programadas para hoy ({hoy_peru.strftime('%Y-%m-%d')}).", 400

            turno = str(ruta.get("turno", "")).strip()
            # Horarios de turnos:
            # - Mañana: 07:00 a 13:00 (420 min - 780 min)
            # - Tarde:  13:00 a 18:00 (780 min - 1080 min)
            # - Noche:  18:00 a 06:00 (1080 min hasta 06:00 am)
            if turno == "Mañana":
                if hora_minutos < 420:
                    connection.rollback()
                    return None, f"No puede iniciar el recorrido aún. La ruta corresponde al turno Mañana (07:00 - 13:00) y la hora actual es {hora_str}.", 400
                if hora_minutos >= 780:
                    periodo = "Tarde" if hora_minutos < 1080 else "Noche"
                    connection.rollback()
                    return None, f"No puede iniciar esta ruta: corresponde al turno Mañana (07:00 - 13:00) y la hora actual es {hora_str} (horario de {periodo}).", 400
            elif turno == "Tarde":
                if hora_minutos < 780:
                    connection.rollback()
                    return None, f"No puede iniciar esta ruta aún: corresponde al turno Tarde (13:00 - 18:00) y la hora actual es {hora_str} (horario de Mañana).", 400
                if hora_minutos >= 1080:
                    connection.rollback()
                    return None, f"No puede iniciar esta ruta: corresponde al turno Tarde (13:00 - 18:00) y la hora actual es {hora_str} (horario de Noche).", 400
            elif turno == "Noche":
                if 360 <= hora_minutos < 1080:
                    periodo = "Mañana" if hora_minutos < 780 else "Tarde"
                    connection.rollback()
                    return None, f"No puede iniciar esta ruta aún: corresponde al turno Noche (18:00 - 06:00) y la hora actual es {hora_str} (horario de {periodo}).", 400

            estado_anterior = ruta["estado"]
            hora_inicio_db = dt_offline.strftime("%Y-%m-%d %H:%M:%S") if dt_offline else None
            ruta_repo.iniciar(ruta_id, hora_inicio=hora_inicio_db)
            comentario_inicio = f"Inicio de recorrido offline (registrado {hora_inicio_db})" if dt_offline else "Inicio de recorrido de ruta"
            ruta_repo.registrar_historial(
                id_ruta=ruta_id,
                id_usuario=usuario_id,
                estado_anterior=estado_anterior,
                estado_nuevo="En curso",
                comentario=comentario_inicio
            )
            connection.commit()

            return {"ruta_id": ruta_id, "estado": "En curso"}, "Ruta iniciada correctamente", 200
        except Exception:
            connection.rollback()
            raise
        finally:
            connection.close()

    def crear_ruta(self, codigo, fecha, turno, id_operario, id_vehiculo, puntos_ids, supervisor_id):
        if not codigo or not str(codigo).strip():
            return None, "El código de la ruta es obligatorio", 400

        codigo = str(codigo).strip().upper()

        if not turno or turno not in ("Mañana", "Tarde", "Noche"):
            return None, "El turno debe ser 'Mañana', 'Tarde' o 'Noche'", 400

        if not id_operario:
            return None, "La asignación de un operario es obligatoria", 400

        if not id_vehiculo:
            return None, "Debe seleccionar un vehículo para la ruta", 400

        if not puntos_ids or not isinstance(puntos_ids, list) or len(puntos_ids) == 0:
            return None, "Debe seleccionar al menos un punto de recolección para la ruta", 400

        # Validar fecha no anterior a hoy (hora de Perú UTC-5)
        ahora_peru = datetime.now(timezone(timedelta(hours=-5)))
        hoy_peru = ahora_peru.date()

        if not fecha:
            fecha = hoy_peru.strftime("%Y-%m-%d")

        try:
            fecha_obj = datetime.strptime(str(fecha).strip(), "%Y-%m-%d").date()
        except ValueError:
            return None, "El formato de fecha debe ser YYYY-MM-DD", 400

        if fecha_obj < hoy_peru:
            return None, "No se puede programar una ruta con una fecha anterior a hoy", 400

        if fecha_obj == hoy_peru:
            hora_minutos = ahora_peru.hour * 60 + ahora_peru.minute
            # Horarios: Mañana: 07:00 a 13:00 (780 min) | Tarde: 13:00 a 18:00 (1080 min) | Noche: 18:00 a 06:00
            if hora_minutos >= 1080 and turno in ("Mañana", "Tarde"):
                return None, f"A esta hora ({ahora_peru.strftime('%H:%M')}) el turno '{turno}' ya ha finalizado. Solo está disponible el turno Noche.", 400
            elif hora_minutos >= 780 and turno == "Mañana":
                return None, f"A esta hora ({ahora_peru.strftime('%H:%M')}) el turno Mañana ya ha finalizado (culmina a las 13:00). Debe seleccionar Tarde o Noche.", 400

        connection = get_connection()
        try:
            connection.begin()
            ruta_repo = RutaRepository(connection)
            usuario_repo = UsuarioRepository(connection)
            vehiculo_repo = VehiculoRepository(connection)

            existente = ruta_repo.buscar_por_codigo(codigo)
            if existente:
                connection.rollback()
                return None, f"Ya existe una ruta con el código '{codigo}'", 409

            operario = usuario_repo.buscar_por_id(id_operario)
            if not operario or operario.get("rol") != "Operario":
                connection.rollback()
                return None, "El usuario seleccionado no existe o no tiene el rol Operario", 400

            vehiculo = vehiculo_repo.buscar_por_id(id_vehiculo)
            if not vehiculo:
                connection.rollback()
                return None, "El vehículo seleccionado no existe", 404

            ruta_id = ruta_repo.crear(
                codigo=codigo,
                fecha=fecha,
                turno=turno,
                id_operario=id_operario,
                id_vehiculo=id_vehiculo,
                estado="Programada"
            )

            for idx, p_id in enumerate(puntos_ids, start=1):
                ruta_repo.agregar_punto(ruta_id, int(p_id), orden=idx, estado="Pendiente")

            ruta_repo.registrar_historial(
                id_ruta=ruta_id,
                id_usuario=supervisor_id,
                estado_anterior=None,
                estado_nuevo="Programada",
                comentario=f"Ruta creada con operario {operario['nombre']}, vehículo {vehiculo['placa']} y {len(puntos_ids)} puntos"
            )

            connection.commit()
        except Exception:
            connection.rollback()
            raise
        finally:
            connection.close()

        notificar_usuario(
            usuario_id=int(id_operario),
            id_ruta=ruta_id,
            tipo="NUEVA_RUTA",
            title="Nueva ruta asignada",
            body=f"Se te ha asignado la nueva ruta {codigo} con el vehículo {vehiculo['placa']} y {len(puntos_ids)} puntos de recolección.",
            data_extra={"tipo": "NUEVA_RUTA", "id_ruta": ruta_id}
        )

        ruta_creada = self.obtener(ruta_id)[0]
        return ruta_creada, "Ruta creada y puntos registrados exitosamente", 201

    def finalizar(self, ruta_id, usuario_id, rol_usuario, motivo=None):
        connection = get_connection()
        try:
            connection.begin()
            ruta_repo = RutaRepository(connection)

            ruta = ruta_repo.obtener_por_id(ruta_id)
            if ruta is None:
                connection.rollback()
                return None, "Ruta no encontrada", 404

            if rol_usuario not in ("Operario", "Supervisor"):
                connection.rollback()
                return None, "Acceso denegado: solo Operario o Supervisor pueden finalizar rutas", 403

            if rol_usuario == "Operario" and str(ruta["id_operario"]) != str(usuario_id):
                connection.rollback()
                return None, "No estás asignado a esta ruta", 403

            if ruta["estado"] == "Finalizada":
                connection.rollback()
                return {"ruta_id": ruta_id, "estado": "Finalizada"}, "La ruta ya se encuentra finalizada", 200

            pendientes = ruta_repo.contar_puntos_pendientes(ruta_id)
            if pendientes > 0:
                if rol_usuario != "Supervisor":
                    connection.rollback()
                    return None, f"No se puede finalizar la ruta: aún quedan {pendientes} punto(s) pendiente(s) por atender o reportar con incidencia", 409
                comentario_historial = f"Cierre manual por Supervisor ante imprevisto ({pendientes} puntos pendientes). Motivo: {motivo or 'Finalizada manualmente por supervisor'}"
            else:
                comentario_historial = "Ruta finalizada cumpliendo con todos los puntos e incidencias"

            estado_anterior = ruta["estado"]
            ruta_repo.finalizar(ruta_id)
            ruta_repo.registrar_historial(
                id_ruta=ruta_id,
                id_usuario=usuario_id,
                estado_anterior=estado_anterior,
                estado_nuevo="Finalizada",
                comentario=comentario_historial
            )
            connection.commit()
            codigo_ruta = ruta["codigo"]
            id_operario = ruta.get("id_operario")
        except Exception:
            connection.rollback()
            raise
        finally:
            connection.close()

        # Siempre notificar al rol Supervisor cuando finaliza una ruta
        notificar_rol(
            rol="Supervisor",
            id_ruta=ruta_id,
            tipo="RUTA_FINALIZADA",
            title=f"Ruta {codigo_ruta} finalizada",
            body=f"La ruta {codigo_ruta} ha concluido su recorrido satisfactoriamente.",
            data_extra={"tipo": "RUTA_FINALIZADA", "id_ruta": ruta_id}
        )

        # Si el supervisor realizó un cierre manual, notificar además al operario asignado
        if rol_usuario == "Supervisor" and id_operario:
            notificar_usuario(
                usuario_id=int(id_operario),
                id_ruta=ruta_id,
                tipo="RUTA_FINALIZADA_SUPERVISOR",
                title=f"Ruta {codigo_ruta} finalizada por el supervisor",
                body=f"El supervisor ha finalizado la ruta. Motivo: {motivo or 'Imprevisto o cierre de jornada'}.",
                data_extra={"tipo": "RUTA_FINALIZADA_SUPERVISOR", "id_ruta": ruta_id}
            )

        return {"ruta_id": ruta_id, "estado": "Finalizada"}, "Ruta finalizada exitosamente", 200

    def cambiar_estado(self, ruta_id, nuevo_estado, comentario, usuario_id, rol_usuario, fecha=None, turno=None):
        """
        Permite al Fiscalizador observar/validar una ruta finalizada y al Supervisor
        cerrar o reabrir rutas dejando registro obligatorio en historial_ruta.
        Al reabrir una ruta (Programada o En curso), se validan y actualizan la nueva fecha y turno.
        """
        estados_validos = ("Programada", "En curso", "Finalizada", "Observada")
        if nuevo_estado not in estados_validos:
            return None, f"Estado inválido. Permitidos: {list(estados_validos)}", 400

        if rol_usuario == "Operario":
            return None, "Acceso denegado: el Operario debe usar iniciar/finalizar", 403

        if rol_usuario == "Fiscalizador" and nuevo_estado not in ("Observada", "Finalizada"):
            return None, "El Fiscalizador solo puede validar (Finalizada) o marcar Observada una ruta", 403

        if nuevo_estado == "Observada" and (not comentario or not str(comentario).strip()):
            return None, "Debe ingresar una observación al marcar la ruta como Observada", 400

        fecha_limpia = None
        turno_limpio = None
        if rol_usuario in ("Supervisor", "Administrador") and nuevo_estado in ("Programada", "En curso"):
            if turno:
                turno_limpio = str(turno).strip()
                if turno_limpio not in ("Mañana", "Tarde", "Noche"):
                    return None, "El turno debe ser 'Mañana', 'Tarde' o 'Noche'", 400

            if fecha:
                try:
                    if isinstance(fecha, str):
                        fecha_obj = datetime.strptime(str(fecha).strip(), "%Y-%m-%d").date()
                    elif isinstance(fecha, (datetime, date)):
                        fecha_obj = fecha if isinstance(fecha, date) else fecha.date()
                    else:
                        return None, "Formato de fecha inválido", 400
                    fecha_limpia = fecha_obj.strftime("%Y-%m-%d")
                except ValueError:
                    return None, "El formato de fecha debe ser YYYY-MM-DD", 400

                ahora_peru = datetime.now(timezone(timedelta(hours=-5)))
                hoy_peru = ahora_peru.date()
                if rol_usuario != "Administrador" and fecha_obj < hoy_peru:
                    return None, "La fecha de reapertura no puede ser anterior a la fecha actual", 400

                if rol_usuario != "Administrador" and fecha_obj == hoy_peru and turno_limpio:
                    hora_minutos = ahora_peru.hour * 60 + ahora_peru.minute
                    if hora_minutos >= 1080 and turno_limpio in ("Mañana", "Tarde"):
                        return None, f"A esta hora ({ahora_peru.strftime('%H:%M')}) el turno '{turno_limpio}' ya ha finalizado. Solo está disponible el turno Noche.", 400
                    elif hora_minutos >= 780 and turno_limpio == "Mañana":
                        return None, f"A esta hora ({ahora_peru.strftime('%H:%M')}) el turno Mañana ya ha finalizado (culmina a las 13:00). Debe seleccionar Tarde o Noche.", 400

        connection = get_connection()
        try:
            connection.begin()
            ruta_repo = RutaRepository(connection)
            ruta = ruta_repo.obtener_por_id(ruta_id)
            if ruta is None:
                connection.rollback()
                return None, "Ruta no encontrada", 404

            estado_anterior = ruta["estado"]
            if rol_usuario == "Fiscalizador" and estado_anterior not in ("Finalizada", "Observada"):
                connection.rollback()
                return None, "El Fiscalizador solo puede auditar rutas en estado Finalizada u Observada", 409

            if nuevo_estado == "Finalizada":
                if rol_usuario != "Administrador":
                    pendientes = ruta_repo.contar_puntos_pendientes(ruta_id)
                    if pendientes > 0:
                        connection.rollback()
                        return None, f"No se puede finalizar la ruta: quedan {pendientes} punto(s) pendiente(s)", 409
                ruta_repo.finalizar(ruta_id)
            else:
                ruta_repo.actualizar_estado(ruta_id, nuevo_estado, fecha=fecha_limpia, turno=turno_limpio)

            texto_comentario = (comentario or "").strip() or f"Cambio de estado a {nuevo_estado} por {rol_usuario}"
            if fecha_limpia and turno_limpio:
                texto_comentario += f" [Reapertura: {fecha_limpia} · Turno {turno_limpio}]"
            elif fecha_limpia:
                texto_comentario += f" [Reapertura: {fecha_limpia}]"
            elif turno_limpio:
                texto_comentario += f" [Reapertura: Turno {turno_limpio}]"

            ruta_repo.registrar_historial(
                id_ruta=ruta_id,
                id_usuario=usuario_id,
                estado_anterior=estado_anterior,
                estado_nuevo=nuevo_estado,
                comentario=texto_comentario
            )
            connection.commit()
            codigo_ruta = ruta["codigo"]
            operario_id = ruta["id_operario"]
        except Exception:
            connection.rollback()
            raise
        finally:
            connection.close()

        if rol_usuario == "Fiscalizador":
            notificar_rol(
                rol="Supervisor",
                id_ruta=ruta_id,
                tipo="OBSERVACION_FISCALIZADOR",
                title=f"Control de Fiscalización ({nuevo_estado})",
                body=f"Ruta {codigo_ruta}: {texto_comentario}",
                data_extra={"tipo": "OBSERVACION_FISCALIZADOR", "id_ruta": ruta_id}
            )
            notificar_usuario(
                usuario_id=int(operario_id),
                id_ruta=ruta_id,
                tipo="OBSERVACION_FISCALIZADOR",
                title=f"Observación en ruta {codigo_ruta}",
                body=texto_comentario,
                data_extra={"tipo": "OBSERVACION_FISCALIZADOR", "id_ruta": ruta_id}
            )
        elif rol_usuario in ("Supervisor", "Administrador") and nuevo_estado in ("Programada", "En curso") and operario_id:
            info_horario = f" para el {fecha_limpia} en turno {turno_limpio}" if (fecha_limpia and turno_limpio) else ""
            notificar_usuario(
                usuario_id=int(operario_id),
                id_ruta=ruta_id,
                tipo="RUTA_REABIERTA",
                title=f"Ruta reabierta: {codigo_ruta}",
                body=f"La ruta {codigo_ruta} ha sido reabierta en estado {nuevo_estado}{info_horario}. Motivo: {(comentario or '').strip() or 'Reapertura operativa'}",
                data_extra={"tipo": "RUTA_REABIERTA", "id_ruta": ruta_id}
            )

        return {"ruta_id": ruta_id, "estado": nuevo_estado, "fecha": fecha_limpia, "turno": turno_limpio}, "Estado de ruta actualizado correctamente", 200

    def eliminar_ruta(self, ruta_id, rol_usuario):
        """Permite al Administrador o Supervisor eliminar una ruta del sistema."""
        if rol_usuario not in ("Supervisor", "Administrador"):
            return None, "Acceso denegado: se requiere rol Supervisor o Administrador", 403

        connection = get_connection()
        try:
            connection.begin()
            repository = RutaRepository(connection)
            ruta = repository.obtener_por_id(ruta_id)
            if not ruta:
                connection.rollback()
                return None, "Ruta no encontrada", 404

            repository.eliminar(ruta_id)
            connection.commit()
            return {"ruta_id": ruta_id, "codigo": ruta["codigo"]}, "Ruta eliminada correctamente del sistema", 200
        except Exception:
            connection.rollback()
            raise
        finally:
            connection.close()

    def obtener_historial(self, ruta_id, rol_usuario=None, usuario_id=None):
        connection = get_connection()
        try:
            repository = RutaRepository(connection)
            ruta = repository.obtener_por_id(ruta_id)
            if ruta is None:
                return None, "Ruta no encontrada", 404

            if not self._verificar_acceso_ruta(ruta, rol_usuario, usuario_id):
                return None, "Acceso denegado: no puedes ver historial de una ruta ajena", 403

            historial = repository.obtener_historial(ruta_id)
            return historial, "Historial de la ruta obtenido correctamente", 200
        finally:
            connection.close()

    def obtener_incidencias(self, ruta_id, rol_usuario=None, usuario_id=None):
        self.verificar_rutas_fuera_de_horario()
        connection = get_connection()
        try:
            incidencia_repo = IncidenciaRepository(connection)
            ruta_repo = RutaRepository(connection)
            ruta = ruta_repo.obtener_por_id(ruta_id)
            if ruta is None:
                return None, "Ruta no encontrada", 404

            if not self._verificar_acceso_ruta(ruta, rol_usuario, usuario_id):
                return None, "Acceso denegado: no puedes ver incidencias de una ruta ajena", 403

            incidencias = incidencia_repo.listar_por_ruta(ruta_id)
            return incidencias, "Incidencias de la ruta obtenidas correctamente", 200
        finally:
            connection.close()

    def eliminar(self, ruta_id, rol_usuario):
        return self.eliminar_ruta(ruta_id, rol_usuario)

    def obtener_tracking(self, ruta_id, rol_usuario=None, usuario_id=None):
        self.verificar_rutas_fuera_de_horario()
        connection = get_connection()
        try:
            repository = RutaRepository(connection)
            ruta = repository.obtener_por_id(ruta_id)
            if ruta is None:
                return None, "Ruta no encontrada", 404

            if not self._verificar_acceso_ruta(ruta, rol_usuario, usuario_id):
                return None, "Acceso denegado a esta ruta", 403

            puntos = repository.obtener_puntos_de_ruta(ruta_id)
            ubicacion = self._calcular_ubicacion_operario(ruta, connection)

            data = {
                "ruta_id": ruta_id,
                "codigo": ruta.get("codigo"),
                "estado": ruta.get("estado"),
                "fecha": str(ruta.get("fecha")),
                "turno": ruta.get("turno"),
                "hora_inicio": str(ruta.get("hora_inicio") or ""),
                "operario": {
                    "id": ruta.get("id_operario"),
                    "nombre": ruta.get("nombre_operario"),
                    "correo": ruta.get("correo_operario")
                },
                "vehiculo": {
                    "id": ruta.get("id_vehiculo"),
                    "placa": ruta.get("placa_vehiculo"),
                    "tipo": ruta.get("tipo_vehiculo")
                },
                "ubicacion": ubicacion,
                "total_puntos": len(puntos),
                "puntos_atendidos": sum(1 for p in puntos if p.get("estado") == "Atendido"),
                "puntos_con_incidencia": sum(1 for p in puntos if p.get("estado") == "Con Incidencia"),
                "puntos_pendientes": sum(1 for p in puntos if p.get("estado") == "Pendiente"),
                "porcentaje_avance": ruta.get("porcentaje_avance", 0)
            }
            return data, "Tracking obtenido correctamente", 200
        finally:
            connection.close()

    def actualizar_posicion(self, ruta_id, latitud, longitud, usuario_id, rol_usuario, rumbo=None, velocidad=None):
        connection = get_connection()
        try:
            repository = RutaRepository(connection)
            ruta = repository.obtener_por_id(ruta_id)
            if ruta is None:
                return None, "Ruta no encontrada", 404

            if not self._verificar_acceso_ruta(ruta, rol_usuario, usuario_id):
                return None, "Acceso denegado a esta ruta", 403

            ahora_peru = datetime.now(timezone(timedelta(hours=-5)))
            data = {
                "latitud": latitud,
                "longitud": longitud,
                "rumbo": rumbo,
                "velocidad_kmh": velocidad,
                "hora_actualizacion": ahora_peru.strftime("%H:%M:%S"),
                "en_tiempo_real": True,
                "es_gps_real": True
            }
            _TRACKING_CACHE[ruta_id] = data
            return data, "Posición actualizada correctamente", 200
        finally:
            connection.close()
