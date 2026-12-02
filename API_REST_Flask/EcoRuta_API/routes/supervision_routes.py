from flask import Blueprint, request
from flask_jwt_extended import jwt_required, get_jwt
from services.supervision_service import SupervisionService
from utils.response import success_response, error_response

supervision_bp = Blueprint("supervision", __name__)


# ── GET /api/supervision/resumen ───────────────────────────────────────────
@supervision_bp.route("/api/supervision/resumen", methods=["GET"])
@jwt_required()
def obtener_resumen_supervision():
    claims = get_jwt()
    rol = str(claims.get("rol", "")).strip().capitalize()

    if rol not in ("Supervisor", "Fiscalizador", "Administrador"):
        return error_response("Acceso denegado: se requiere rol Supervisor, Fiscalizador o Administrador", 403)

    fecha = request.args.get("fecha")
    data, message, code = SupervisionService().obtener_resumen(fecha)
    return success_response(data, message, code)


@supervision_bp.route("/api/supervision/rutas-activas", methods=["GET"])
@jwt_required()
def obtener_rutas_activas():
    claims = get_jwt()
    rol = str(claims.get("rol", "")).strip().capitalize()

    if rol not in ("Supervisor", "Fiscalizador", "Administrador"):
        return error_response("Acceso denegado: se requiere rol Supervisor, Fiscalizador o Administrador", 403)

    data, message, code = SupervisionService().obtener_rutas_activas()
    return success_response(data, message, code)


@supervision_bp.route("/api/supervision/incidencias-recientes", methods=["GET"])
@jwt_required()
def obtener_incidencias_recientes():
    claims = get_jwt()
    rol = str(claims.get("rol", "")).strip().capitalize()

    if rol not in ("Supervisor", "Fiscalizador", "Administrador"):
        return error_response("Acceso denegado: se requiere rol Supervisor, Fiscalizador o Administrador", 403)

    data, message, code = SupervisionService().obtener_incidencias_recientes()
    return success_response(data, message, code)
