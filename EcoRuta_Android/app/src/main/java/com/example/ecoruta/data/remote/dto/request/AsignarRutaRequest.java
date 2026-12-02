package com.example.ecoruta.data.remote.dto.request;

public class AsignarRutaRequest {
    private final int id_operario;
    private final int id_vehiculo;

    public AsignarRutaRequest(int idOperario, int idVehiculo) {
        this.id_operario = idOperario;
        this.id_vehiculo = idVehiculo;
    }

    public int getIdOperario() { return id_operario; }
    public int getIdVehiculo() { return id_vehiculo; }
}
