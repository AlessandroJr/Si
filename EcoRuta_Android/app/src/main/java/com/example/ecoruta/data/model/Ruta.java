package com.example.ecoruta.data.model;

import com.google.gson.annotations.SerializedName;

public class Ruta {

    @SerializedName(value = "id", alternate = {"ruta_id"})
    private int rutaId;

    @SerializedName("codigo")
    private String codigo;

    private String nombre;
    private String fecha;
    private String estado; // "Programada" | "En curso" | "Finalizada" | "Observada"
    private String turno;  // "Mañana" | "Tarde" | "Noche"

    @SerializedName("hora_inicio")
    private String horaInicio;

    @SerializedName("hora_fin")
    private String horaFin;

    @SerializedName(value = "id_operario", alternate = {"operario_id"})
    private int operarioId;

    @SerializedName("nombre_operario")
    private String nombreOperario;

    @SerializedName(value = "id_vehiculo", alternate = {"vehiculo_id"})
    private int vehiculoId;

    @SerializedName("placa_vehiculo")
    private String placaVehiculo;

    @SerializedName("tipo_vehiculo")
    private String tipoVehiculo;

    @SerializedName("total_puntos")
    private int totalPuntos;

    @SerializedName("puntos_atendidos")
    private int puntosAtendidos;

    @SerializedName("puntos_incidencia")
    private int puntosIncidencia;

    @SerializedName("porcentaje_avance")
    private float porcentajeAvance;

    public Ruta() {}

    public Ruta(int rutaId, String codigo, String fecha, String estado, String turno,
                int operarioId, String nombreOperario, int vehiculoId, String placaVehiculo,
                String tipoVehiculo, int totalPuntos, int puntosAtendidos, int puntosIncidencia,
                float porcentajeAvance, String horaInicio, String horaFin) {
        this.rutaId = rutaId;
        this.codigo = codigo;
        this.nombre = codigo;
        this.fecha = fecha;
        this.estado = estado;
        this.turno = turno;
        this.operarioId = operarioId;
        this.nombreOperario = nombreOperario;
        this.vehiculoId = vehiculoId;
        this.placaVehiculo = placaVehiculo;
        this.tipoVehiculo = tipoVehiculo;
        this.totalPuntos = totalPuntos;
        this.puntosAtendidos = puntosAtendidos;
        this.puntosIncidencia = puntosIncidencia;
        this.porcentajeAvance = porcentajeAvance;
        this.horaInicio = horaInicio;
        this.horaFin = horaFin;
    }

    public int getRutaId() { return rutaId; }
    public String getCodigo() { return codigo != null ? codigo : nombre; }
    public String getNombre() { return nombre != null ? nombre : codigo; }
    public String getFecha() { return fecha; }
    public String getEstado() { return estado; }
    public String getTurno() { return turno; }
    public String getHoraInicio() { return horaInicio; }
    public String getHoraFin() { return horaFin; }
    public int getOperarioId() { return operarioId; }
    public String getNombreOperario() { return nombreOperario; }
    public int getVehiculoId() { return vehiculoId; }
    public String getPlacaVehiculo() { return placaVehiculo; }
    public String getTipoVehiculo() { return tipoVehiculo; }
    public int getTotalPuntos() { return totalPuntos; }
    public int getPuntosAtendidos() { return puntosAtendidos; }
    public int getPuntosIncidencia() { return puntosIncidencia; }
    public float getPorcentajeAvance() { return porcentajeAvance; }
}
