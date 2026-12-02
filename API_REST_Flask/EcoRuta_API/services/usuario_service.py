import mimetypes
import os
import time
from werkzeug.security import generate_password_hash
from werkzeug.utils import secure_filename

from config import Config
from database import get_connection
from repositories.usuario_repository import UsuarioRepository


class UsuarioService:
    def listar_operarios(self):
        connection = get_connection()
        try:
            repository = UsuarioRepository(connection)
            operarios = repository.listar_operarios()
            return operarios, "Operarios obtenidos correctamente", 200
        finally:
            connection.close()

    def listar_supervisores(self):
        connection = get_connection()
        try:
            repository = UsuarioRepository(connection)
            supervisores = repository.listar_por_rol("Supervisor")
            return supervisores, "Supervisores obtenidos correctamente", 200
        finally:
            connection.close()

    def listar_fiscalizadores(self):
        connection = get_connection()
        try:
            repository = UsuarioRepository(connection)
            fiscalizadores = repository.listar_por_rol("Fiscalizador")
            return fiscalizadores, "Fiscalizadores obtenidos correctamente", 200
        finally:
            connection.close()

    def crear_usuario(self, nombre, correo, password, rol, usuario_solicitante_rol):
        rol_sol = str(usuario_solicitante_rol or "").strip().capitalize()
        if rol_sol not in ("Supervisor", "Administrador"):
            return None, "Acceso denegado: solo el Supervisor o Administrador pueden crear nuevos usuarios", 403

        if not nombre or not str(nombre).strip():
            return None, "El nombre del usuario es obligatorio", 400

        if not correo or not str(correo).strip():
            return None, "El correo electrónico es obligatorio", 400

        if not password or not str(password).strip():
            return None, "La contraseña es obligatoria", 400

        rol_limpio = str(rol or "").strip().capitalize()
        if not rol_limpio or rol_limpio not in ("Supervisor", "Operario", "Fiscalizador", "Administrador"):
            return None, "El rol debe ser 'Supervisor', 'Operario', 'Fiscalizador' o 'Administrador'", 400

        connection = get_connection()
        try:
            connection.begin()
            repository = UsuarioRepository(connection)

            correo_limpio = str(correo).strip().lower()
            existente = repository.buscar_por_correo(correo_limpio)
            if existente:
                connection.rollback()
                return None, f"Ya existe un usuario registrado con el correo '{correo_limpio}'", 409

            from werkzeug.security import generate_password_hash
            password_hash = generate_password_hash(str(password), method="pbkdf2:sha256")

            nuevo_id = repository.crear_usuario(
                nombre=str(nombre).strip(),
                correo=correo_limpio,
                password_hash=password_hash,
                rol=rol_limpio
            )
            connection.commit()

            data = {
                "id": nuevo_id,
                "usuario_id": nuevo_id,
                "nombre": str(nombre).strip(),
                "correo": correo_limpio,
                "rol": rol_limpio,
                "estado": "ACTIVO"
            }
            return data, f"Usuario {rol_limpio} '{nombre}' creado exitosamente", 201
        except Exception:
            connection.rollback()
            raise
        finally:
            connection.close()

    def obtener_perfil(self, usuario_id):
        connection = get_connection()
        try:
            repository = UsuarioRepository(connection)
            usuario = repository.buscar_por_id(usuario_id)
            if not usuario:
                return None, "Usuario no encontrado", 404

            estado_val = usuario.get("estado")
            if estado_val is None or estado_val == 0 or estado_val is False or str(estado_val).strip() in ("0", "False", "false", "INACTIVO"):
                return None, "Acceso denegado: tu cuenta se encuentra desactivada o inactiva. Comunícate con el supervisor.", 403

            # Descomponer el nombre completo en nombres y apellidos para máxima compatibilidad con CampusGO
            nombre_completo = (usuario.get("nombre") or "").strip()
            partes = nombre_completo.split(" ")
            if len(partes) >= 3:
                # Ej: "Carlos Mendoza Ruiz" -> nombres: "Carlos", apellidos: "Mendoza Ruiz"
                nombres = partes[0]
                apellidos = " ".join(partes[1:])
            elif len(partes) == 2:
                nombres = partes[0]
                apellidos = partes[1]
            else:
                nombres = nombre_completo
                apellidos = ""

            fecha_dt = usuario.get("fecha_creacion")
            if hasattr(fecha_dt, "strftime"):
                fecha_formateada = fecha_dt.strftime("%d-%m-%Y")
                fecha_iso = fecha_dt.strftime("%Y-%m-%d %H:%M:%S")
            else:
                fecha_formateada = str(fecha_dt) if fecha_dt else None
                fecha_iso = fecha_formateada

            data = {
                "usuario_id": usuario["id"],
                "id": usuario["id"],
                "email": usuario.get("correo") or "",
                "correo": usuario.get("correo") or "",
                "nombre": nombre_completo,
                "nombres": nombres,
                "apellidos": apellidos,
                "rol": usuario.get("rol") or "",
                "estado": "ACTIVO" if usuario.get("estado") else "INACTIVO",
                "foto": usuario.get("foto") or "default.png",
                "fecha_registro": fecha_formateada,
                "fecha_creacion": fecha_iso,
            }
            return data, "Perfil obtenido correctamente", 200
        finally:
            connection.close()

    def obtener_foto_perfil(self, usuario_id):
        """
        Obtiene la ruta privada de la foto del usuario autenticado (mismo enfoque de CampusGO).
        Retorna: ruta_archivo, mimetype, mensaje, http_code
        """
        connection = get_connection()
        try:
            repository = UsuarioRepository(connection)
            usuario = repository.obtener_foto_por_usuario(usuario_id)
            if usuario is None:
                return None, None, "Usuario no encontrado", 404

            if not usuario.get("estado"):
                return None, None, "El usuario se encuentra inactivo", 403

            nombre_foto = usuario.get("foto") or "default.png"
            nombre_seguro = os.path.basename(nombre_foto)

            ruta_base = os.path.realpath(Config.PROFILE_PHOTO_DIR)
            ruta_archivo = os.path.realpath(os.path.join(ruta_base, nombre_seguro))

            if os.path.commonpath([ruta_base, ruta_archivo]) != ruta_base:
                return None, None, "Ruta de foto no válida", 400

            if not os.path.isfile(ruta_archivo):
                # Fallback al avatar por defecto si el archivo específico no existe
                ruta_default = os.path.realpath(os.path.join(ruta_base, "default.png"))
                if os.path.isfile(ruta_default):
                    ruta_archivo = ruta_default
                else:
                    return None, None, "Archivo de foto no encontrado", 404

            mimetype, _ = mimetypes.guess_type(ruta_archivo)
            if mimetype is None or not mimetype.startswith("image/"):
                mimetype = "image/png"

            return ruta_archivo, mimetype, "Foto de perfil obtenida correctamente", 200
        finally:
            connection.close()

    def listar_todos(self, rol_solicitante, filtro_rol=None, filtro_estado=None):
        """Lista todos los usuarios (exclusivo para Supervisor y Administrador)."""
        rol_sol = str(rol_solicitante).strip().capitalize()
        if rol_sol not in ("Supervisor", "Administrador"):
            return None, "Acceso denegado: se requiere rol Supervisor o Administrador", 403

        connection = get_connection()
        try:
            repository = UsuarioRepository(connection)
            usuarios = repository.listar_todos(rol=filtro_rol, estado=filtro_estado)

            resultado = []
            for u in usuarios:
                fecha_dt = u.get("fecha_creacion")
                if hasattr(fecha_dt, "strftime"):
                    fecha_str = fecha_dt.strftime("%Y-%m-%d %H:%M:%S")
                else:
                    fecha_str = str(fecha_dt) if fecha_dt else ""

                resultado.append({
                    "id": u["id"],
                    "usuario_id": u["id"],
                    "nombre": u.get("nombre") or "",
                    "correo": u.get("correo") or "",
                    "email": u.get("correo") or "",
                    "rol": u.get("rol") or "",
                    "estado": 1 if u.get("estado") in (1, True, "1") else 0,
                    "activo": bool(u.get("estado")),
                    "foto": u.get("foto") or "default.png",
                    "fecha_creacion": fecha_str
                })

            return resultado, "Usuarios obtenidos correctamente", 200
        finally:
            connection.close()

    def actualizar_usuario(self, usuario_id, datos, rol_solicitante):
        """Actualiza los datos de un usuario (exclusivo para Administrador)."""
        rol_sol = str(rol_solicitante).strip().capitalize()
        if rol_sol != "Administrador":
            return None, "Acceso denegado: solo el Administrador puede editar la información de los usuarios", 403

        nombre = (datos.get("nombre") or "").strip()
        correo = (datos.get("correo") or datos.get("email") or "").strip().lower()
        rol = (datos.get("rol") or "").strip().capitalize()

        if not nombre:
            return None, "El nombre es obligatorio", 400
        if not correo or "@" not in correo:
            return None, "El correo electrónico no es válido", 400
        if rol not in ("Supervisor", "Operario", "Fiscalizador", "Administrador"):
            return None, "Rol no válido. Permitidos: Supervisor, Operario, Fiscalizador, Administrador", 400

        connection = get_connection()
        try:
            connection.begin()
            repository = UsuarioRepository(connection)
            usuario = repository.buscar_por_id(usuario_id)
            if not usuario:
                connection.rollback()
                return None, "Usuario no encontrado", 404

            # Verificar si el correo pertenece a otro usuario
            usuario_con_correo = repository.buscar_por_correo(correo)
            if usuario_con_correo and usuario_con_correo["id"] != int(usuario_id):
                connection.rollback()
                return None, f"El correo '{correo}' ya está en uso por otro usuario", 409

            repository.actualizar_usuario(usuario_id, nombre, correo, rol)

            # Si se proporcionó una nueva contraseña, actualizarla
            password_nuevo = datos.get("password")
            if password_nuevo and str(password_nuevo).strip():
                pwd_hash = generate_password_hash(str(password_nuevo).strip(), method="pbkdf2:sha256")
                repository.actualizar_password(usuario_id, pwd_hash)

            # Si se proporcionó estado, actualizarlo
            hubo_cambio_estado = False
            estado_val = usuario.get("estado")
            if datos.get("estado") is not None:
                estado_nuevo_val = 1 if datos.get("estado") in (1, True, "1", "true", "True", "ACTIVO") else 0
                if estado_nuevo_val != usuario.get("estado"):
                    hubo_cambio_estado = True
                    estado_val = estado_nuevo_val
                    repository.actualizar_estado(usuario_id, estado_val)

            connection.commit()

            # Notificación al Fiscalizador si cambió el estado de un operario
            if hubo_cambio_estado and rol == "Operario":
                try:
                    from firebase.fcm import notificar_rol, notificar_usuario
                    estado_texto = "ACTIVO" if estado_val == 1 else "INACTIVO"
                    notificar_rol(
                        rol="Fiscalizador",
                        id_ruta=None,
                        tipo="ESTADO_OPERARIO",
                        title="Cambio de estado de operario",
                        body=f"El operario {nombre} ahora se encuentra en estado {estado_texto}.",
                        data_extra={
                            "tipo": "ESTADO_OPERARIO",
                            "id_operario": usuario_id,
                            "nuevo_estado": estado_texto
                        }
                    )
                    if estado_val == 0:
                        notificar_usuario(
                            usuario_id=usuario_id,
                            id_ruta=None,
                            tipo="CUENTA_DESACTIVADA",
                            title="Cuenta desactivada",
                            body="Tu cuenta ha sido desactivada. Comunícate con el supervisor o administrador.",
                            data_extra={"tipo": "CUENTA_DESACTIVADA"}
                        )
                except Exception as ex_fcm:
                    print(f"[WARN] Error notificando cambio de estado de operario en actualización: {ex_fcm}")

            return {
                "id": usuario_id,
                "nombre": nombre,
                "correo": correo,
                "rol": rol
            }, "Usuario actualizado correctamente", 200
        except Exception as ex:
            connection.rollback()
            raise ex
        finally:
            connection.close()

    def cambiar_estado(self, usuario_id, nuevo_estado, rol_solicitante, id_solicitante):
        """Activa o desactiva un usuario (exclusivo para Administrador)."""
        rol_sol = str(rol_solicitante).strip().capitalize()
        if rol_sol != "Administrador":
            return None, "Acceso denegado: solo el Administrador puede cambiar el estado o dar de baja a usuarios", 403

        usuario_id = int(usuario_id)
        id_solicitante = int(id_solicitante)
        estado_val = 1 if nuevo_estado in (1, True, "1", "true", "True") else 0

        # Impedir que un usuario desactive su propia cuenta en sesión activa
        if usuario_id == id_solicitante and estado_val == 0:
            return None, "No puedes desactivar tu propia cuenta en sesión activa", 400

        connection = get_connection()
        try:
            repository = UsuarioRepository(connection)
            usuario = repository.buscar_por_id(usuario_id)
            if not usuario:
                return None, "Usuario no encontrado", 404

            repository.actualizar_estado(usuario_id, estado_val)
            connection.commit()

            nombre_usuario = usuario.get("nombre", "")
            rol_usuario = usuario.get("rol", "")
            estado_str = "activado" if estado_val == 1 else "desactivado"
        except Exception as ex:
            connection.rollback()
            raise ex
        finally:
            connection.close()

        # Notificación al Fiscalizador cuando un operario cambia de estado
        if str(rol_usuario).strip().capitalize() == "Operario":
            try:
                from firebase.fcm import notificar_rol, notificar_usuario
                estado_texto = "ACTIVO" if estado_val == 1 else "INACTIVO"
                notificar_rol(
                    rol="Fiscalizador",
                    id_ruta=None,
                    tipo="ESTADO_OPERARIO",
                    title="Cambio de estado de operario",
                    body=f"El operario {nombre_usuario} ahora se encuentra en estado {estado_texto}.",
                    data_extra={
                        "tipo": "ESTADO_OPERARIO",
                        "id_operario": usuario_id,
                        "nuevo_estado": estado_texto
                    }
                )

                # Si se desactiva, notificar también al propio operario para alertarlo
                if estado_val == 0:
                    notificar_usuario(
                        usuario_id=usuario_id,
                        id_ruta=None,
                        tipo="CUENTA_DESACTIVADA",
                        title="Cuenta desactivada",
                        body="Tu cuenta ha sido desactivada. Comunícate con el supervisor o administrador.",
                        data_extra={"tipo": "CUENTA_DESACTIVADA"}
                    )
            except Exception as ex_fcm:
                print(f"[WARN] Error notificando cambio de estado de operario: {ex_fcm}")

        return {
            "id": usuario_id,
            "estado": estado_val,
            "activo": bool(estado_val)
        }, f"Usuario {estado_str} correctamente", 200

    def cambiar_foto_usuario(self, usuario_id, foto_file, rol_solicitante):
        """Permite al administrador cambiar la foto de perfil de cualquier usuario."""
        rol_sol = str(rol_solicitante).strip().capitalize()
        if rol_sol != "Administrador":
            return None, "Acceso denegado: solo el Administrador puede cambiar la foto de perfil de los usuarios", 403

        if not foto_file or foto_file.filename == "":
            return None, "Debe seleccionar un archivo de imagen válido", 400

        extensiones_validas = {".png", ".jpg", ".jpeg", ".webp"}
        nombre_original = secure_filename(foto_file.filename)
        _, ext = os.path.splitext(nombre_original.lower())

        if ext not in extensiones_validas:
            return None, "Formato de imagen no permitido. Use PNG, JPG o WEBP", 400

        connection = get_connection()
        try:
            repository = UsuarioRepository(connection)
            usuario = repository.buscar_por_id(usuario_id)
            if not usuario:
                return None, "Usuario no encontrado", 404

            os.makedirs(Config.PROFILE_PHOTO_DIR, exist_ok=True)
            timestamp = int(time.time())
            nuevo_nombre_archivo = f"user_{usuario_id}_{timestamp}{ext}"
            ruta_destino = os.path.join(Config.PROFILE_PHOTO_DIR, nuevo_nombre_archivo)

            foto_file.save(ruta_destino)

            repository.actualizar_foto(usuario_id, nuevo_nombre_archivo)
            connection.commit()

            return {
                "id": usuario_id,
                "foto": nuevo_nombre_archivo
            }, "Foto de perfil actualizada exitosamente", 200
        except Exception as ex:
            connection.rollback()
            raise ex
        finally:
            connection.close()

    def eliminar_usuario(self, usuario_id, rol_solicitante, id_solicitante):
        """Permite exclusivamente al Administrador eliminar a un usuario del sistema."""
        rol_sol = str(rol_solicitante).strip().capitalize()
        if rol_sol != "Administrador":
            return None, "Acceso denegado: solo el Administrador puede eliminar usuarios", 403

        usuario_id = int(usuario_id)
        if int(id_solicitante) == usuario_id:
            return None, "No puedes eliminar tu propia cuenta en sesión activa", 400

        connection = get_connection()
        try:
            connection.begin()
            repository = UsuarioRepository(connection)
            usuario = repository.buscar_por_id(usuario_id)
            if not usuario:
                connection.rollback()
                return None, "Usuario no encontrado", 404

            repository.eliminar(usuario_id)
            connection.commit()

            return {
                "id": usuario_id,
                "nombre": usuario.get("nombre")
            }, f"Usuario '{usuario.get('nombre')}' eliminado correctamente", 200
        except Exception as ex:
            connection.rollback()
            raise ex
        finally:
            connection.close()

        if ext not in extensiones_validas:
            return None, "Formato de imagen no permitido. Use PNG, JPG o WEBP", 400

        connection = get_connection()
        try:
            repository = UsuarioRepository(connection)
            usuario = repository.buscar_por_id(usuario_id)
            if not usuario:
                return None, "Usuario no encontrado", 404

            os.makedirs(Config.PROFILE_PHOTO_DIR, exist_ok=True)
            timestamp = int(time.time())
            nuevo_nombre_archivo = f"user_{usuario_id}_{timestamp}{ext}"
            ruta_destino = os.path.join(Config.PROFILE_PHOTO_DIR, nuevo_nombre_archivo)

            foto_file.save(ruta_destino)

            repository.actualizar_foto(usuario_id, nuevo_nombre_archivo)
            connection.commit()

            return {
                "id": usuario_id,
                "foto": nuevo_nombre_archivo
            }, "Foto de perfil actualizada exitosamente", 200
        except Exception as ex:
            connection.rollback()
            raise ex
        finally:
            connection.close()

    def obtener_foto_de_usuario(self, usuario_id):
        """
        Devuelve el archivo de foto de perfil de cualquier usuario dado su ID.
        Retorna: ruta_archivo, mimetype, mensaje, http_code
        """
        connection = get_connection()
        try:
            repository = UsuarioRepository(connection)
            usuario = repository.obtener_foto_por_usuario(usuario_id)
            if usuario is None:
                return None, None, "Usuario no encontrado", 404

            nombre_foto = usuario.get("foto") or "default.png"
            nombre_seguro = os.path.basename(nombre_foto)

            ruta_base = os.path.realpath(Config.PROFILE_PHOTO_DIR)
            ruta_archivo = os.path.realpath(os.path.join(ruta_base, nombre_seguro))

            if os.path.commonpath([ruta_base, ruta_archivo]) != ruta_base:
                return None, None, "Ruta de foto no válida", 400

            if not os.path.isfile(ruta_archivo):
                ruta_default = os.path.realpath(os.path.join(ruta_base, "default.png"))
                if os.path.isfile(ruta_default):
                    ruta_archivo = ruta_default
                else:
                    return None, None, "Archivo de foto no encontrado", 404

            mimetype, _ = mimetypes.guess_type(ruta_archivo)
            if mimetype is None or not mimetype.startswith("image/"):
                mimetype = "image/png"

            return ruta_archivo, mimetype, "Foto obtenida correctamente", 200
        finally:
            connection.close()
