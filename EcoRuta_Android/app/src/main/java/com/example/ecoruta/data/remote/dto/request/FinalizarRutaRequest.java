package com.example.ecoruta.data.remote.dto.request;

import com.google.gson.annotations.SerializedName;

public class FinalizarRutaRequest {

    @SerializedName("motivo")
    private String motivo;

    public FinalizarRutaRequest() {}

    public FinalizarRutaRequest(String motivo) {
        this.motivo = motivo;
    }

    public String getMotivo() {
        return motivo;
    }

    public void setMotivo(String motivo) {
        this.motivo = motivo;
    }
}
