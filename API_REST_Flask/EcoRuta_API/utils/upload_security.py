import os
import uuid
from config import Config

EXTENSIONES_PERMITIDAS = {".jpg", ".jpeg", ".png", ".webp"}


def _es_imagen_valida_por_firma(stream, extension):
    """
    Verifica los magic bytes reales del archivo subido para evitar cargas
    maliciosas camufladas bajo una extensión de imagen (CWE-434).
    """
    pos = stream.tell()
    cabecera = stream.read(16)
    stream.seek(pos)

    if not cabecera:
        return False

    if extension in (".jpg", ".jpeg"):
        return cabecera.startswith(b"\xff\xd8\xff")
    if extension == ".png":
        return cabecera.startswith(b"\x89PNG\r\n\x1a\n")
    if extension == ".webp":
        return len(cabecera) >= 12 and cabecera[:4] == b"RIFF" and cabecera[8:12] == b"WEBP"

    return False


def guardar_imagen_evidencia(archivo, prefijo="evidencia"):
    """
    Valida extensión, firma binaria (magic bytes) y guarda de forma segura
    en Config.EVIDENCIA_DIR con nombre UUID impredecible.
    Retorna (nombre_archivo_relativo, mensaje_error).
    """
    if archivo is None or not getattr(archivo, "filename", ""):
        return None, None

    extension = os.path.splitext(archivo.filename)[1].lower()
    if extension not in EXTENSIONES_PERMITIDAS:
        return None, f"Formato de imagen no permitido. Válidos: {sorted(EXTENSIONES_PERMITIDAS)}"

    if not _es_imagen_valida_por_firma(archivo.stream, extension):
        return None, "El archivo no corresponde a una imagen válida (cabecera corrupta o inválida)"

    os.makedirs(Config.EVIDENCIA_DIR, exist_ok=True)
    nombre_seguro = f"{prefijo}_{uuid.uuid4().hex[:12]}{extension}"
    ruta_disco = os.path.join(Config.EVIDENCIA_DIR, nombre_seguro)
    archivo.save(ruta_disco)

    return f"uploads/evidencias/{nombre_seguro}", None
