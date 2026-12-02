package com.example.ecoruta.data.local.entity;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

import com.example.ecoruta.data.model.Ruta;

@Entity(tableName = "rutas")
public class RutaEntity {

    @PrimaryKey
    private int rutaId;

    private String codigo;
    private String fecha;
    private String estado;
    private String turno;
    private String horaInicio;
    private String horaFin;
    private int operarioId;
    private String nombreOperario;
    private int vehiculoId;
    private String placaVehiculo;
    private String tipoVehiculo;
    private int totalPuntos;
    private int puntosAtendidos;
    private int puntosIncidencia;
    private float porcentajeAvance;

    public RutaEntity() {}

    public static RutaEntity fromModel(Ruta r) {
        RutaEntity e = new RutaEntity();
        e.rutaId = r.getRutaId();
        e.codigo = r.getCodigo();
        e.fecha = r.getFecha();
        e.estado = r.getEstado();
        e.turno = r.getTurno();
        e.horaInicio = r.getHoraInicio();
        e.horaFin = r.getHoraFin();
        e.operarioId = r.getOperarioId();
        e.nombreOperario = r.getNombreOperario();
        e.vehiculoId = r.getVehiculoId();
        e.placaVehiculo = r.getPlacaVehiculo();
        e.tipoVehiculo = r.getTipoVehiculo();
        e.totalPuntos = r.getTotalPuntos();
        e.puntosAtendidos = r.getPuntosAtendidos();
        e.puntosIncidencia = r.getPuntosIncidencia();
        e.porcentajeAvance = r.getPorcentajeAvance();
        return e;
    }

    public Ruta toModel() {
        return new Ruta(
                rutaId, codigo, fecha, estado, turno,
                operarioId, nombreOperario, vehiculoId, placaVehiculo,
                tipoVehiculo, totalPuntos, puntosAtendidos, puntosIncidencia,
                porcentajeAvance, horaInicio, horaFin
        );
    }

    public int getRutaId() { return rutaId; }
    public void setRutaId(int rutaId) { this.rutaId = rutaId; }
    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public String getFecha() { return fecha; }
    public void setFecha(String fecha) { this.fecha = fecha; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public String getTurno() { return turno; }
    public void setTurno(String turno) { this.turno = turno; }
    public String getHoraInicio() { return horaInicio; }
    public void setHoraInicio(String horaInicio) { this.horaInicio = horaInicio; }
    public String getHoraFin() { return horaFin; }
    public void setHoraFin(String horaFin) { this.horaFin = horaFin; }
    public int getOperarioId() { return operarioId; }
    public void setOperarioId(int operarioId) { this.operarioId = operarioId; }
    public String getNombreOperario() { return nombreOperario; }
    public void setNombreOperario(String nombreOperario) { this.nombreOperario = nombreOperario; }
    public int getVehiculoId() { return vehiculoId; }
    public void setVehiculoId(int vehiculoId) { this.vehiculoId = vehiculoId; }
    public String getPlacaVehiculo() { return placaVehiculo; }
    public void setPlacaVehiculo(String placaVehiculo) { this.placaVehiculo = placaVehiculo; }
    public String getTipoVehiculo() { return tipoVehiculo; }
    public void setTipoVehiculo(String tipoVehiculo) { this.tipoVehiculo = tipoVehiculo; }
    public int getTotalPuntos() { return totalPuntos; }
    public void setTotalPuntos(int totalPuntos) { this.totalPuntos = totalPuntos; }
    public int getPuntosAtendidos() { return puntosAtendidos; }
    public void setPuntosAtendidos(int puntosAtendidos) { this.puntosAtendidos = puntosAtendidos; }
    public int getPuntosIncidencia() { return puntosIncidencia; }
    public void setPuntosIncidencia(int puntosIncidencia) { this.puntosIncidencia = puntosIncidencia; }
    public float getPorcentajeAvance() { return porcentajeAvance; }
    public void setPorcentajeAvance(float porcentajeAvance) { this.porcentajeAvance = porcentajeAvance; }
}
