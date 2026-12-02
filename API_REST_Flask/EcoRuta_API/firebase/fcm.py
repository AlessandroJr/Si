import json
import os
import datetime
from config import Config
from database import get_connection
from repositories.notificacion_repository import NotificacionRepository

try:
    import requests
    from google.auth.transport.requests import Request
    from google.oauth2 import service_account
    HAS_FCM_DEPS = True
except ImportError:
    HAS_FCM_DEPS = False

#valida los puntos que no se pueda repetir los puntos en el android iuhohi

def _cargar_credenciales_fcm(scopes):
    """Carga credenciales Firebase desde FIREBASE_CREDENTIALS_JSON o archivo local."""
    raw_json = (Config.FIREBASE_CREDENTIALS_JSON or "").strip()
    if raw_json:
        info = json.loads(raw_json)
        credentials = service_account.Credentials.from_service_account_info(info, scopes=scopes)
        project_id = Config.FIREBASE_PROJECT_ID or info.get("project_id", "")
        return credentials, project_id

    service_account_path = Config.FIREBASE_SERVICE_ACCOUNT_PATH
    if not os.path.isfile(service_account_path):
        # Auto-detectar cualquier archivo *firebase-adminsdk*.json dentro de EcoRuta_API/firebase/
        fb_dir = os.path.dirname(os.path.abspath(__file__))
        if os.path.isdir(fb_dir):
            for fname in os.listdir(fb_dir):
                if fname.endswith(".json") and "firebase" in fname.lower():
                    service_account_path = os.path.join(fb_dir, fname)
                    break

    if os.path.isfile(service_account_path):
        credentials = service_account.Credentials.from_service_account_file(
            service_account_path, scopes=scopes
        )
        project_id = Config.FIREBASE_PROJECT_ID
        if not project_id:
            with open(service_account_path, "r", encoding="utf-8") as f:
                project_id = json.load(f).get("project_id", "")
        return credentials, project_id

    return None, ""


def enviar_notificacion_fcm(device_token, title, body, data_extra=None):
    """
    Envía una notificación push mediante Firebase Cloud Messaging HTTP v1,
    siguiendo exactamente el patrón de CampusGO (Sesión 23).
    Incluye payload 'data' para Deep Link desde Android (Reto R4).
    """
    if not device_token:
        return "SIN_TOKEN_FCM"

    if not HAS_FCM_DEPS:
        return "REGISTRADA_SIN_CREDENCIALES_FCM"

    try:
        scopes = ["https://www.googleapis.com/auth/cloud-platform"]
        credentials, project_id = _cargar_credenciales_fcm(scopes)
        if credentials is None:
            # En entorno sin credenciales Firebase, registra trazabilidad sin abortar
            # la transacción de negocio (Regla Sesión 23).
            return "REGISTRADA_SIN_CREDENCIALES_FCM"

        credentials.refresh(Request())
        access_token = credentials.token

        if not project_id:
            return "ERROR_PROJECT_ID_FALTANTE"

        fcm_url = f"https://fcm.googleapis.com/v1/projects/{project_id}/messages:send"
        headers = {
            "Authorization": f"Bearer {access_token}",
            "Content-Type": "application/json; UTF-8",
        }

        payload_data = {"timestamp": datetime.datetime.utcnow().strftime("%Y-%m-%d %H:%M:%S")}
        if data_extra:
            for k, v in data_extra.items():
                if v is not None:
                    payload_data[str(k)] = str(v)

        message = {
            "message": {
                "token": device_token,
                "notification": {
                    "title": title,
                    "body": body,
                },
                "data": payload_data,
                "android": {
                    "priority": "HIGH",
                    "notification": {
                        "channel_id": "ecoruta_notificaciones",
                        "sound": "default",
                    },
                },
            }
        }

        response = requests.post(fcm_url, headers=headers, data=json.dumps(message), timeout=8)
        return f"HTTP_{response.status_code}: {response.text[:250]}"
    except Exception as ex:
        return f"ERROR_FCM: {str(ex)[:200]}"


def notificar_usuario(usuario_id, id_ruta, tipo, title, body, data_extra=None):
    """Notifica a un usuario específico fuera de la transacción principal."""
    connection = get_connection()
    try:
        repo = NotificacionRepository(connection)
        usuario = repo.obtener_token_usuario(usuario_id)
        if usuario and usuario.get("fcm_token"):
            resultado = enviar_notificacion_fcm(usuario["fcm_token"], title, body, data_extra)
        else:
            resultado = "USUARIO_SIN_FCM_TOKEN"

        print(f"[FCM] {tipo} -> usuario_id={usuario_id}: {resultado}")
        repo.registrar_log(usuario_id, id_ruta, tipo, f"{title}: {body}", resultado)
        connection.commit()
    except Exception as ex:
        print(f"[FCM] Error notificando usuario {usuario_id}: {ex}")
    finally:
        connection.close()


def notificar_rol(rol, id_ruta, tipo, title, body, data_extra=None, exclude_usuario_id=None):
    """Notifica a todos los usuarios activos con el rol indicado (excluyendo opcionalmente al actor)."""
    connection = get_connection()
    try:
        repo = NotificacionRepository(connection)
        destinatarios = repo.obtener_tokens_por_rol(rol)
        for dest in destinatarios:
            if exclude_usuario_id is not None and str(dest["id"]) == str(exclude_usuario_id):
                continue
            token = dest.get("fcm_token")
            if token:
                resultado = enviar_notificacion_fcm(token, title, body, data_extra)
            else:
                resultado = "USUARIO_SIN_FCM_TOKEN"
            print(f"[FCM] {tipo} -> rol={rol} usuario_id={dest['id']}: {resultado}")
            repo.registrar_log(dest["id"], id_ruta, tipo, f"{title}: {body}", resultado)
        connection.commit()
    except Exception as ex:
        print(f"[FCM] Error notificando rol {rol}: {ex}")
    finally:
        connection.close()
