import json


class OperacionRepository:
    def __init__(self, connection):
        self.connection = connection

    def buscar_por_id(self, id_operacion):
        cursor = self.connection.cursor()
        try:
            sql = """
                SELECT id_operacion, tipo_operacion, id_recurso, respuesta_json, fecha_registro
                FROM operaciones_sincronizadas
                WHERE id_operacion = %s
                LIMIT 1
            """
            cursor.execute(sql, (id_operacion,))
            row = cursor.fetchone()
            if row and row.get("respuesta_json"):
                try:
                    row["respuesta"] = json.loads(row["respuesta_json"])
                except Exception:
                    row["respuesta"] = None
            return row
        finally:
            cursor.close()

    def registrar(self, id_operacion, tipo_operacion, id_recurso, respuesta_dict):
        cursor = self.connection.cursor()
        try:
            sql = """
                INSERT IGNORE INTO operaciones_sincronizadas (
                    id_operacion, tipo_operacion, id_recurso, respuesta_json
                ) VALUES (%s, %s, %s, %s)
            """
            cursor.execute(sql, (
                id_operacion,
                tipo_operacion,
                id_recurso,
                json.dumps(respuesta_dict, ensure_ascii=False)
            ))
        finally:
            cursor.close()
