from flask_jwt_extended import create_access_token
from werkzeug.security import check_password_hash
from database import get_connection
from repositories.usuario_repository import UsuarioRepository


class AuthService:
    def login(self, correo, password, fcm_token=None):
        connection = get_connection()
        try:
            repository = UsuarioRepository(connection)
            usuario = repository.buscar_por_correo(correo)

            if usuario is None:
                return None, "Correo o contraseña incorrectos", 401

            estado_val = usuario.get("estado")
            if estado_val is None or estado_val == 0 or estado_val is False or str(estado_val).strip() in ("0", "False", "false", "INACTIVO"):
                return None, "Acceso denegado: tu cuenta se encuentra desactivada o inactiva. Comunícate con el supervisor.", 403

            if not check_password_hash(usuario["password_hash"], password):
                return None, "Correo o contraseña incorrectos", 401

            # Si se envía token FCM al iniciar sesión (cambio o rotación de dispositivo),
            # asociar este dispositivo al usuario y desasociarlo de cuentas previas en el mismo equipo.
            if fcm_token and str(fcm_token).strip():
                fcm_token_limpio = str(fcm_token).strip()
                repository.actualizar_fcm_token(usuario["id"], fcm_token_limpio)
                connection.commit()
                usuario["fcm_token"] = fcm_token_limpio

            token = create_access_token(
                identity=str(usuario["id"]),
                additional_claims={
                    "rol": usuario["rol"],
                    "nombre": usuario["nombre"]
                }
            )

            data = {
                "usuario_id": usuario["id"],
                "nombre":     usuario["nombre"],
                "correo":     usuario["correo"],
                "rol":        usuario["rol"],
                "fcm_token":  usuario.get("fcm_token"),
                "token":      token
            }
            return data, "Inicio de sesión satisfactorio", 200
        except Exception:
            connection.rollback()
            raise
        finally:
            connection.close()

    def actualizar_fcm_token(self, usuario_id, fcm_token):
        if not fcm_token:
            return None, "El campo fcm_token es obligatorio", 400

        connection = get_connection()
        try:
            repository = UsuarioRepository(connection)
            filas = repository.actualizar_fcm_token(usuario_id, fcm_token)
            connection.commit()

            if filas == 0:
                return None, "Usuario no encontrado", 404

            return {"usuario_id": usuario_id, "fcm_token": fcm_token}, "Token FCM actualizado correctamente", 200
        except Exception:
            connection.rollback()
            raise
        finally:
            connection.close()

    def cerrar_sesion(self, usuario_id):
        """Desasocia el token FCM del dispositivo al cerrar sesión (Módulo 1)."""
        connection = get_connection()
        try:
            repository = UsuarioRepository(connection)
            repository.actualizar_fcm_token(usuario_id, None)
            connection.commit()
            return {"usuario_id": usuario_id}, "Sesión cerrada y dispositivo desasociado", 200
        except Exception:
            connection.rollback()
            raise
        finally:
            connection.close()
