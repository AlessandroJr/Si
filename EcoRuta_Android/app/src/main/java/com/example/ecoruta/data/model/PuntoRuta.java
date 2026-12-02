package com.example.ecoruta.data.model;

import com.google.gson.annotations.SerializedName;

public class PuntoRuta {

    @SerializedName(value = "ruta_punto_id", alternate = {"id"})
    private int id;

    @SerializedName("id_ruta")
    private int idRuta;

    @SerializedName("id_punto")
    private int idPunto;

    private int orden;
    private String estado; // "Pendiente" | "Atendido" | "Con Incidencia"

    @SerializedName("fecha_atencion")
    private String fechaAtencion;

    @SerializedName("lat_registro")
    private Double latRegistro;

    @SerializedName("lon_registro")
    private Double lonRegistro;

    private String observacion;

    @SerializedName("codigo_qr")
    private String codigoQr;

    @SerializedName("nombre_punto")
    private String nombrePunto;

    private String direccion;
    private double latitud;
    private double longitud;

    @SerializedName("radio_validacion")
    private int radioValidacion;

    @SerializedName("foto_evidencia")
    private String fotoEvidencia;

    @SerializedName(value = "estado_incidencia", alternate = {"estadoIncidencia"})
    private String estadoIncidencia;

    public PuntoRuta() {}

    public PuntoRuta(int id, int idRuta, int idPunto, int orden, String estado,
                     String fechaAtencion, Double latRegistro, Double lonRegistro,
                     String observacion, String codigoQr, String nombrePunto,
                     String direccion, double latitud, double longitud, int radioValidacion,
                     String fotoEvidencia) {
        this.id = id;
        this.idRuta = idRuta;
        this.idPunto = idPunto;
        this.orden = orden;
        this.estado = estado;
        this.fechaAtencion = fechaAtencion;
        this.latRegistro = latRegistro;
        this.lonRegistro = lonRegistro;
        this.observacion = observacion;
        this.codigoQr = codigoQr;
        this.nombrePunto = nombrePunto;
        this.direccion = direccion;
        this.latitud = latitud;
        this.longitud = longitud;
        this.radioValidacion = radioValidacion;
        this.fotoEvidencia = fotoEvidencia;
    }

    public int getId() { return id; }
    public int getIdRuta() { return idRuta; }
    public int getIdPunto() { return idPunto; }
    public int getOrden() { return orden; }
    public String getEstado() { return estado; }
    public String getFechaAtencion() { return fechaAtencion; }
    public Double getLatRegistro() { return latRegistro; }
    public Double getLonRegistro() { return lonRegistro; }
    public String getObservacion() { return observacion; }
    public String getCodigoQr() { return codigoQr; }
    public String getNombrePunto() { return nombrePunto; }
    public String getDireccion() { return direccion; }
    public double getLatitud() { return latitud; }
    public double getLongitud() { return longitud; }
    public int getRadioValidacion() { return radioValidacion > 0 ? radioValidacion : 50; }
    public String getFotoEvidencia() { return fotoEvidencia; }
    public String getEstadoIncidencia() { return estadoIncidencia; }
    public void setEstadoIncidencia(String estadoIncidencia) { this.estadoIncidencia = estadoIncidencia; }
}
