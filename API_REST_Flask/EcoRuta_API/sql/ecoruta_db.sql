-- ==============================================================================
-- PROYECTO: EcoRuta - Sistema móvil para la gestión de rutas de recolección
-- CURSO: Desarrollo de Aplicaciones Móviles | USAT 2026-II
-- ==============================================================================

-- 1. CREACIÓN Y USO DE LA BASE DE DATOS
CREATE DATABASE IF NOT EXISTS ecoruta_db
CHARACTER SET utf8mb4
COLLATE utf8mb4_unicode_ci;

USE ecoruta_db;

-- ==============================================================================
-- 2. CREACIÓN DE TABLAS MAESTRAS (Sin claves foráneas dependientes)
-- ==============================================================================

-- Tabla de Usuarios (Módulo 1: Autenticación, sesión y control por rol)
CREATE TABLE usuarios (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    nombre         VARCHAR(100) NOT NULL,
    correo         VARCHAR(100) NOT NULL UNIQUE,
    password_hash  VARCHAR(255) NOT NULL,
    rol            ENUM('Supervisor', 'Operario', 'Fiscalizador', 'Administrador') NOT NULL,
    fcm_token      VARCHAR(255) DEFAULT NULL COMMENT 'Token de Firebase Cloud Messaging',
    foto           VARCHAR(100) DEFAULT 'default.png',
    estado         BOOLEAN DEFAULT TRUE,
    fecha_creacion TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Tabla de Vehículos (Asignación de rutas)
CREATE TABLE vehiculos (
    id        INT AUTO_INCREMENT PRIMARY KEY,
    placa     VARCHAR(10) NOT NULL UNIQUE,
    codigo_qr VARCHAR(100) DEFAULT NULL,
    tipo      VARCHAR(50) NOT NULL COMMENT 'Ej: Compactador, Baranda',
    capacidad DECIMAL(10,2) NOT NULL COMMENT 'Capacidad en Toneladas o Metros cúbicos',
    estado    ENUM('Operativo', 'Mantenimiento', 'Inoperativo') DEFAULT 'Operativo'
);

-- Tabla de Puntos de Recolección (Módulos 3 y 7: QR, Validación Geográfica)
CREATE TABLE puntos_recoleccion (
    id               INT AUTO_INCREMENT PRIMARY KEY,
    codigo_qr        VARCHAR(100) NOT NULL UNIQUE COMMENT 'Debe coincidir con el QR impreso/mostrado en demo',
    nombre           VARCHAR(100) NOT NULL COMMENT 'Ej: Contenedor Parque Principal',
    direccion        VARCHAR(200) NOT NULL,
    latitud          DECIMAL(10,8) NOT NULL,
    longitud         DECIMAL(11,8) NOT NULL,
    radio_validacion INT DEFAULT 50 COMMENT 'Distancia en metros permitida para confirmar atención (Referencia 50m)',
    estado           BOOLEAN DEFAULT TRUE
);

-- ==============================================================================
-- 3. CREACIÓN DE TABLAS TRANSACCIONALES (Con claves foráneas)
-- ==============================================================================

-- Tabla de Rutas (Módulo 2: Gestión y consulta de rutas)
CREATE TABLE rutas (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    codigo         VARCHAR(20) NOT NULL UNIQUE COMMENT 'Ej: RUT-USAT-01',
    fecha          DATE NOT NULL,
    turno          ENUM('Mañana', 'Tarde', 'Noche') NOT NULL,
    id_operario    INT DEFAULT NULL,
    id_vehiculo    INT DEFAULT NULL,
    estado         ENUM('Programada', 'En curso', 'Finalizada', 'Observada') DEFAULT 'Programada',
    hora_inicio    DATETIME DEFAULT NULL,
    hora_fin       DATETIME DEFAULT NULL,
    fecha_creacion TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_ruta_operario FOREIGN KEY (id_operario) REFERENCES usuarios(id),
    CONSTRAINT fk_ruta_vehiculo FOREIGN KEY (id_vehiculo) REFERENCES vehiculos(id)
);

-- Tabla Detalle: Puntos por Ruta (Módulo 3: Ejecución de ruta y atención)
CREATE TABLE ruta_puntos (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    id_ruta        INT NOT NULL,
    id_punto       INT NOT NULL,
    orden          INT NOT NULL COMMENT 'Secuencia lógica de visita',
    estado         ENUM('Pendiente', 'Atendido', 'Con Incidencia') DEFAULT 'Pendiente',
    fecha_atencion DATETIME DEFAULT NULL COMMENT 'Hora exacta de confirmación QR',
    lat_registro   DECIMAL(10,8) DEFAULT NULL COMMENT 'Coordenada capturada al escanear',
    lon_registro   DECIMAL(11,8) DEFAULT NULL COMMENT 'Coordenada capturada al escanear',
    observacion    TEXT DEFAULT NULL,
    CONSTRAINT fk_rutapunto_ruta FOREIGN KEY (id_ruta) REFERENCES rutas(id) ON DELETE CASCADE,
    CONSTRAINT fk_rutapunto_punto FOREIGN KEY (id_punto) REFERENCES puntos_recoleccion(id)
);

-- Tabla de Incidencias (Módulo 4: Incidencias y evidencia fotográfica)
CREATE TABLE incidencias (
    id                   INT AUTO_INCREMENT PRIMARY KEY,
    id_ruta_punto        INT NOT NULL,
    id_usuario           INT NOT NULL COMMENT 'Quién reporta',
    tipo                 ENUM('Acceso bloqueado', 'Contenedor dañado', 'Vehículo', 'Otro') NOT NULL,
    descripcion          TEXT NOT NULL,
    estado               ENUM('Registrada', 'Revisada', 'Resuelta') DEFAULT 'Registrada',
    observacion_revision TEXT DEFAULT NULL COMMENT 'Nota del Supervisor/Fiscalizador al revisar/resolver',
    fecha_registro       DATETIME DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_incidencia_rutapunto FOREIGN KEY (id_ruta_punto) REFERENCES ruta_puntos(id) ON DELETE CASCADE,
    CONSTRAINT fk_incidencia_usuario FOREIGN KEY (id_usuario) REFERENCES usuarios(id)
);

-- Tabla de Evidencias Fotográficas (Módulo 4: Evidencias de atenciones e incidencias)
CREATE TABLE evidencias (
    id              INT AUTO_INCREMENT PRIMARY KEY,
    id_ruta_punto   INT DEFAULT NULL,
    id_incidencia   INT DEFAULT NULL,
    tipo_referencia ENUM('Atencion', 'Incidencia') NOT NULL,
    ruta_archivo    VARCHAR(255) NOT NULL COMMENT 'URL o path de la foto subida por multipart/form-data',
    fecha_registro  TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_evidencia_rutapunto FOREIGN KEY (id_ruta_punto) REFERENCES ruta_puntos(id) ON DELETE CASCADE,
    CONSTRAINT fk_evidencia_incidencia FOREIGN KEY (id_incidencia) REFERENCES incidencias(id) ON DELETE CASCADE
);

-- Tabla Historial de Ruta (Módulo 8: Notificaciones y supervisión)
CREATE TABLE historial_ruta (
    id              INT AUTO_INCREMENT PRIMARY KEY,
    id_ruta         INT NOT NULL,
    id_usuario      INT NOT NULL COMMENT 'Quién hizo el cambio (Supervisor, Operario, Fiscalizador)',
    estado_anterior VARCHAR(50) DEFAULT NULL,
    estado_nuevo    VARCHAR(50) NOT NULL,
    comentario      TEXT DEFAULT NULL,
    fecha_registro  TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_historial_ruta FOREIGN KEY (id_ruta) REFERENCES rutas(id) ON DELETE CASCADE,
    CONSTRAINT fk_historial_usuario FOREIGN KEY (id_usuario) REFERENCES usuarios(id)
);

-- Tabla Notificaciones Log (Módulo 8: Auditoría de Firebase FCM)
CREATE TABLE notificaciones_log (
    id             INT AUTO_INCREMENT PRIMARY KEY,
    id_usuario     INT NOT NULL,
    id_ruta        INT DEFAULT NULL,
    tipo           VARCHAR(100) NOT NULL COMMENT 'Ej: NUEVA_RUTA, INCIDENCIA_CRITICA, RUTA_FINALIZADA, OBSERVACION_FISCALIZADOR',
    mensaje        TEXT NOT NULL,
    fcm_result     TEXT DEFAULT NULL COMMENT 'Respuesta del servidor FCM',
    fecha_registro TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notif_usuario FOREIGN KEY (id_usuario) REFERENCES usuarios(id),
    CONSTRAINT fk_notif_ruta FOREIGN KEY (id_ruta) REFERENCES rutas(id) ON DELETE SET NULL
);

-- Tabla de Idempotencia para WorkManager (Módulo 6 / Sección 10)
-- Reconoce el client_operation_id único enviado por Android al reintentar operaciones offline
CREATE TABLE operaciones_sincronizadas (
    id_operacion   VARCHAR(100) PRIMARY KEY,
    tipo_operacion VARCHAR(50) NOT NULL,
    id_recurso     INT NOT NULL,
    respuesta_json TEXT DEFAULT NULL,
    fecha_registro TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- ==============================================================================
-- 4. DATOS SEMILLA PARA EL ESCENARIO DE DEMOSTRACIÓN (Rúbrica Sección 13)
-- ==============================================================================

-- 4.1 Insertar 3 Usuarios (Roles mínimos requeridos: Supervisor, Operario, Fiscalizador)
-- Contraseña para todos los usuarios semilla: EcoRuta#2026
INSERT INTO usuarios (nombre, correo, password_hash, rol, foto) VALUES
('Administrador EcoRuta', 'admin@ecoruta.com', 'pbkdf2:sha256:1000000$A4ICZZiLc6YmdNhq$39717c1d2165710d107742b73ddddb8bd1cd2fd5ec99471c7d42ea95b3edcecb', 'Administrador', 'default.png'),
('Carlos Mendoza Ruiz', 'supervisor@ecoruta.com',   'pbkdf2:sha256:1000000$A4ICZZiLc6YmdNhq$39717c1d2165710d107742b73ddddb8bd1cd2fd5ec99471c7d42ea95b3edcecb', 'Supervisor', 'supervisor.png'),
('Juan Pérez Sánchez',  'operario@ecoruta.com',     'pbkdf2:sha256:1000000$A4ICZZiLc6YmdNhq$39717c1d2165710d107742b73ddddb8bd1cd2fd5ec99471c7d42ea95b3edcecb', 'Operario', 'operario.png'),
('María López Torres',  'fiscalizador@ecoruta.com', 'pbkdf2:sha256:1000000$A4ICZZiLc6YmdNhq$39717c1d2165710d107742b73ddddb8bd1cd2fd5ec99471c7d42ea95b3edcecb', 'Fiscalizador', 'fiscalizador.png');

-- 4.2 Insertar Vehículos de prueba
INSERT INTO vehiculos (placa, tipo, capacidad, estado) VALUES
('ABC-123', 'Compactador', 15.50, 'Operativo'),
('XYZ-789', 'Baranda', 8.00, 'Operativo');

-- 4.3 Insertar Puntos de Recolección Georreferenciados (Demo USAT/Chiclayo y Sustentación)
INSERT INTO puntos_recoleccion (codigo_qr, nombre, direccion, latitud, longitud, radio_validacion) VALUES
('QR_PUNTO_001', 'Punto USAT - Puerta Principal',   'Av. San Josemaría Escrivá 855', -6.76340000, -79.86520000, 50),
('QR_PUNTO_002', 'Punto USAT - Pabellón A',         'Campus USAT - Sector Norte',    -6.76300000, -79.86450000, 50),
('QR_PUNTO_003', 'Punto USAT - Cafetería',          'Campus USAT - Zona Central',    -6.76280000, -79.86400000, 50),
('QR_PUNTO_004', 'Punto USAT - Biblioteca',         'Campus USAT - Sector Sur',      -6.76320000, -79.86380000, 50),
('QR_PUNTO_005', 'Urb. Villarreal - Parque 1',      'Urb. Villarreal Mz. B',         -6.76100000, -79.86000000, 50),
('QR_PUNTO_006', 'Urb. Villarreal - Parque 2',      'Urb. Villarreal Mz. F',         -6.76050000, -79.85900000, 50),
('QR_PUNTO_007', 'Urb. Villarreal - Av. Principal', 'Av. Progreso cdra. 4',          -6.75900000, -79.85800000, 50),
('QR_PUNTO_008', 'Urb. Villarreal - Mercado',       'Calle Los Jazmines 210',        -6.75800000, -79.85700000, 50),
('QR_PUNTO_035', 'AulaLado1',                       'AULA416',                       -6.76032704, -79.86308321, 150),
('QR_PUNTO_036', 'Aula2',                           'LAB1',                          -6.76034236, -79.86312579, 150),
('QR_PUNTO_037', 'Aula3',                           'LAB2',                          -6.76035168, -79.86308925, 150);

-- 4.4 Insertar Rutas en estados diferentes (Programada, En curso, Finalizada, Sin Asignar y Sustentación)
INSERT INTO rutas (codigo, fecha, turno, id_operario, id_vehiculo, estado, hora_inicio, hora_fin) VALUES
('RUT-USAT-01', CURDATE(), 'Mañana', 2, 1, 'Programada', NULL, NULL),
('RUT-VILL-02', CURDATE(), 'Tarde',  2, 1, 'En curso',   NOW(), NULL),
('RUT-CHIC-03', DATE_SUB(CURDATE(), INTERVAL 1 DAY), 'Noche', 2, 2, 'Finalizada', DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 22 HOUR)),
('RUT-USAT-04', CURDATE(), 'Mañana', NULL, NULL, 'Programada', NULL, NULL),
('RUT-SUST-05', CURDATE(), 'Mañana', 2, 1, 'Programada', NULL, NULL);

-- 4.5 Asignar 4 puntos a la Ruta 1 (USAT - Programada)
INSERT INTO ruta_puntos (id_ruta, id_punto, orden, estado) VALUES
(1, 1, 1, 'Pendiente'),
(1, 2, 2, 'Pendiente'),
(1, 3, 3, 'Pendiente'),
(1, 4, 4, 'Pendiente');

-- 4.6 Asignar 4 puntos a la Ruta 2 (Villarreal - En curso: 1 atendido, 1 con incidencia, 2 pendientes)
INSERT INTO ruta_puntos (id_ruta, id_punto, orden, estado, fecha_atencion, lat_registro, lon_registro, observacion) VALUES
(2, 5, 1, 'Atendido',       NOW(), -6.76100000, -79.86000000, 'Recolección conforme y área limpia'),
(2, 6, 2, 'Con Incidencia', NULL,  NULL,        NULL,         'Reportado por acceso bloqueado'),
(2, 7, 3, 'Pendiente',      NULL,  NULL,        NULL,         NULL),
(2, 8, 4, 'Pendiente',      NULL,  NULL,        NULL,         NULL);

-- 4.7 Asignar 4 puntos a la Ruta 3 (Ayer - Finalizada: todos atendidos o con incidencia)
INSERT INTO ruta_puntos (id_ruta, id_punto, orden, estado, fecha_atencion, lat_registro, lon_registro, observacion) VALUES
(3, 1, 1, 'Atendido', DATE_SUB(NOW(), INTERVAL 23 HOUR), -6.76340000, -79.86520000, 'Atendido sin novedad'),
(3, 2, 2, 'Atendido', DATE_SUB(NOW(), INTERVAL 23 HOUR), -6.76300000, -79.86450000, 'Contenedor vaciado'),
(3, 3, 3, 'Atendido', DATE_SUB(NOW(), INTERVAL 22 HOUR), -6.76280000, -79.86400000, 'Conforme'),
(3, 4, 4, 'Con Incidencia', NULL, NULL, NULL, 'Contenedor con tapa dañada');

-- 4.8 Asignar 4 puntos a la Ruta 4 (Sin asignar - Para asignación desde cero por Supervisor)
INSERT INTO ruta_puntos (id_ruta, id_punto, orden, estado) VALUES
(4, 1, 1, 'Pendiente'),
(4, 2, 2, 'Pendiente'),
(4, 3, 3, 'Pendiente'),
(4, 4, 4, 'Pendiente');

-- 4.9 Asignar los 3 puntos de sustentación a la Ruta 5 (RUT-SUST-05: Aulas y Laboratorios USAT - Programada para Operario)
INSERT INTO ruta_puntos (id_ruta, id_punto, orden, estado) VALUES
(5, 9,  1, 'Pendiente'),
(5, 10, 2, 'Pendiente'),
(5, 11, 3, 'Pendiente');

-- 4.8 Insertar 2 incidencias de tipos diferentes (Rúbrica Sección 13)
INSERT INTO incidencias (id_ruta_punto, id_usuario, tipo, descripcion, estado, observacion_revision) VALUES
(6, 2, 'Acceso bloqueado', 'Vehículo particular estacionado impidiendo el ingreso al parque 2.', 'Registrada', NULL),
(12, 2, 'Contenedor dañado', 'Bisagra superior de la tapa fracturada, requiere mantenimiento.', 'Revisada', 'Fiscalizador verificó necesidad de reemplazo.');

-- 4.9 Historial inicial de trazabilidad
INSERT INTO historial_ruta (id_ruta, id_usuario, estado_anterior, estado_nuevo, comentario) VALUES
(2, 2, 'Programada', 'En curso', 'Inicio de recorrido en turno tarde'),
(3, 2, 'Programada', 'En curso', 'Inicio de recorrido nocturno'),
(3, 2, 'En curso', 'Finalizada', 'Ruta finalizada cumpliendo todos los puntos');
