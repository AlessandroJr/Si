package com.example.ecoruta.data.remote.dto.request;

import com.google.gson.annotations.SerializedName;

public class CambiarEstadoUsuarioRequest {
    @SerializedName("estado")
    private int estado;

    public CambiarEstadoUsuarioRequest(int estado) {
        this.estado = estado;
    }

    public CambiarEstadoUsuarioRequest(boolean activo) {
        this.estado = activo ? 1 : 0;
    }

    public int getEstado() { return estado; }
}
