from flask import Blueprint, request, send_file
from flask_jwt_extended import jwt_required, get_jwt, get_jwt_identity
from services.usuario_service import UsuarioService
from utils.response import success_response, error_response

usuario_bp = Blueprint("usuarios", __name__)


@usuario_bp.route("/api/usuarios", methods=["GET"])
@jwt_required()
def listar_todos():
    claims = get_jwt()
    rol = str(claims.get("rol", "")).strip().capitalize()

    if rol not in ("Supervisor", "Administrador"):
        return error_response("Acceso denegado: se requiere rol Supervisor o Administrador", 403)

    filtro_rol = request.args.get("rol")
    filtro_estado = request.args.get("estado")

    data, message, code = UsuarioService().listar_todos(
        rol_solicitante=rol,
        filtro_rol=filtro_rol,
        filtro_estado=filtro_estado
    )
    if data is None:
        return error_response(message, code)
    return success_response(data, message, code)


@usuario_bp.route("/api/usuarios/operarios", methods=["GET"])
@jwt_required()
def listar_operarios():
    claims = get_jwt()
    rol = str(claims.get("rol", "")).strip().capitalize()

    if rol not in ("Supervisor", "Administrador"):
        return error_response("Acceso denegado: se requiere rol Supervisor o Administrador", 403)

    data, message, code = UsuarioService().listar_operarios()
    return success_response(data, message, code)


@usuario_bp.route("/api/usuarios/supervisores", methods=["GET"])
@jwt_required()
def listar_supervisores():
    claims = get_jwt()
    rol = str(claims.get("rol", "")).strip().capitalize()

    if rol not in ("Supervisor", "Administrador"):
        return error_response("Acceso denegado: se requiere rol Supervisor o Administrador", 403)

    data, message, code = UsuarioService().listar_supervisores()
    return success_response(data, message, code)


@usuario_bp.route("/api/usuarios/fiscalizadores", methods=["GET"])
@jwt_required()
def listar_fiscalizadores():
    claims = get_jwt()
    rol = str(claims.get("rol", "")).strip().capitalize()

    if rol not in ("Supervisor", "Administrador"):
        return error_response("Acceso denegado: se requiere rol Supervisor o Administrador", 403)

    data, message, code = UsuarioService().listar_fiscalizadores()
    return success_response(data, message, code)


@usuario_bp.route("/api/usuarios", methods=["POST"])
@jwt_required()
def crear_usuario():
    claims = get_jwt()
    rol = str(claims.get("rol", "")).strip().capitalize()

    if rol not in ("Supervisor", "Administrador"):
        return error_response("Acceso denegado: se requiere rol Supervisor o Administrador", 403)

    datos = request.get_json(silent=True) or {}
    data, message, code = UsuarioService().crear_usuario(
        nombre=datos.get("nombre"),
        correo=datos.get("correo") or datos.get("email"),
        password=datos.get("password"),
        rol=datos.get("rol"),
        usuario_solicitante_rol=rol
    )
    if data is None:
        return error_response(message, code)
    return success_response(data, message, code)


@usuario_bp.route("/api/usuarios/<int:usuario_id>", methods=["GET", "PUT", "POST", "PATCH"])
@jwt_required()
def actualizar_usuario(usuario_id):
    claims = get_jwt()
    rol = str(claims.get("rol", "")).strip().capitalize()

    if request.method == "GET":
        if rol not in ("Supervisor", "Administrador"):
            return error_response("Acceso denegado: se requiere rol Supervisor o Administrador", 403)
        data, message, code = UsuarioService().obtener_perfil(usuario_id)
        if data is None:
            return error_response(message, code)
        return success_response(data, message, code)

    # Exclusivo para Administrador: Supervisor no puede editar información de usuarios
    if rol != "Administrador":
        return error_response("Acceso denegado: solo el Administrador puede editar la información de los usuarios", 403)

    datos = request.get_json(silent=True) or {}
    data, message, code = UsuarioService().actualizar_usuario(
        usuario_id=usuario_id,
        datos=datos,
        rol_solicitante=rol
    )
    if data is None:
        return error_response(message, code)
    return success_response(data, message, code)


@usuario_bp.route("/api/usuarios/<int:usuario_id>", methods=["DELETE"])
@jwt_required()
def eliminar_usuario(usuario_id):
    claims = get_jwt()
    rol = str(claims.get("rol", "")).strip().capitalize()
    id_solicitante = get_jwt_identity()

    if rol != "Administrador":
        return error_response("Acceso denegado: solo el Administrador puede eliminar usuarios", 403)

    data, message, code = UsuarioService().eliminar_usuario(
        usuario_id=usuario_id,
        rol_solicitante=rol,
        id_solicitante=id_solicitante
    )
    if data is None:
        return error_response(message, code)
    return success_response(data, message, code)


@usuario_bp.route("/api/usuarios/<int:usuario_id>/estado", methods=["PUT", "POST", "PATCH"])
@jwt_required()
def cambiar_estado(usuario_id):
    claims = get_jwt()
    rol = str(claims.get("rol", "")).strip().capitalize()
    id_solicitante = get_jwt_identity()

    # Exclusivo para Administrador: Supervisor no puede dar de baja o activar usuarios
    if rol != "Administrador":
        return error_response("Acceso denegado: solo el Administrador puede cambiar el estado o dar de baja a usuarios", 403)

    datos = request.get_json(silent=True) or {}
    nuevo_estado = datos.get("estado")
    if nuevo_estado is None:
        return error_response("El campo 'estado' es requerido", 400)

    data, message, code = UsuarioService().cambiar_estado(
        usuario_id=usuario_id,
        nuevo_estado=nuevo_estado,
        rol_solicitante=rol,
        id_solicitante=id_solicitante
    )
    if data is None:
        return error_response(message, code)
    return success_response(data, message, code)


@usuario_bp.route("/api/usuarios/<int:usuario_id>/foto", methods=["POST", "PUT"])
@jwt_required()
def cambiar_foto_usuario(usuario_id):
    claims = get_jwt()
    rol = str(claims.get("rol", "")).strip().capitalize()

    # Exclusivo para Administrador: Supervisor no puede cambiar la foto de perfil de usuarios
    if rol != "Administrador":
        return error_response("Acceso denegado: solo el Administrador puede cambiar la foto de perfil de los usuarios", 403)

    foto_file = request.files.get("foto")
    data, message, code = UsuarioService().cambiar_foto_usuario(
        usuario_id=usuario_id,
        foto_file=foto_file,
        rol_solicitante=rol
    )
    if data is None:
        return error_response(message, code)
    return success_response(data, message, code)


@usuario_bp.route("/api/usuarios/<int:usuario_id>/foto", methods=["GET"])
@jwt_required()
def obtener_foto_usuario(usuario_id):
    """Devuelve la foto del usuario solicitado (accesible con sesión válida)."""
    service = UsuarioService()
    try:
        ruta_archivo, mimetype, message, http_code = service.obtener_foto_de_usuario(usuario_id)
        if ruta_archivo is None:
            return error_response(message, http_code)

        response = send_file(
            ruta_archivo,
            mimetype=mimetype,
            as_attachment=False,
            conditional=True
        )
        response.headers["Cache-Control"] = "private, max-age=300"
        return response
    except Exception as ex:
        print(f"ERROR OBTENER FOTO USUARIO {usuario_id}: {ex}")
        return error_response("No fue posible obtener la foto del usuario", 500)


@usuario_bp.route("/api/perfil", methods=["GET"])
@jwt_required()
def obtener_perfil():
    usuario_id = int(get_jwt_identity())
    data, message, code = UsuarioService().obtener_perfil(usuario_id)

    if data is None:
        return error_response(message, code)

    return success_response(data, message, code)


@usuario_bp.route("/api/perfil/foto", methods=["GET"])
@jwt_required()
def obtener_foto_perfil():
    """
    Devuelve la foto del usuario autenticado (idéntico al flujo CampusGO).
    No recibe usuario_id por URL ni por body; se obtiene desde el JWT.
    """
    usuario_id = int(get_jwt_identity())
    service = UsuarioService()

    try:
        ruta_archivo, mimetype, message, http_code = service.obtener_foto_perfil(usuario_id)
        if ruta_archivo is None:
            return error_response(message, http_code)

        response = send_file(
            ruta_archivo,
            mimetype=mimetype,
            as_attachment=False,
            conditional=True
        )
        response.headers["Cache-Control"] = "private, max-age=300"
        return response
    except Exception as ex:
        print(f"ERROR FOTO PERFIL: {ex}")
        return error_response("No fue posible obtener la foto de perfil", 500)
