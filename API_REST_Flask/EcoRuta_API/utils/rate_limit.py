import time
from collections import defaultdict, deque
from threading import Lock


class LoginRateLimiter:
    """
    Limitador de tasa en memoria por dirección IP (ventana deslizante)
    para mitigar ataques de fuerza bruta sobre el endpoint de autenticación.
    """

    def __init__(self, max_intentos=15, ventana_segundos=60):
        self.max_intentos = max_intentos
        self.ventana_segundos = ventana_segundos
        self._registros = defaultdict(deque)
        self._lock = Lock()

    def permitir(self, clave_cliente):
        ahora = time.monotonic()
        limite = ahora - self.ventana_segundos
        with self._lock:
            cola = self._registros[clave_cliente]
            while cola and cola[0] < limite:
                cola.popleft()
            if len(cola) >= self.max_intentos:
                return False
            cola.append(ahora)
            return True

    def limpiar(self, clave_cliente):
        with self._lock:
            self._registros.pop(clave_cliente, None)


login_rate_limiter = LoginRateLimiter(max_intentos=15, ventana_segundos=60)
