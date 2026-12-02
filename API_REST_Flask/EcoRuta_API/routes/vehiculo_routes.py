from flask import Blueprint, request
from flask_jwt_extended import jwt_required, get_jwt
from services.vehiculo_service import VehiculoService
from utils.response import success_response, error_response

vehiculo_bp = Blueprint("vehiculos", __name__)


@vehiculo_bp.route("/api/vehiculos", methods=["GET"])
@jwt_required()
def listar_vehiculos():
    claims = get_jwt()
    rol = str(claims.get("rol", "")).strip().capitalize()

    if rol not in ("Supervisor", "Administrador"):
        return error_response("Acceso denegado: se requiere rol Supervisor o Administrador", 403)

    todos = request.args.get("todos", "false").lower() in ("true", "1")
    if todos:
        data, message, code = VehiculoService().listar_todos()
    else:
        data, message, code = VehiculoService().listar_disponibles()
    return success_response(data, message, code)


@vehiculo_bp.route("/api/vehiculos", methods=["POST"])
@jwt_required()
def crear_vehiculo():
    claims = get_jwt()
    rol = str(claims.get("rol", "")).strip().capitalize()

    if rol not in ("Supervisor", "Administrador"):
        return error_response("Acceso denegado: se requiere rol Supervisor o Administrador para registrar nuevos vehículos", 403)

    datos = request.get_json(silent=True) or {}
    placa = datos.get("placa")
    tipo = datos.get("tipo")
    capacidad = datos.get("capacidad")
    codigo_qr = datos.get("codigo_qr")
    estado = datos.get("estado", "Operativo")

    data, message, code = VehiculoService().crear_vehiculo(
        placa=placa,
        tipo=tipo,
        capacidad=capacidad,
        codigo_qr=codigo_qr,
        estado=estado,
        rol=rol
    )

    if data is None:
        return error_response(message, code)

    return success_response(data, message, code)


@vehiculo_bp.route("/api/vehiculos/<int:vehiculo_id>", methods=["PUT", "PATCH"])
@jwt_required()
def actualizar_vehiculo(vehiculo_id):
    claims = get_jwt()
    rol = str(claims.get("rol", "")).strip().capitalize()

    if rol != "Administrador":
        return error_response("Acceso denegado: solo el Administrador puede modificar vehículos", 403)

    datos = request.get_json(silent=True) or {}
    placa = datos.get("placa")
    tipo = datos.get("tipo")
    capacidad = datos.get("capacidad")
    estado = datos.get("estado")

    data, message, code = VehiculoService().actualizar_vehiculo(
        vehiculo_id=vehiculo_id,
        placa=placa,
        tipo=tipo,
        capacidad=capacidad,
        estado=estado,
        rol=rol
    )

    if data is None:
        return error_response(message, code)

    return success_response(data, message, code)


@vehiculo_bp.route("/api/vehiculos/<int:vehiculo_id>", methods=["DELETE"])
@jwt_required()
def eliminar_vehiculo(vehiculo_id):
    claims = get_jwt()
    rol = str(claims.get("rol", "")).strip().capitalize()

    if rol != "Administrador":
        return error_response("Acceso denegado: solo el Administrador puede eliminar vehículos", 403)

    data, message, code = VehiculoService().eliminar_vehiculo(
        vehiculo_id=vehiculo_id,
        rol=rol
    )

    if data is None:
        return error_response(message, code)

    return success_response(data, message, code)

