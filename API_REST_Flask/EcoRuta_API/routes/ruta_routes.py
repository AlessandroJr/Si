from flask import Blueprint, request
from flask_jwt_extended import jwt_required, get_jwt_identity, get_jwt
from services.ruta_service import RutaService
from utils.response import success_response, error_response

ruta_bp = Blueprint("rutas", __name__)


@ruta_bp.route("/api/rutas", methods=["GET"])
@jwt_required()
def listar_rutas():
    claims = get_jwt()
    usuario_id = int(get_jwt_identity())
    rol = str(claims.get("rol", "")).strip().capitalize()

    vigencia = request.args.get("vigencia")
    if not vigencia:
        if str(request.args.get("solo_vigentes", "")).lower() in ("true", "1", "yes"):
            vigencia = "vigentes"
        elif str(request.args.get("solo_pasadas", "")).lower() in ("true", "1", "yes"):
            vigencia = "pasadas"

    filtros = {
        "fecha":       request.args.get("fecha"),
        "estado":      request.args.get("estado"),
        "turno":       request.args.get("turno"),
        "id_operario": request.args.get("id_operario"),
        "vigencia":    vigencia
    }

    data, message, code = RutaService().listar(filtros, rol_usuario=rol, usuario_id=usuario_id)
    return success_response(data, message, code)


@ruta_bp.route("/api/rutas", methods=["POST"])
@jwt_required()
def crear_ruta():
    claims = get_jwt()
    rol = str(claims.get("rol", "")).strip().capitalize()
    if rol not in ("Supervisor", "Administrador"):
        return error_response("Acceso denegado: solo el Supervisor o Administrador pueden crear nuevas rutas", 403)

    usuario_id = int(get_jwt_identity())
    datos = request.get_json(silent=True) or {}

    codigo = datos.get("codigo")
    fecha = datos.get("fecha")
    turno = datos.get("turno")
    id_operario = datos.get("id_operario") or datos.get("operario_id")
    id_vehiculo = datos.get("id_vehiculo") or datos.get("vehiculo_id")
    puntos_ids = datos.get("puntos") or datos.get("puntos_ids") or []

    data, message, code = RutaService().crear_ruta(
        codigo=codigo,
        fecha=fecha,
        turno=turno,
        id_operario=id_operario,
        id_vehiculo=id_vehiculo,
        puntos_ids=puntos_ids,
        supervisor_id=usuario_id
    )
    if data is None:
        return error_response(message, code)
    return success_response(data, message, code)


@ruta_bp.route("/api/rutas/<int:ruta_id>", methods=["GET"])
@jwt_required()
def obtener_ruta(ruta_id):
    claims = get_jwt()
    usuario_id = int(get_jwt_identity())
    rol = str(claims.get("rol", "")).strip().capitalize()

    data, message, code = RutaService().obtener(ruta_id, rol_usuario=rol, usuario_id=usuario_id)
    if data is None:
        return error_response(message, code)
    return success_response(data, message, code)


@ruta_bp.route("/api/rutas/<int:ruta_id>", methods=["DELETE"])
@jwt_required()
def eliminar_ruta(ruta_id):
    claims = get_jwt()
    rol = str(claims.get("rol", "")).strip().capitalize()
    if rol not in ("Supervisor", "Administrador"):
        return error_response("Acceso denegado: se requiere rol Supervisor o Administrador", 403)

    data, message, code = RutaService().eliminar_ruta(ruta_id, rol_usuario=rol)
    if data is None:
        return error_response(message, code)
    return success_response(data, message, code)


@ruta_bp.route("/api/rutas/<int:ruta_id>/puntos", methods=["GET"])
@jwt_required()
def obtener_puntos_ruta(ruta_id):
    claims = get_jwt()
    usuario_id = int(get_jwt_identity())
    rol = str(claims.get("rol", "")).strip().capitalize()

    data, message, code = RutaService().obtener_puntos(ruta_id, rol_usuario=rol, usuario_id=usuario_id)
    if data is None:
        return error_response(message, code)
    return success_response(data, message, code)


@ruta_bp.route("/api/rutas/<int:ruta_id>/asignar", methods=["PUT", "POST", "PATCH"])
@jwt_required()
def asignar_ruta(ruta_id):
    claims = get_jwt()
    rol = str(claims.get("rol", "")).strip().capitalize()

    if rol not in ("Supervisor", "Administrador"):
        return error_response("Acceso denegado: solo el Supervisor o Administrador pueden asignar rutas", 403)

    supervisor_id = int(get_jwt_identity())
    datos = request.get_json(silent=True) or {}

    id_operario = datos.get("id_operario") or datos.get("operario_id")
    id_vehiculo = datos.get("id_vehiculo") or datos.get("vehiculo_id")

    data, message, code = RutaService().asignar(
        ruta_id=ruta_id,
        id_operario=id_operario,
        id_vehiculo=id_vehiculo,
        supervisor_id=supervisor_id
    )
    if data is None:
        return error_response(message, code)
    return success_response(data, message, code)


@ruta_bp.route("/api/rutas/<int:ruta_id>/iniciar", methods=["POST", "PUT"])
@jwt_required()
def iniciar_ruta(ruta_id):
    claims = get_jwt()
    rol = str(claims.get("rol", "")).strip().capitalize()

    if rol not in ("Operario", "Administrador"):
        return error_response("Acceso denegado: se requiere rol Operario para iniciar rutas", 403)

    usuario_id = int(get_jwt_identity())
    body = request.get_json(silent=True) or {}
    fecha_inicio = body.get("fecha_inicio") or request.form.get("fecha_inicio")
    data, message, code = RutaService().iniciar(ruta_id, usuario_id, rol, fecha_inicio=fecha_inicio)
    if data is None:
        return error_response(message, code)
    return success_response(data, message, code)


@ruta_bp.route("/api/rutas/<int:ruta_id>/finalizar", methods=["POST", "PUT"])
@jwt_required()
def finalizar_ruta(ruta_id):
    claims = get_jwt()
    rol = str(claims.get("rol", "")).strip().capitalize()

    if rol not in ("Operario", "Supervisor", "Administrador"):
        return error_response("Acceso denegado: se requiere rol Operario, Supervisor o Administrador para finalizar rutas", 403)

    usuario_id = int(get_jwt_identity())
    datos = request.get_json(silent=True) or {}
    motivo = datos.get("motivo") or datos.get("observacion") or datos.get("comentario")

    data, message, code = RutaService().finalizar(ruta_id, usuario_id, rol, motivo=motivo)
    if data is None:
        return error_response(message, code)
    return success_response(data, message, code)


@ruta_bp.route("/api/rutas/<int:ruta_id>/estado", methods=["PUT", "POST", "PATCH"])
@jwt_required()
def cambiar_estado_ruta(ruta_id):
    claims = get_jwt()
    rol = str(claims.get("rol", "")).strip().capitalize()
    usuario_id = int(get_jwt_identity())
    datos = request.get_json(silent=True) or {}

    nuevo_estado = str(datos.get("estado", "")).strip()
    comentario = datos.get("comentario") or datos.get("observacion")
    fecha = datos.get("fecha")
    turno = datos.get("turno")

    if not nuevo_estado:
        return error_response("Debe indicar el campo 'estado'", 400)

    data, message, code = RutaService().cambiar_estado(
        ruta_id=ruta_id,
        nuevo_estado=nuevo_estado,
        comentario=comentario,
        usuario_id=usuario_id,
        rol_usuario=rol,
        fecha=fecha,
        turno=turno
    )
    if data is None:
        return error_response(message, code)
    return success_response(data, message, code)


@ruta_bp.route("/api/rutas/<int:ruta_id>/incidencias", methods=["GET"])
@jwt_required()
def listar_incidencias_ruta(ruta_id):
    claims = get_jwt()
    usuario_id = int(get_jwt_identity())
    rol = str(claims.get("rol", "")).strip().capitalize()

    data, message, code = RutaService().obtener_incidencias(ruta_id, rol_usuario=rol, usuario_id=usuario_id)
    if data is None:
        return error_response(message, code)
    return success_response(data, message, code)


@ruta_bp.route("/api/rutas/<int:ruta_id>/historial", methods=["GET"])
@jwt_required()
def obtener_historial_ruta(ruta_id):
    claims = get_jwt()
    usuario_id = int(get_jwt_identity())
    rol = str(claims.get("rol", "")).strip().capitalize()

    data, message, code = RutaService().obtener_historial(ruta_id, rol_usuario=rol, usuario_id=usuario_id)
    if data is None:
        return error_response(message, code)
    return success_response(data, message, code)


@ruta_bp.route("/api/rutas/<int:ruta_id>/tracking", methods=["GET"])
@jwt_required()
def obtener_tracking_ruta(ruta_id):
    claims = get_jwt()
    usuario_id = int(get_jwt_identity())
    rol = str(claims.get("rol", "")).strip().capitalize()

    data, message, code = RutaService().obtener_tracking(ruta_id, rol_usuario=rol, usuario_id=usuario_id)
    if data is None:
        return error_response(message, code)
    return success_response(data, message, code)


@ruta_bp.route("/api/rutas/<int:ruta_id>/posicion", methods=["POST", "PUT"])
@jwt_required()
def actualizar_posicion_operario(ruta_id):
    claims = get_jwt()
    usuario_id = int(get_jwt_identity())
    rol = str(claims.get("rol", "")).strip().capitalize()

    body = request.get_json(silent=True) or {}
    latitud = body.get("latitud")
    longitud = body.get("longitud")
    rumbo = body.get("rumbo")
    velocidad = body.get("velocidad_kmh") or body.get("velocidad")

    if latitud is None or longitud is None:
        return error_response("Los campos 'latitud' y 'longitud' son requeridos", 400)

    try:
        lat_f = float(latitud)
        lon_f = float(longitud)
    except (ValueError, TypeError):
        return error_response("Coordenadas inválidas: latitud y longitud deben ser numéricas", 400)

    data, message, code = RutaService().actualizar_posicion(
        ruta_id, lat_f, lon_f, usuario_id, rol, rumbo=rumbo, velocidad=velocidad
    )
    if data is None:
        return error_response(message, code)
    return success_response(data, message, code)
