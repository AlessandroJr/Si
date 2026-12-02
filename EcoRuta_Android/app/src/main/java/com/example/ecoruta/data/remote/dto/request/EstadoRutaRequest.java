package com.example.ecoruta.data.remote.dto.request;

import com.google.gson.annotations.SerializedName;

public class EstadoRutaRequest {
    @SerializedName("estado")
    private final String estado;

    @SerializedName("comentario")
    private final String comentario;

    @SerializedName("fecha")
    private final String fecha;

    @SerializedName("turno")
    private final String turno;

    public EstadoRutaRequest(String estado, String comentario) {
        this(estado, comentario, null, null);
    }

    public EstadoRutaRequest(String estado, String comentario, String fecha, String turno) {
        this.estado = estado;
        this.comentario = comentario;
        this.fecha = fecha;
        this.turno = turno;
    }

    public String getEstado() { return estado; }
    public String getComentario() { return comentario; }
    public String getFecha() { return fecha; }
    public String getTurno() { return turno; }
}
