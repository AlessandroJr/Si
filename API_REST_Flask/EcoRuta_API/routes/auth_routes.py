from flask import Blueprint, request
from flask_jwt_extended import jwt_required, get_jwt_identity
from services.auth_service import AuthService
from utils.response import success_response, error_response
from utils.rate_limit import login_rate_limiter

auth_bp = Blueprint("auth", __name__)


@auth_bp.route("/api/auth/login", methods=["POST"])
def login():
    ip_cliente = request.remote_addr or "desconocido"
    if not login_rate_limiter.permitir(ip_cliente):
        return error_response(
            "Demasiados intentos de inicio de sesión. Espere un minuto antes de reintentar.",
            429
        )

    datos = request.get_json(silent=True)
    if datos is None:
        return error_response("Debe enviar los datos en formato JSON", 400)

    correo = str(datos.get("correo") or datos.get("email") or "").strip()
    password = str(datos.get("password", ""))
    fcm_token = str(datos.get("fcm_token") or "").strip() or None

    if not correo or not password:
        return error_response("Correo y password son obligatorios", 400)

    service = AuthService()
    data, message, http_code = service.login(correo, password, fcm_token=fcm_token)

    if data is None:
        return error_response(message, http_code)

    login_rate_limiter.limpiar(ip_cliente)
    return success_response(data, message, http_code)


@auth_bp.route("/api/auth/fcm-token", methods=["POST"])
@jwt_required()
def registrar_fcm_token():
    usuario_id = int(get_jwt_identity())
    datos = request.get_json(silent=True) or {}
    fcm_token = str(datos.get("fcm_token", "")).strip()

    if not fcm_token:
        return error_response("El campo 'fcm_token' es obligatorio", 400)

    service = AuthService()
    data, message, code = service.actualizar_fcm_token(usuario_id, fcm_token)

    if data is None:
        return error_response(message, code)

    return success_response(data, message, code)


@auth_bp.route("/api/auth/logout", methods=["POST"])
@jwt_required()
def logout():
    usuario_id = int(get_jwt_identity())
    data, message, code = AuthService().cerrar_sesion(usuario_id)
    return success_response(data, message, code)
