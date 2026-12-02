class VehiculoRepository:
    def __init__(self, connection):
        self.connection = connection

    def listar_disponibles(self):
        cursor = self.connection.cursor()
        try:
            sql = """
                SELECT
                    id,
                    placa,
                    codigo_qr,
                    tipo,
                    capacidad,
                    estado
                FROM vehiculos
                WHERE estado = 'Operativo'
                ORDER BY placa ASC
            """
            cursor.execute(sql)
            return cursor.fetchall()
        finally:
            cursor.close()

    def listar_todos(self):
        cursor = self.connection.cursor()
        try:
            sql = """
                SELECT
                    id,
                    placa,
                    codigo_qr,
                    tipo,
                    capacidad,
                    estado
                FROM vehiculos
                ORDER BY placa ASC
            """
            cursor.execute(sql)
            return cursor.fetchall()
        finally:
            cursor.close()

    def buscar_por_id(self, vehiculo_id):
        cursor = self.connection.cursor()
        try:
            sql = """
                SELECT
                    id,
                    placa,
                    codigo_qr,
                    tipo,
                    capacidad,
                    estado
                FROM vehiculos
                WHERE id = %s
                LIMIT 1
            """
            cursor.execute(sql, (vehiculo_id,))
            return cursor.fetchone()
        finally:
            cursor.close()

    def buscar_por_placa(self, placa):
        cursor = self.connection.cursor()
        try:
            sql = """
                SELECT
                    id,
                    placa,
                    codigo_qr,
                    tipo,
                    capacidad,
                    estado
                FROM vehiculos
                WHERE placa = %s
                LIMIT 1
            """
            cursor.execute(sql, (placa,))
            return cursor.fetchone()
        finally:
            cursor.close()

    def crear(self, placa, tipo, capacidad, codigo_qr=None, estado="Operativo"):
        cursor = self.connection.cursor()
        try:
            sql = """
                INSERT INTO vehiculos (placa, codigo_qr, tipo, capacidad, estado)
                VALUES (%s, %s, %s, %s, %s)
            """
            cursor.execute(sql, (placa, codigo_qr, tipo, capacidad, estado))
            vehiculo_id = cursor.lastrowid
            return self.buscar_por_id(vehiculo_id)
        finally:
            cursor.close()

    def actualizar(self, vehiculo_id, placa, tipo, capacidad, estado="Operativo"):
        cursor = self.connection.cursor()
        try:
            sql = """
                UPDATE vehiculos
                SET placa = %s, tipo = %s, capacidad = %s, estado = %s
                WHERE id = %s
            """
            cursor.execute(sql, (placa, tipo, capacidad, estado, vehiculo_id))
            return cursor.rowcount
        finally:
            cursor.close()

    def eliminar(self, vehiculo_id):
        cursor = self.connection.cursor()
        try:
            cursor.execute("UPDATE rutas SET id_vehiculo = NULL WHERE id_vehiculo = %s", (vehiculo_id,))
            cursor.execute("DELETE FROM vehiculos WHERE id = %s", (vehiculo_id,))
            return cursor.rowcount
        finally:
            cursor.close()

