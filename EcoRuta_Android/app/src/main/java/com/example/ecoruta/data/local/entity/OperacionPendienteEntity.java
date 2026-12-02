package com.example.ecoruta.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "operaciones_pendientes")
public class OperacionPendienteEntity {

    public static final String TIPO_ATENDER_PUNTO = "ATENDER_PUNTO";
    public static final String TIPO_INCIDENCIA = "INCIDENCIA";
    public static final String TIPO_INICIAR_RUTA = "INICIAR_RUTA";
    public static final String TIPO_FINALIZAR_RUTA = "FINALIZAR_RUTA";

    public static final String SYNC_PENDIENTE = "PENDIENTE";
    public static final String SYNC_SINCRONIZADO = "SINCRONIZADO";
    public static final String SYNC_ERROR = "ERROR";

    @PrimaryKey
    @NonNull
    private String operationId = "";

    private String tipoOperacion;   // ATENDER_PUNTO | INCIDENCIA
    private int rutaPuntoId;
    private int idRuta;
    private String nombrePunto;

    // Campos de atención
    private String codigoQr;
    private double latitud;
    private double longitud;
    private String observacion;

    // Campos de incidencia
    private String tipoIncidencia;
    private String descripcion;

    // Evidencia fotográfica comprimida localmente
    private String rutaFotoLocal;

    // Estado de sincronización
    private String estadoSync; // PENDIENTE | SINCRONIZADO | ERROR
    private int intentos;
    private String ultimoError;
    private String fechaCreacion;

    public OperacionPendienteEntity() {}

    @NonNull
    public String getOperationId() { return operationId; }
    public void setOperationId(@NonNull String operationId) { this.operationId = operationId; }
    public String getTipoOperacion() { return tipoOperacion; }
    public void setTipoOperacion(String tipoOperacion) { this.tipoOperacion = tipoOperacion; }
    public int getRutaPuntoId() { return rutaPuntoId; }
    public void setRutaPuntoId(int rutaPuntoId) { this.rutaPuntoId = rutaPuntoId; }
    public int getIdRuta() { return idRuta; }
    public void setIdRuta(int idRuta) { this.idRuta = idRuta; }
    public String getNombrePunto() { return nombrePunto; }
    public void setNombrePunto(String nombrePunto) { this.nombrePunto = nombrePunto; }
    public String getCodigoQr() { return codigoQr; }
    public void setCodigoQr(String codigoQr) { this.codigoQr = codigoQr; }
    public double getLatitud() { return latitud; }
    public void setLatitud(double latitud) { this.latitud = latitud; }
    public double getLongitud() { return longitud; }
    public void setLongitud(double longitud) { this.longitud = longitud; }
    public String getObservacion() { return observacion; }
    public void setObservacion(String observacion) { this.observacion = observacion; }
    public String getTipoIncidencia() { return tipoIncidencia; }
    public void setTipoIncidencia(String tipoIncidencia) { this.tipoIncidencia = tipoIncidencia; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    public String getRutaFotoLocal() { return rutaFotoLocal; }
    public void setRutaFotoLocal(String rutaFotoLocal) { this.rutaFotoLocal = rutaFotoLocal; }
    public String getEstadoSync() { return estadoSync; }
    public void setEstadoSync(String estadoSync) { this.estadoSync = estadoSync; }
    public int getIntentos() { return intentos; }
    public void setIntentos(int intentos) { this.intentos = intentos; }
    public String getUltimoError() { return ultimoError; }
    public void setUltimoError(String ultimoError) { this.ultimoError = ultimoError; }
    public String getFechaCreacion() { return fechaCreacion; }
    public void setFechaCreacion(String fechaCreacion) { this.fechaCreacion = fechaCreacion; }
}
