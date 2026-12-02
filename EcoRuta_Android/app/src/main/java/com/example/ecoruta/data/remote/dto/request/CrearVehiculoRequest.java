package com.example.ecoruta.data.remote.dto.request;

import com.google.gson.annotations.SerializedName;

public class CrearVehiculoRequest {

    @SerializedName("placa")
    private String placa;

    @SerializedName("tipo")
    private String tipo;

    @SerializedName("capacidad")
    private double capacidad;

    @SerializedName("codigo_qr")
    private String codigoQr;

    @SerializedName("estado")
    private String estado;

    public CrearVehiculoRequest(String placa, String tipo, double capacidad, String codigoQr, String estado) {
        this.placa = placa;
        this.tipo = tipo;
        this.capacidad = capacidad;
        this.codigoQr = codigoQr;
        this.estado = estado;
    }

    public CrearVehiculoRequest(String placa, String tipo, double capacidad) {
        this(placa, tipo, capacidad, null, "Operativo");
    }

    public String getPlaca() {
        return placa;
    }

    public String getTipo() {
        return tipo;
    }

    public double getCapacidad() {
        return capacidad;
    }

    public String getCodigoQr() {
        return codigoQr;
    }

    public String getEstado() {
        return estado;
    }
}
