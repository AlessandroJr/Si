package com.example.ecoruta.data.model;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class Incidencia {
    @SerializedName(value = "incidencia_id", alternate = {"id"})
    private int incidenciaId;

    @SerializedName("id_ruta_punto")
    private int idRutaPunto;

    @SerializedName("id_ruta")
    private int idRuta;

    @SerializedName("codigo_ruta")
    private String codigoRuta;

    @SerializedName("id_usuario")
    private int idUsuario;

    @SerializedName("nombre_usuario")
    private String nombreUsuario;

    @SerializedName("rol_usuario")
    private String rolUsuario;

    private String tipo;
    private String descripcion;
    private String estado; // "Registrada" | "Revisada" | "Resuelta"

    @SerializedName("observacion_revision")
    private String observacionRevision;

    @SerializedName("fecha_registro")
    private String fechaRegistro;

    @SerializedName("orden_punto")
    private int ordenPunto;

    @SerializedName("nombre_punto")
    private String nombrePunto;

    @SerializedName("direccion_punto")
    private String direccionPunto;

    private List<Evidencia> evidencias;

    public int getIncidenciaId() { return incidenciaId; }
    public int getIdRutaPunto() { return idRutaPunto; }
    public int getIdRuta() { return idRuta; }
    public String getCodigoRuta() { return codigoRuta; }
    public int getIdUsuario() { return idUsuario; }
    public String getNombreUsuario() { return nombreUsuario; }
    public String getRolUsuario() { return rolUsuario; }
    public String getTipo() { return tipo; }
    public String getDescripcion() { return descripcion; }
    public String getEstado() { return estado; }
    public String getObservacionRevision() { return observacionRevision; }
    public String getFechaRegistro() { return fechaRegistro; }
    public int getOrdenPunto() { return ordenPunto; }
    public String getNombrePunto() { return nombrePunto; }
    public String getDireccionPunto() { return direccionPunto; }
    public List<Evidencia> getEvidencias() { return evidencias; }
}
