import os
from flask import Flask, request, make_response
from flask_jwt_extended import JWTManager
from config import Config
from scripts.create_demo_data import asegurar_png_demo
from utils.json_provider import CustomJSONProvider
from utils.response import error_response

from routes.auth_routes import auth_bp
from routes.usuario_routes import usuario_bp
from routes.vehiculo_routes import vehiculo_bp
from routes.ruta_routes import ruta_bp
from routes.punto_routes import punto_bp
from routes.incidencia_routes import incidencia_bp
from routes.supervision_routes import supervision_bp


def create_app():
    app = Flask(__name__)
    app.config.from_object(Config)

    os.makedirs(Config.EVIDENCIA_DIR, exist_ok=True)
    asegurar_png_demo()
    app.json = CustomJSONProvider(app)

    jwt = JWTManager(app)

    # ── Manejo estandarizado de errores JWT ──────────────────────────────────
    @jwt.unauthorized_loader
    def jwt_faltante(err):
        return error_response("Token de autorización requerido", 401)

    @jwt.invalid_token_loader
    def jwt_invalido(err):
        return error_response("Token de autorización inválido", 401)

    @jwt.expired_token_loader
    def jwt_expirado(jwt_header, jwt_payload):
        return error_response("La sesión ha expirado. Vuelva a iniciar sesión.", 401)

    # ── CORS (Panel Web Supervisor - Reto R5) & Cabeceras de seguridad ──────
    @app.before_request
    def manejar_preflight_cors():
        if request.method == "OPTIONS":
            resp = make_response("", 204)
            resp.headers["Access-Control-Allow-Origin"] = Config.CORS_ORIGINS
            resp.headers["Access-Control-Allow-Headers"] = "Authorization, Content-Type"
            resp.headers["Access-Control-Allow-Methods"] = "GET, POST, PUT, PATCH, DELETE, OPTIONS"
            return resp

    @app.after_request
    def agregar_cabeceras_seguridad(response):
        response.headers["Access-Control-Allow-Origin"] = Config.CORS_ORIGINS
        response.headers["Access-Control-Allow-Headers"] = "Authorization, Content-Type"
        response.headers["Access-Control-Allow-Methods"] = "GET, POST, PUT, PATCH, DELETE, OPTIONS"
        response.headers["X-Content-Type-Options"] = "nosniff"
        response.headers["X-Frame-Options"] = "DENY"
        return response

    # ── Blueprints ───────────────────────────────────────────────────────────
    app.register_blueprint(auth_bp)
    app.register_blueprint(usuario_bp)
    app.register_blueprint(vehiculo_bp)
    app.register_blueprint(ruta_bp)
    app.register_blueprint(punto_bp)
    app.register_blueprint(incidencia_bp)
    app.register_blueprint(supervision_bp)

    @app.get("/")
    def inicio():
        return {
            "data": {
                "app": "EcoRuta API REST",
                "version": "1.1.0",
                "estado": "En línea"
            },
            "message": "API EcoRuta disponible",
            "status": True
        }, 200

    # ── Manejadores globales de errores (sin filtrar trazas internas) ───────
    @app.errorhandler(404)
    def no_encontrado(e):
        return error_response("Recurso o endpoint no encontrado", 404)

    @app.errorhandler(405)
    def metodo_no_permitido(e):
        print(f"[405 ERROR] Method={request.method} Path={request.path}")
        return error_response(f"Método HTTP {request.method} no permitido para {request.path}", 405)

    @app.errorhandler(413)
    def archivo_muy_grande(e):
        return error_response("El archivo excede el tamaño máximo permitido (10 MB)", 413)

    @app.errorhandler(Exception)
    def error_interno(e):
        return error_response("Error interno procesando la solicitud", 500)

    return app


app = create_app()

if __name__ == "__main__":
    app.run(
        host="0.0.0.0",
        port=Config.PORT,
        debug=Config.DEBUG
    )
