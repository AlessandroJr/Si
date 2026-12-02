package com.example.ecoruta.data.model;

import com.google.gson.annotations.SerializedName;

public class Vehiculo {
    private int id;
    private String placa;

    @SerializedName("codigo_qr")
    private String codigoQr;

    private String tipo;
    private double capacidad;
    private String estado;

    public Vehiculo() {}

    public Vehiculo(int id, String placa, String tipo, double capacidad, String estado) {
        this.id = id;
        this.placa = placa;
        this.tipo = tipo;
        this.capacidad = capacidad;
        this.estado = estado;
    }

    public int getId() { return id; }
    public String getPlaca() { return placa; }
    public String getCodigoQr() { return codigoQr; }
    public String getTipo() { return tipo; }
    public double getCapacidad() { return capacidad; }
    public String getEstado() { return estado; }

    @Override
    public String toString() {
        return placa + " (" + tipo + ")";
    }
}
