import os
import mimetypes
from flask import Blueprint, request, send_file
from flask_jwt_extended import jwt_required, get_jwt_identity, get_jwt
from config import Config
from services.incidencia_service import IncidenciaService
from utils.response import success_response, error_response

incidencia_bp = Blueprint("incidencias", __name__)


@incidencia_bp.route("/api/ruta-puntos/<int:ruta_punto_id>/incidencias", methods=["POST", "GET"])
@jwt_required()
def registrar_incidencia(ruta_punto_id):
    claims = get_jwt()
    rol = str(claims.get("rol", "")).strip().capitalize()
    usuario_id = int(get_jwt_identity())

    if request.method == "GET":
        from database import get_connection
        conn = get_connection()
        try:
            cursor = conn.cursor()
            cursor.execute("""
                SELECT i.id, i.id_ruta_punto, i.usuario_id, i.tipo, i.descripcion, 
                       i.foto_evidencia, i.estado, i.fecha_registro, i.observacion_revision
                FROM incidencias i
                WHERE i.id_ruta_punto = %s
                ORDER BY i.id DESC
            """, (ruta_punto_id,))
            filas = cursor.fetchall()
            return success_response(filas or [], "Incidencias de la parada obtenidas correctamente", 200)
        finally:
            conn.close()

    if rol != "Operario":
        return error_response("Acceso denegado: se requiere rol Operario para registrar incidencias", 403)

    if request.is_json:
        datos = request.get_json(silent=True) or {}
        foto_file = None
    else:
        datos = request.form
        foto_file = request.files.get("foto") or request.files.get("evidencia")

    tipo = datos.get("tipo")
    descripcion = datos.get("descripcion")
    client_operation_id = datos.get("client_operation_id")

    data, message, code = IncidenciaService().registrar(
        ruta_punto_id=ruta_punto_id,
        usuario_id=usuario_id,
        tipo=tipo,
        descripcion=descripcion,
        foto_file=foto_file,
        client_operation_id=client_operation_id
    )

    if data is None:
        return error_response(message, code)
    return success_response(data, message, code)


@incidencia_bp.route("/api/incidencias/<int:incidencia_id>/estado", methods=["PUT", "POST", "PATCH"])
@jwt_required()
def actualizar_estado_incidencia(incidencia_id):
    claims = get_jwt()
    rol = str(claims.get("rol", "")).strip().capitalize()

    if rol not in ("Supervisor", "Fiscalizador", "Administrador"):
        return error_response("Acceso denegado: se requiere rol Supervisor, Fiscalizador o Administrador", 403)

    usuario_id = int(get_jwt_identity())
    datos = request.get_json(silent=True) or {}
    nuevo_estado = str(datos.get("estado", "")).strip()
    observacion = datos.get("observacion") or datos.get("observacion_revision")

    if not nuevo_estado:
        return error_response("Debe especificar el campo 'estado'", 400)

    data, message, code = IncidenciaService().actualizar_estado(
        incidencia_id=incidencia_id,
        nuevo_estado=nuevo_estado,
        observacion=observacion,
        usuario_id=usuario_id,
        rol=rol
    )

    if data is None:
        return error_response(message, code)
    return success_response(data, message, code)


@incidencia_bp.route("/api/incidencias/mias", methods=["GET"])
@jwt_required()
def listar_mis_incidencias():
    usuario_id = int(get_jwt_identity())
    data, message, code = IncidenciaService().listar_mis_incidencias(usuario_id)
    if data is None:
        return error_response(message, code)
    return success_response(data, message, code)


@incidencia_bp.route("/api/incidencias/<int:incidencia_id>", methods=["GET"])
@jwt_required()
def obtener_incidencia(incidencia_id):
    claims = get_jwt()
    rol = str(claims.get("rol", "")).strip().capitalize()
    usuario_id = int(get_jwt_identity())

    data, message, code = IncidenciaService().obtener(
        incidencia_id, rol_usuario=rol, usuario_id=usuario_id
    )
    if data is None:
        return error_response(message, code)
    return success_response(data, message, code)


# ── GET /api/evidencias/<filename> (Protegido con JWT y anti Path-Traversal) ─
@incidencia_bp.route("/api/evidencias/<path:filename>", methods=["GET"])
@jwt_required()
def obtener_archivo_evidencia(filename):
    nombre_seguro = os.path.basename(filename)
    if not nombre_seguro:
        return error_response("Nombre de archivo inválido", 400)

    ruta_base = os.path.realpath(Config.EVIDENCIA_DIR)
    ruta_archivo = os.path.realpath(os.path.join(ruta_base, nombre_seguro))

    if os.path.commonpath([ruta_base, ruta_archivo]) != ruta_base:
        return error_response("Ruta de archivo no válida", 400)

    if not os.path.isfile(ruta_archivo):
        return error_response("Archivo de evidencia no encontrado", 404)

    mimetype, _ = mimetypes.guess_type(ruta_archivo)
    if mimetype not in ("image/jpeg", "image/png", "image/webp"):
        mimetype = "application/octet-stream"

    return send_file(
        ruta_archivo,
        mimetype=mimetype,
        as_attachment=False,
        conditional=True
    )
