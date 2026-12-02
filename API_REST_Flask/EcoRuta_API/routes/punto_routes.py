from flask import Blueprint, request
from flask_jwt_extended import jwt_required, get_jwt_identity, get_jwt
from services.punto_service import PuntoService
from utils.response import success_response, error_response

punto_bp = Blueprint("puntos", __name__)


# ── GET /api/puntos ─────────────────────────────────────────────────────────
@punto_bp.route("/api/puntos", methods=["GET"])
@jwt_required()
def listar_puntos():
    data, message, code = PuntoService().listar_activos()
    return success_response(data, message, code)


# ── POST /api/puntos ────────────────────────────────────────────────────────
@punto_bp.route("/api/puntos", methods=["POST"])
@jwt_required()
def crear_punto():
    claims = get_jwt()
    rol = str(claims.get("rol", "")).strip().capitalize()

    if rol not in ("Supervisor", "Administrador"):
        return error_response("Acceso denegado: se requiere rol Supervisor o Administrador para registrar nuevos puntos de recolección", 403)

    datos = request.get_json(silent=True) or {}
    codigo_qr = datos.get("codigo_qr")
    nombre = datos.get("nombre")
    direccion = datos.get("direccion")
    latitud = datos.get("latitud")
    longitud = datos.get("longitud")
    radio_validacion = datos.get("radio_validacion", 50)

    data, message, code = PuntoService().crear_punto(
        codigo_qr=codigo_qr,
        nombre=nombre,
        direccion=direccion,
        latitud=latitud,
        longitud=longitud,
        radio_validacion=radio_validacion,
        rol=rol
    )

    if data is None:
        return error_response(message, code)

    return success_response(data, message, code)


# ── PUT /api/puntos/<int:punto_id> ──────────────────────────────────────────
@punto_bp.route("/api/puntos/<int:punto_id>", methods=["PUT", "PATCH"])
@jwt_required()
def actualizar_punto(punto_id):
    claims = get_jwt()
    rol = str(claims.get("rol", "")).strip().capitalize()

    if rol != "Administrador":
        return error_response("Acceso denegado: solo el Administrador puede modificar puntos de recolección", 403)

    datos = request.get_json(silent=True) or {}
    nombre = datos.get("nombre")
    direccion = datos.get("direccion")
    latitud = datos.get("latitud")
    longitud = datos.get("longitud")
    radio_validacion = datos.get("radio_validacion", 50)
    estado = datos.get("estado", 1)

    data, message, code = PuntoService().actualizar_punto(
        punto_id=punto_id,
        nombre=nombre,
        direccion=direccion,
        latitud=latitud,
        longitud=longitud,
        radio_validacion=radio_validacion,
        estado=estado,
        rol=rol
    )

    if data is None:
        return error_response(message, code)

    return success_response(data, message, code)


# ── DELETE /api/puntos/<int:punto_id> ───────────────────────────────────────
@punto_bp.route("/api/puntos/<int:punto_id>", methods=["DELETE"])
@jwt_required()
def eliminar_punto(punto_id):
    claims = get_jwt()
    rol = str(claims.get("rol", "")).strip().capitalize()

    if rol != "Administrador":
        return error_response("Acceso denegado: solo el Administrador puede eliminar puntos de recolección", 403)

    data, message, code = PuntoService().eliminar_punto(
        punto_id=punto_id,
        rol=rol
    )

    if data is None:
        return error_response(message, code)

    return success_response(data, message, code)


# ── GET /api/puntos/<codigo_qr> ─────────────────────────────────────────────
@punto_bp.route("/api/puntos/<string:codigo_qr>", methods=["GET"])
@jwt_required()
def obtener_punto_por_qr(codigo_qr):
    data, message, code = PuntoService().buscar_por_qr(codigo_qr)
    if data is None:
        return error_response(message, code)
    return success_response(data, message, code)


# ── GET /api/puntos/<codigo_qr>/qr-imagen ──────────────────────────────────
@punto_bp.route("/api/puntos/<string:codigo_qr>/qr-imagen", methods=["GET"])
def obtener_qr_imagen(codigo_qr):
    import os
    from flask import send_file
    codigo = str(codigo_qr).strip().upper()
    base_dir = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    ruta_img = os.path.join(base_dir, "static", "qr_codes", f"{codigo}.png")

    if not os.path.exists(ruta_img):
        data, _, _ = PuntoService().buscar_por_qr(codigo)
        if data:
            try:
                from utils.qr_generator import generar_tarjeta_qr
                generar_tarjeta_qr(
                    codigo_qr=codigo,
                    nombre=data.get("nombre"),
                    direccion=data.get("direccion"),
                    latitud=data.get("latitud"),
                    longitud=data.get("longitud")
                )
            except Exception as e:
                print(f"[WARN] Error creando imagen QR al vuelo para {codigo}: {e}")

    if os.path.exists(ruta_img):
        return send_file(ruta_img, mimetype="image/png")

    # Si se encuentra en demo_qr local
    ruta_local = os.path.join(r"D:\EcoRuta\demo_qr", f"{codigo}.png")
    if os.path.exists(ruta_local):
        return send_file(ruta_local, mimetype="image/png")

    return error_response("Imagen de código QR no disponible", 404)


# ── POST /api/ruta-puntos/<ruta_punto_id>/atender ───────────────────────────
# Acepta application/json o multipart/form-data (con foto de evidencia opcional)
@punto_bp.route("/api/ruta-puntos/<int:ruta_punto_id>/atender", methods=["POST", "PUT"])
@jwt_required()
def atender_punto(ruta_punto_id):
    claims = get_jwt()
    rol = str(claims.get("rol", "")).strip().capitalize()

    if rol != "Operario":
        return error_response("Acceso denegado: se requiere rol Operario para confirmar atención de puntos", 403)

    usuario_id = int(get_jwt_identity())

    if request.is_json:
        datos = request.get_json(silent=True) or {}
        foto_file = None
    else:
        datos = request.form
        foto_file = request.files.get("foto") or request.files.get("evidencia")

    codigo_qr = datos.get("codigo_qr")
    lat_registro = datos.get("lat_registro") or datos.get("latitud")
    lon_registro = datos.get("lon_registro") or datos.get("longitud")
    observacion = datos.get("observacion")
    client_operation_id = datos.get("client_operation_id")

    data, message, code = PuntoService().atender_punto(
        ruta_punto_id=ruta_punto_id,
        codigo_qr=codigo_qr,
        lat_registro=lat_registro,
        lon_registro=lon_registro,
        observacion=observacion,
        usuario_id=usuario_id,
        foto_file=foto_file,
        client_operation_id=client_operation_id
    )

    if data is None:
        return error_response(message, code)

    return success_response(data, message, code)
