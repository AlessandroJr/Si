from database import get_connection
from repositories.vehiculo_repository import VehiculoRepository


class VehiculoService:
    def listar_disponibles(self):
        connection = get_connection()
        try:
            repository = VehiculoRepository(connection)
            vehiculos = repository.listar_disponibles()
            return vehiculos, "Vehículos disponibles obtenidos correctamente", 200
        finally:
            connection.close()

    def listar_todos(self):
        connection = get_connection()
        try:
            repository = VehiculoRepository(connection)
            vehiculos = repository.listar_todos()
            return vehiculos, "Vehículos obtenidos correctamente", 200
        finally:
            connection.close()

    def crear_vehiculo(self, placa, tipo, capacidad, codigo_qr=None, estado="Operativo", rol=None):
        rol_sol = str(rol or "").strip().capitalize()
        if rol_sol not in ("Supervisor", "Administrador"):
            return None, "Acceso denegado: solo Supervisor o Administrador pueden registrar nuevos vehículos", 403

        if not placa or not str(placa).strip():
            return None, "La placa del vehículo es obligatoria", 400

        placa_limpia = str(placa).strip().upper()
        if len(placa_limpia) < 3 or len(placa_limpia) > 10:
            return None, "La placa del vehículo debe tener entre 3 y 10 caracteres", 400

        if not tipo or not str(tipo).strip():
            tipo = "Compactador"
        else:
            tipo = str(tipo).strip()

        if capacidad is None:
            return None, "La capacidad de carga del vehículo es obligatoria", 400

        try:
            cap_num = float(capacidad)
            if cap_num <= 0:
                return None, "La capacidad del vehículo debe ser mayor a 0", 400
        except (TypeError, ValueError):
            return None, "La capacidad debe ser un valor numérico válido", 400

        if not codigo_qr or not str(codigo_qr).strip():
            codigo_qr = f"QR_VEH_{placa_limpia}"
        else:
            codigo_qr = str(codigo_qr).strip().upper()

        if estado not in ("Operativo", "Mantenimiento", "Inoperativo"):
            estado = "Operativo"

        connection = get_connection()
        try:
            connection.begin()
            repository = VehiculoRepository(connection)

            existente = repository.buscar_por_placa(placa_limpia)
            if existente:
                connection.rollback()
                return None, f"Ya existe un vehículo registrado con la placa '{placa_limpia}'", 409

            vehiculo_creado = repository.crear(
                placa=placa_limpia,
                tipo=tipo,
                capacidad=cap_num,
                codigo_qr=codigo_qr,
                estado=estado
            )
            connection.commit()

            # Generar tarjeta QR de vehículo si aplica
            try:
                from utils.qr_generator import generar_tarjeta_qr
                generar_tarjeta_qr(
                    codigo_qr=codigo_qr,
                    nombre=f"Vehículo {placa_limpia} ({tipo})",
                    direccion=f"Capacidad: {cap_num:.1f} Tn · Estado: {estado}"
                )
            except Exception as ex:
                print(f"[WARN] Error generando imagen QR de vehículo {codigo_qr}: {ex}")

            # Notificación FCM al Fiscalizador ante nuevo vehículo registrado
            try:
                from firebase.fcm import notificar_rol
                notificar_rol(
                    rol="Fiscalizador",
                    id_ruta=None,
                    tipo="NUEVO_VEHICULO",
                    title="Nuevo vehículo registrado",
                    body=f"Se ha incorporado el vehículo con placa {placa_limpia} ({tipo}, {cap_num:.1f} Tn) a la flota activa.",
                    data_extra={
                        "tipo": "NUEVO_VEHICULO",
                        "placa": placa_limpia,
                        "id_vehiculo": vehiculo_creado.get("id")
                    }
                )
            except Exception as ex_fcm:
                print(f"[WARN] Error notificando nuevo vehículo a Fiscalizadores: {ex_fcm}")

            return vehiculo_creado, "Vehículo registrado exitosamente", 201
        except Exception:
            connection.rollback()
            raise
        finally:
            connection.close()

    def actualizar_vehiculo(self, vehiculo_id, placa, tipo, capacidad, estado, rol=None):
        rol_sol = str(rol or "").strip().capitalize()
        if rol_sol not in ("Supervisor", "Administrador"):
            return None, "Acceso denegado: solo Supervisor o Administrador pueden modificar vehículos", 403

        if not placa or not str(placa).strip():
            return None, "La placa del vehículo es obligatoria", 400

        placa_limpia = str(placa).strip().upper()
        if len(placa_limpia) < 3 or len(placa_limpia) > 10:
            return None, "La placa debe tener entre 3 y 10 caracteres", 400

        tipo_limpio = str(tipo).strip() if tipo else "Compactador"

        try:
            cap_num = float(capacidad)
            if cap_num <= 0:
                return None, "La capacidad debe ser mayor a 0", 400
        except (TypeError, ValueError):
            return None, "La capacidad debe ser un valor numérico válido", 400

        if estado not in ("Operativo", "Mantenimiento", "Inoperativo"):
            estado = "Operativo"

        connection = get_connection()
        try:
            connection.begin()
            repository = VehiculoRepository(connection)
            vehiculo = repository.buscar_por_id(vehiculo_id)
            if not vehiculo:
                connection.rollback()
                return None, "Vehículo no encontrado", 404

            existente = repository.buscar_por_placa(placa_limpia)
            if existente and existente["id"] != int(vehiculo_id):
                connection.rollback()
                return None, f"La placa '{placa_limpia}' ya pertenece a otro vehículo", 409

            repository.actualizar(vehiculo_id, placa_limpia, tipo_limpio, cap_num, estado)
            connection.commit()

            return {
                "id": vehiculo_id,
                "placa": placa_limpia,
                "tipo": tipo_limpio,
                "capacidad": cap_num,
                "estado": estado
            }, "Vehículo actualizado correctamente", 200
        except Exception:
            connection.rollback()
            raise
        finally:
            connection.close()

    def eliminar_vehiculo(self, vehiculo_id, rol=None):
        rol_sol = str(rol or "").strip().capitalize()
        if rol_sol not in ("Supervisor", "Administrador"):
            return None, "Acceso denegado: solo Supervisor o Administrador pueden eliminar vehículos", 403

        connection = get_connection()
        try:
            connection.begin()
            repository = VehiculoRepository(connection)
            vehiculo = repository.buscar_por_id(vehiculo_id)
            if not vehiculo:
                connection.rollback()
                return None, "Vehículo no encontrado", 404

            repository.eliminar(vehiculo_id)
            connection.commit()

            return {"id": vehiculo_id}, f"Vehículo con placa {vehiculo.get('placa')} eliminado correctamente", 200
        except Exception:
            connection.rollback()
            raise
        finally:
            connection.close()

