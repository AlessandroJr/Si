from decimal import Decimal
import datetime
from flask.json.provider import DefaultJSONProvider


class CustomJSONProvider(DefaultJSONProvider):
    """
    Serializa tipos de Python que Gson/JSON no conoce por defecto:
      - Decimal  → float
      - datetime → string legible
      - date     → string legible
      - timedelta→ HH:mm:ss
    """
    ensure_ascii = False

    def default(self, obj):
        if isinstance(obj, Decimal):
            return float(obj)

        if isinstance(obj, datetime.datetime):
            return obj.strftime("%d-%m-%Y %H:%M:%S")

        if isinstance(obj, datetime.date):
            return obj.strftime("%d-%m-%Y")

        if isinstance(obj, datetime.timedelta):
            total_seconds = int(obj.total_seconds())
            horas    = total_seconds // 3600
            minutos  = (total_seconds % 3600) // 60
            segundos = total_seconds % 60
            return f"{horas:02d}:{minutos:02d}:{segundos:02d}"

        return super().default(obj)
