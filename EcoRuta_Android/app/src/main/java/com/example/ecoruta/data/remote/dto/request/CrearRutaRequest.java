package com.example.ecoruta.data.remote.dto.request;

import com.google.gson.annotations.SerializedName;
import java.util.List;

public class CrearRutaRequest {

    @SerializedName("codigo")
    private String codigo;

    @SerializedName("fecha")
    private String fecha;

    @SerializedName("turno")
    private String turno;

    @SerializedName("id_operario")
    private int idOperario;

    @SerializedName("id_vehiculo")
    private int idVehiculo;

    @SerializedName("puntos")
    private List<Integer> puntos;

    public CrearRutaRequest(String codigo, String fecha, String turno, int idOperario, int idVehiculo, List<Integer> puntos) {
        this.codigo = codigo;
        this.fecha = fecha;
        this.turno = turno;
        this.idOperario = idOperario;
        this.idVehiculo = idVehiculo;
        this.puntos = puntos;
    }

    public String getCodigo() {
        return codigo;
    }

    public String getFecha() {
        return fecha;
    }

    public String getTurno() {
        return turno;
    }

    public int getIdOperario() {
        return idOperario;
    }

    public int getIdVehiculo() {
        return idVehiculo;
    }

    public List<Integer> getPuntos() {
        return puntos;
    }
}
