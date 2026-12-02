# Informe Técnico de Arquitectura, Retos de Investigación y Evidencias QR — EcoRuta

**Asignatura:** Desarrollo de Aplicaciones Móviles (Ciclo VIII — Grupo A — 2026-II)  
**Proyecto:** EcoRuta — Sistema móvil para la gestión y trazabilidad de rutas de recolección de residuos sólidos

---

## 1. Arquitectura General del Sistema

```
┌───────────────────────────┐        JWT + HTTPS/JSON        ┌────────────────────────────┐
│   App Android (Java)      │ ◄────────────────────────────► │   API REST Flask (Python)  │
│  Fragments → ViewModel    │                                │   Routes → Services        │
│  LiveData  → Repository   │                                │   → Repositories → MySQL   │
│  Room / WorkManager / FCM │                                │   FCM HTTP v1 / Uploads    │
└───────────────────────────┘                                └────────────────────────────┘
                                                                          ▲
┌───────────────────────────┐        JWT + Fetch + Polling 10s            │
│ Panel Web Supervisor (R5) │ ────────────────────────────────────────────┘
│ HTML / CSS / JS / Leaflet │
└───────────────────────────┘
```

### Flujo Offline y Sincronización Automática

```
[Operario registra Atención / Incidencia]
        │
        ├── ¿Hay conectividad estable? ──(Sí)──► Retrofit POST multipart/JSON (con client_operation_id)
        │                                                │
        │                                       [200/201] ─► Actualiza caché Room
        │
        └──(No / Error 5xx / Timeout)──► Room (OperacionPendienteEntity: PENDIENTE + rutaFotoLocal)
                                                 │
                                        WorkManager (NetworkType.CONNECTED)
                                                 │
                                        API verifica `operaciones_sincronizadas` (idempotencia)
                                                 │
                                        [Éxito] ─► Marca SINCRONIZADO + refresca UI vía LiveData
```

---

## 2. Sustento de Retos de Investigación (R1 – R5)

### Reto R1 — WorkManager e Idempotencia (`SyncPendientesWorker.java`)
- **Restricción:** Se configura `Constraints` con `NetworkType.CONNECTED` y `BackoffPolicy.EXPONENTIAL` (15 s) desde `SyncScheduler.programarSincronizacion(...)`.
- **Cola persistente:** Las operaciones sin red se guardan en Room (`operaciones_pendientes`) con un identificador único `UUID` (`operationId`).
- **Idempotencia en Backend:** Tanto `POST /api/ruta-puntos/<id>/atender` como `POST /api/ruta-puntos/<id>/incidencias` reciben `client_operation_id` y lo consultan en la tabla `operaciones_sincronizadas`. Si un reintento llega después de haberse procesado previamente, el backend responde HTTP `200` (`duplicado_evitado: true`) sin duplicar atenciones ni incidencias.
- **Manejo de errores:** Los errores de red (`IOException`) y `5xx` devuelven `Result.retry()`; las respuestas `200`/`201` o `409` marcan la operación como `SINCRONIZADO`.

### Reto R2 — Validación de Proximidad GPS (`AtenderPuntoFragment.java` + `utils/geo.py`)
- **Cliente Android:** Utiliza `FusedLocationProviderClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, ...)` y gestiona el permiso `ACCESS_FINE_LOCATION` en tiempo de ejecución (incluyendo el caso de denegación).
- **Cálculo de distancia:** `Location.distanceBetween(...)` (elipsoide WGS84) en `LocationUtils.java` calcula la distancia en metros respecto a las coordenadas del punto. Si la distancia supera `radio_validacion` (50 m por defecto), el botón **Confirmar Atención** permanece bloqueado.
- **Doble validación en Servidor:** El backend vuelve a validar la distancia mediante la fórmula de **Haversine** en `utils/geo.py` (`calcular_distancia_metros`) antes de persistir el cambio de estado, evitando manipulaciones desde clientes externos.

### Reto R3 — Evidencia Fotográfica Eficiente (`ImageUtils.java` + `upload_security.py`)
- **Captura/Selección:** Soporta cámara nativa mediante `FileProvider` (`TakePicture`) y selección desde galería (`GetContent`).
- **Compresión fuera del hilo principal:** `ImageUtils.comprimirYGuardarEvidencia(...)` corre en un `ExecutorService`, lee dimensiones con `inJustDecodeBounds`, corrige rotación EXIF (`ExifInterface`), escala proporcionalmente a máximo `1024 px` y comprime en JPEG (calidad 80) dentro de `filesDir/evidencias/` para no perder el archivo en modo offline.
- **Seguridad en Backend:** `utils/upload_security.py` valida extensión permitida (`.jpg`, `.jpeg`, `.png`, `.webp`), comprueba los **magic bytes** reales del binario y limita el tamaño máximo en Flask a **10 MB** (`MAX_CONTENT_LENGTH`).

### Reto R4 — Notificaciones Push FCM y Deep Link (`FCMService.java` + `MenuActivity.java`)
- **Backend (`firebase/fcm.py`):** Envía notificaciones mediante FCM HTTP v1 tras confirmar transacciones (eventos: `NUEVA_RUTA`, `INCIDENCIA_CRITICA`, `RUTA_FINALIZADA`, `OBSERVACION_FISCALIZADOR`) incluyendo en `data` las claves `tipo`, `id_ruta` e `id_incidencia`, y registrando auditoría en `notificaciones_log`.
- **Deep Link Android:** `FCMService` adjunta dichos extras al `PendingIntent` hacia `MenuActivity` (`launchMode="singleTop"`). Tanto en primer plano (`onNewIntent`) como al lanzar la app desde segundo plano (`MainActivity` → `MenuActivity`), `procesarDeepLink(intent)` navega directamente a `DetalleRutaFragment` cargando la ruta asociada.

### Reto R5 — Panel Web del Supervisor (`EcoRuta_Web/`)
- **Arquitectura desacoplada:** Implementado en HTML/CSS/JavaScript puro + **Leaflet / OpenStreetMap**. No accede directamente a MySQL; consume exclusivamente la API REST autenticada con JWT (`Authorization: Bearer <token>`).
- **Actualización dinámica sin recarga:** Implementa un ciclo de polling periódico cada 10 segundos (`setInterval`) con indicador visual de cuenta regresiva, botón para pausar/reanudar la sincronización y botón de actualización inmediata, refrescando KPIs, rutas, puntos en mapa, evidencias e historial sin recargar la página.

---

## 3. Datos de Demostración: Códigos QR y Coordenadas Geográficas

| # | Código QR | Nombre del Punto | Dirección | Latitud | Longitud | Radio |
|---|---|---|---|---|---|---|
| 1 | `QR_PUNTO_001` | Punto USAT - Puerta Principal | Av. San Josemaría Escrivá 855 | `-6.76340000` | `-79.86520000` | 50 m |
| 2 | `QR_PUNTO_002` | Punto USAT - Pabellón A | Campus USAT - Sector Norte | `-6.76300000` | `-79.86450000` | 50 m |
| 3 | `QR_PUNTO_003` | Punto USAT - Cafetería | Campus USAT - Zona Central | `-6.76280000` | `-79.86400000` | 50 m |
| 4 | `QR_PUNTO_004` | Punto USAT - Biblioteca | Campus USAT - Sector Sur | `-6.76320000` | `-79.86380000` | 50 m |
| 5 | `QR_PUNTO_005` | Urb. Villarreal - Parque 1 | Urb. Villarreal Mz. B | `-6.76100000` | `-79.86000000` | 50 m |
| 6 | `QR_PUNTO_006` | Urb. Villarreal - Parque 2 | Urb. Villarreal Mz. F | `-6.76050000` | `-79.85900000` | 50 m |
| 7 | `QR_PUNTO_007` | Urb. Villarreal - Av. Principal | Av. Progreso cdra. 4 | `-6.75900000` | `-79.85800000` | 50 m |
| 8 | `QR_PUNTO_008` | Urb. Villarreal - Mercado | Calle Los Jazmines 210 | `-6.75800000` | `-79.85700000` | 50 m |

> **Nota para pruebas en campo o emulador:** Para probar el caso "dentro del radio permitido", configure la ubicación simulada del emulador (Extended Controls → Location) exactamente en las coordenadas del punto a escanear (ej. `-6.7634, -79.8652` para `QR_PUNTO_001`). Para probar "fuera de radio", desplace las coordenadas > 100 m.
