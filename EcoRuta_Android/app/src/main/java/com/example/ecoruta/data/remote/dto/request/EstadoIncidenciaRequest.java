package com.example.ecoruta.data.remote.dto.request;

public class EstadoIncidenciaRequest {
    private final String estado;
    private final String observacion;

    public EstadoIncidenciaRequest(String estado, String observacion) {
        this.estado = estado;
        this.observacion = observacion;
    }
}
