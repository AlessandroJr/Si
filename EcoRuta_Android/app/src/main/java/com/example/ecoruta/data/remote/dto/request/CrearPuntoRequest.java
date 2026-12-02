package com.example.ecoruta.data.remote.dto.request;

import com.google.gson.annotations.SerializedName;

public class CrearPuntoRequest {

    @SerializedName("codigo_qr")
    private String codigoQr;

    @SerializedName("nombre")
    private String nombre;

    @SerializedName("direccion")
    private String direccion;

    @SerializedName("latitud")
    private double latitud;

    @SerializedName("longitud")
    private double longitud;

    @SerializedName("radio_validacion")
    private int radioValidacion;

    public CrearPuntoRequest(String codigoQr, String nombre, String direccion, double latitud, double longitud, int radioValidacion) {
        this.codigoQr = codigoQr;
        this.nombre = nombre;
        this.direccion = direccion;
        this.latitud = latitud;
        this.longitud = longitud;
        this.radioValidacion = radioValidacion;
    }

    public String getCodigoQr() {
        return codigoQr;
    }

    public String getNombre() {
        return nombre;
    }

    public String getDireccion() {
        return direccion;
    }

    public double getLatitud() {
        return latitud;
    }

    public double getLongitud() {
        return longitud;
    }

    public int getRadioValidacion() {
        return radioValidacion;
    }
}
