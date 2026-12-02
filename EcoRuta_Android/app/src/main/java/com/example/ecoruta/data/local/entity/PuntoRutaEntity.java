package com.example.ecoruta.data.local.entity;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

import com.example.ecoruta.data.model.PuntoRuta;

@Entity(tableName = "puntos_ruta")
public class PuntoRutaEntity {

    @PrimaryKey
    private int id;

    private int idRuta;
    private int idPunto;
    private int orden;
    private String estado;
    private String fechaAtencion;
    private Double latRegistro;
    private Double lonRegistro;
    private String observacion;
    private String codigoQr;
    private String nombrePunto;
    private String direccion;
    private double latitud;
    private double longitud;
    private int radioValidacion;
    private String fotoEvidencia;

    public PuntoRutaEntity() {}

    public static PuntoRutaEntity fromModel(PuntoRuta p) {
        PuntoRutaEntity e = new PuntoRutaEntity();
        e.id = p.getId();
        e.idRuta = p.getIdRuta();
        e.idPunto = p.getIdPunto();
        e.orden = p.getOrden();
        e.estado = p.getEstado();
        e.fechaAtencion = p.getFechaAtencion();
        e.latRegistro = p.getLatRegistro();
        e.lonRegistro = p.getLonRegistro();
        e.observacion = p.getObservacion();
        e.codigoQr = p.getCodigoQr();
        e.nombrePunto = p.getNombrePunto();
        e.direccion = p.getDireccion();
        e.latitud = p.getLatitud();
        e.longitud = p.getLongitud();
        e.radioValidacion = p.getRadioValidacion();
        e.fotoEvidencia = p.getFotoEvidencia();
        return e;
    }

    public PuntoRuta toModel() {
        return new PuntoRuta(
                id, idRuta, idPunto, orden, estado,
                fechaAtencion, latRegistro, lonRegistro, observacion,
                codigoQr, nombrePunto, direccion, latitud, longitud,
                radioValidacion, fotoEvidencia
        );
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getIdRuta() { return idRuta; }
    public void setIdRuta(int idRuta) { this.idRuta = idRuta; }
    public int getIdPunto() { return idPunto; }
    public void setIdPunto(int idPunto) { this.idPunto = idPunto; }
    public int getOrden() { return orden; }
    public void setOrden(int orden) { this.orden = orden; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public String getFechaAtencion() { return fechaAtencion; }
    public void setFechaAtencion(String fechaAtencion) { this.fechaAtencion = fechaAtencion; }
    public Double getLatRegistro() { return latRegistro; }
    public void setLatRegistro(Double latRegistro) { this.latRegistro = latRegistro; }
    public Double getLonRegistro() { return lonRegistro; }
    public void setLonRegistro(Double lonRegistro) { this.lonRegistro = lonRegistro; }
    public String getObservacion() { return observacion; }
    public void setObservacion(String observacion) { this.observacion = observacion; }
    public String getCodigoQr() { return codigoQr; }
    public void setCodigoQr(String codigoQr) { this.codigoQr = codigoQr; }
    public String getNombrePunto() { return nombrePunto; }
    public void setNombrePunto(String nombrePunto) { this.nombrePunto = nombrePunto; }
    public String getDireccion() { return direccion; }
    public void setDireccion(String direccion) { this.direccion = direccion; }
    public double getLatitud() { return latitud; }
    public void setLatitud(double latitud) { this.latitud = latitud; }
    public double getLongitud() { return longitud; }
    public void setLongitud(double longitud) { this.longitud = longitud; }
    public int getRadioValidacion() { return radioValidacion; }
    public void setRadioValidacion(int radioValidacion) { this.radioValidacion = radioValidacion; }
    public String getFotoEvidencia() { return fotoEvidencia; }
    public void setFotoEvidencia(String fotoEvidencia) { this.fotoEvidencia = fotoEvidencia; }
}
