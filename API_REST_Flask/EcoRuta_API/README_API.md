# 🚀 API REST EcoRuta (Python / Flask)

API REST transaccional que gestiona la autenticación JWT con control de acceso basado en roles (RBAC), rutas de recolección, validación geodésica de puntos limpios mediante la fórmula de Haversine, registro de incidencias con evidencia fotográfica y despacho de notificaciones push en tiempo real a través de Firebase Cloud Messaging (FCM HTTP v1).

---

## 📋 Requisitos Previos

- **Python:** 3.10 o superior (3.10.x / 3.11.x recomendados).
- **Gestor de paquetes:** `pip`.
- **Base de Datos:** MySQL Server 8.0+ en ejecución (puerto `3306`).

---

## ⚙️ Pasos de Instalación y Ejecución

### 1. Crear y Activar Entorno Virtual

En Windows (PowerShell):
```powershell
python -m venv venv
.\venv\Scripts\Activate.ps1
```

En Linux / macOS (Bash):
```bash
python3 -m venv venv
source venv/bin/activate
```

### 2. Instalar Dependencias

```bash
pip install -r requirements.txt
```

### 3. Configurar Variables de Entorno

Copie `.env.example` a `.env`:
```bash
cp .env.example .env
```

Configure las credenciales de su base de datos local MySQL en `.env`:
```env
DB_HOST=localhost
DB_PORT=3306
DB_USER=root
DB_PASSWORD=su_contraseña_aqui
DB_NAME=ecoruta_db
JWT_SECRET_KEY=ecoruta_secret_jwt_key_2026_super_secure
PORT=5000
DEBUG=True
```

### 4. Iniciar Servidor de Desarrollo

```bash
python app.py
```

La API quedará accesible en: `http://localhost:5000/api`
