package com.example.ecoruta.data.model;

import com.google.gson.annotations.SerializedName;

public class Evidencia {
    private int id;

    @SerializedName("id_incidencia")
    private Integer idIncidencia;

    @SerializedName("id_ruta_punto")
    private Integer idRutaPunto;

    @SerializedName("ruta_archivo")
    private String rutaArchivo;

    @SerializedName("fecha_registro")
    private String fechaRegistro;

    public int getId() { return id; }
    public Integer getIdIncidencia() { return idIncidencia; }
    public Integer getIdRutaPunto() { return idRutaPunto; }
    public String getRutaArchivo() { return rutaArchivo; }
    public String getFechaRegistro() { return fechaRegistro; }
}
