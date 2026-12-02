import os
from datetime import timedelta
from urllib.parse import urlparse, unquote
from dotenv import load_dotenv

load_dotenv()

BASE_DIR = os.path.dirname(os.path.abspath(__file__))


def _resolver_mysql_config():
    """
    Resuelve la configuración MySQL priorizando variables explícitas (locales o Railway)
    y aceptando tanto MYSQL_HOST/MYSQLHOST como MYSQL_URL / MYSQL_PRIVATE_URL.
    """
    url_raw = (
        os.getenv("MYSQL_URL")
        or os.getenv("MYSQL_PRIVATE_URL")
        or os.getenv("DATABASE_URL")
        or ""
    ).strip()
    parsed = urlparse(url_raw) if url_raw.startswith("mysql") else None

    host = (
        os.getenv("MYSQL_HOST")
        or os.getenv("MYSQLHOST")
        or (parsed.hostname if parsed and parsed.hostname else None)
        or "localhost"
    )
    port_raw = (
        os.getenv("MYSQL_PORT")
        or os.getenv("MYSQLPORT")
        or (str(parsed.port) if parsed and parsed.port else None)
        or "3306"
    )
    user = (
        os.getenv("MYSQL_USER")
        or os.getenv("MYSQLUSER")
        or (unquote(parsed.username) if parsed and parsed.username else None)
        or "root"
    )
    password = (
        os.getenv("MYSQL_PASSWORD")
        or os.getenv("MYSQLPASSWORD")
        or os.getenv("MYSQL_ROOT_PASSWORD")
        or (unquote(parsed.password) if parsed and parsed.password else None)
        or ""
    )
    database = (
        os.getenv("MYSQL_DATABASE")
        or os.getenv("MYSQLDATABASE")
        or (parsed.path.lstrip("/") if parsed and parsed.path else None)
        or "ecoruta_db"
    )
    return host, int(port_raw), user, password, database


_MYSQL_HOST, _MYSQL_PORT, _MYSQL_USER, _MYSQL_PASSWORD, _MYSQL_DATABASE = _resolver_mysql_config()


def _env_tolerante(nombre, default=""):
    val = os.getenv(nombre)
    if val is not None and str(val).strip() != "":
        return val
    objetivo = nombre.strip()
    for k, v in os.environ.items():
        if k.strip() == objetivo and v is not None and str(v).strip() != "":
            return v
    return default


class Config:
    MYSQL_HOST     = _MYSQL_HOST
    MYSQL_PORT     = _MYSQL_PORT
    MYSQL_USER     = _MYSQL_USER
    MYSQL_PASSWORD = _MYSQL_PASSWORD
    MYSQL_DATABASE = _MYSQL_DATABASE
    MYSQL_TIMEZONE = os.getenv("MYSQL_TIMEZONE", "-05:00")

    PORT           = int(os.getenv("PORT", "5000"))

    JWT_SECRET_KEY = os.getenv("JWT_SECRET_KEY", "ecoruta-clave-secreta-desarrollo-2026")
    JWT_ACCESS_TOKEN_EXPIRES = timedelta(hours=8)   # turno de trabajo completo

    # Límite máximo de carga de petición (10 MB) para prevenir DoS por subida de archivos
    MAX_CONTENT_LENGTH = 10 * 1024 * 1024

    # Modo debug deshabilitado por defecto en producción/evaluación
    DEBUG = os.getenv("FLASK_DEBUG", "false").lower() == "true"

    # Orígenes permitidos para el Panel Web del Supervisor (Reto R5)
    CORS_ORIGINS = os.getenv("CORS_ORIGINS", "*")

    EVIDENCIA_DIR = os.getenv(
        "EVIDENCIA_DIR",
        os.path.join(BASE_DIR, "uploads", "evidencias")
    )

    PROFILE_PHOTO_DIR = os.getenv(
        "PROFILE_PHOTO_DIR",
        os.path.join(BASE_DIR, "uploads", "perfiles")
    )

    FIREBASE_SERVICE_ACCOUNT_PATH = os.getenv(
        "FIREBASE_SERVICE_ACCOUNT_PATH",
        os.path.join(BASE_DIR, "firebase", "ecoruta-firebase-adminsdk.json")
    )
    FIREBASE_CREDENTIALS_JSON = _env_tolerante("FIREBASE_CREDENTIALS_JSON", "")
    FIREBASE_PROJECT_ID = _env_tolerante("FIREBASE_PROJECT_ID", "")
