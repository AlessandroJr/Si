# EcoRuta — Sistema Móvil para la Gestión y Trazabilidad de Rutas de Recolección

Proyecto Final Integrador (RA3) — **Desarrollo de Aplicaciones Móviles · USAT · Ciclo VIII · Grupo A · 2026-II**

## Componentes del Proyecto

- **Aplicación móvil Android (`app/`):** Java, Material 3, ViewBinding, Navigation Component, MVVM (`Fragment → ViewModel → LiveData → Repository`), **Retrofit 2 + JWT**, **Room** (caché + cola offline), **WorkManager** (sincronización idempotente), **Google Maps + FusedLocationProviderClient**, **ZXing QR**, Cámara/Galería con compresión multipart y **Firebase Cloud Messaging (FCM)** con Deep Link.
- **API REST Backend (`EcoRuta_API/`):** Python + Flask (`Routes → Services → Repositories → MySQL`), autenticación JWT, validación Haversine en servidor, validación de magic bytes en subida de evidencias, rate limiting y FCM HTTP v1.
- **Panel Web Supervisor (`EcoRuta_Web/`):** Complemento web (Reto R5) en HTML/CSS/JS + Leaflet que consume la API REST con JWT y polling automático cada 10 segundos.
- **Documentación Técnica:** [`DOCS_RETOS_TECNICOS.md`](DOCS_RETOS_TECNICOS.md) y colección Postman en `EcoRuta_API/postman/EcoRuta_API.postman_collection.json`.

---

## Estructura del Repositorio

```text
EcoRuta/
├── app/                     # Aplicación Android nativa (Java + Room + WorkManager + Maps + QR + FCM)
├── EcoRuta_API/             # API REST Flask + MySQL + JWT + FCM
│   ├── firebase/            # Integración FCM HTTP v1
│   ├── postman/             # Colección Postman completa
│   ├── repositories/        # Consultas SQL parametrizadas
│   ├── routes/              # Controladores HTTP + validación JWT/Roles
│   ├── services/            # Reglas de negocio, transacciones e idempotencia
│   ├── scripts/             # create_demo_data.py
│   ├── sql/                 # ecoruta_db.sql
│   └── utils/               # geo.py, rate_limit.py, upload_security.py, response.py
├── EcoRuta_Web/             # Panel Web Supervisor con mapa y polling (Reto R5)
├── eer_diagram/             # Diagrama Entidad-Relación MySQL Workbench
├── DOCS_RETOS_TECNICOS.md   # Informe técnico de retos R1-R5 y códigos QR de prueba
└── README.md
```

---

## Credenciales de Prueba (Contraseña para todos: `EcoRuta#2026`)

| Rol | Correo | Funciones principales |
|---|---|---|
| **Supervisor** | `supervisor@ecoruta.com` | Consulta rutas/KPIs, asigna operario/vehículo, revisa incidencias y accede al Panel Web. |
| **Operario** | `operario@ecoruta.com` | Inicia/finaliza sus rutas, navega en mapa, escanea QR + GPS, adjunta fotos y trabaja offline. |
| **Fiscalizador** | `fiscalizador@ecoruta.com` | Audita rutas finalizadas, revisa evidencias, marca rutas como `Observada` y resuelve incidencias. |

---

## 1. Configuración y Ejecución del Backend (`EcoRuta_API`)

1. Abre PowerShell en `EcoRuta_API`:
   ```powershell
   cd .\EcoRuta_API
   .\venv\Scripts\Activate.ps1
   ```
   *(Si creas un entorno nuevo: `python -m venv venv`, actívalo y ejecuta `pip install -r requirements.txt`)*

2. Configura tus variables en `EcoRuta_API/.env`:
   ```dotenv
   MYSQL_HOST=localhost
   MYSQL_PORT=3306
   MYSQL_USER=root
   MYSQL_PASSWORD=tu_clave_mysql
   MYSQL_DATABASE=ecoruta_db
   JWT_SECRET_KEY=una-clave-secreta-larga-y-segura
   FLASK_DEBUG=false
   ```

3. Ejecuta el script SQL `EcoRuta_API/sql/ecoruta_db.sql` en MySQL Workbench y luego ejecuta el seed de usuarios y evidencia demo:
   ```powershell
   python -m scripts.create_demo_data
   ```

4. Inicia el servidor Flask:
   ```powershell
   python app.py
   ```
   El servidor quedará disponible en `http://127.0.0.1:5000` (o en la IP LAN del equipo para dispositivo físico).

5. *(Opcional FCM real en servidor)*: Coloca tu JSON de cuenta de servicio de Firebase en `EcoRuta_API/firebase/ecoruta-firebase-adminsdk.json` o define `FIREBASE_SERVICE_ACCOUNT_PATH` en `.env`.

---

## 2. Configuración y Ejecución de Android (`app/`)

1. Abre la carpeta raíz `EcoRuta/` en Android Studio.
2. En `local.properties` (archivo local no versionado), agrega tu API Key de Google Maps:
   ```properties
   MAPS_API_KEY=TU_GOOGLE_MAPS_API_KEY
   ```
3. *(Opcional FCM real en Android)*: Descarga `google-services.json` de tu proyecto Firebase para el paquete `com.example.ecoruta` y colócalo en `app/google-services.json` (toma `app/google-services.json.example` como referencia). El proyecto compila automáticamente con o sin ese archivo.
4. En la pantalla de **Inicio de Sesión**, verifica la URL de la API:
   - **Emulador Android:** `http://10.0.2.2:5000/api/`
   - **Dispositivo físico (misma red Wi-Fi):** `http://<IP_DE_TU_PC>:5000/api/`

---

## 3. Ejecución del Panel Web Supervisor (`EcoRuta_Web` — Reto R5)

Desde otra terminal, sirve la carpeta estática `EcoRuta_Web`:

```powershell
cd .\EcoRuta_Web
python -m http.server 8080
```

Abre `http://127.0.0.1:8080` en tu navegador e inicia sesión con `supervisor@ecoruta.com` / `EcoRuta#2026`. El panel consultará exclusivamente la API REST usando JWT y refrescará los datos automáticamente cada 10 segundos.

---

## Bibliotecas Externas Utilizadas

- **Retrofit 2 / OkHttp / Gson** (Apache 2.0): Consumo tipado de API REST e interceptación centralizada de JWT.
- **AndroidX Room & WorkManager** (Apache 2.0): Persistencia local SQLite, caché offline y sincronización diferida bajo restricción de red.
- **Google Play Services Maps & Location** (Google APIs Terms): Visualización geográfica de rutas y cálculo de proximidad GPS mediante `FusedLocationProviderClient`.
- **ZXing Android Embedded** (Apache 2.0): Lectura de códigos QR sin dependencia de descarga de modelos remotos.
- **Firebase Cloud Messaging BoM** (Apache 2.0): Recepción de notificaciones push y enrutamiento por Deep Link.
- **CircleImageView & AndroidX ExifInterface** (Apache 2.0): Componentes visuales y lectura de orientación EXIF para compresión de evidencias.
- **Leaflet** (BSD-2-Clause): Mapa interactivo OpenStreetMap en el Panel Web del Supervisor.
