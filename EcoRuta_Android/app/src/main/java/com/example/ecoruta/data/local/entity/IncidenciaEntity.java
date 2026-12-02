package com.example.ecoruta.data.local.entity;

import androidx.room.Entity;
import androidx.room.PrimaryKey;

import com.example.ecoruta.data.model.Incidencia;

@Entity(tableName = "incidencias")
public class IncidenciaEntity {

    @PrimaryKey
    private int incidenciaId;

    private int idRutaPunto;
    private int idRuta;
    private String nombreUsuario;
    private String tipo;
    private String descripcion;
    private String estado;
    private String observacionRevision;
    private String fechaRegistro;
    private String nombrePunto;
    private String rutaEvidencia;

    public IncidenciaEntity() {}

    public static IncidenciaEntity fromModel(Incidencia i) {
        IncidenciaEntity e = new IncidenciaEntity();
        e.incidenciaId = i.getIncidenciaId();
        e.idRutaPunto = i.getIdRutaPunto();
        e.idRuta = i.getIdRuta();
        e.nombreUsuario = i.getNombreUsuario();
        e.tipo = i.getTipo();
        e.descripcion = i.getDescripcion();
        e.estado = i.getEstado();
        e.observacionRevision = i.getObservacionRevision();
        e.fechaRegistro = i.getFechaRegistro();
        e.nombrePunto = i.getNombrePunto();
        if (i.getEvidencias() != null && !i.getEvidencias().isEmpty()) {
            e.rutaEvidencia = i.getEvidencias().get(0).getRutaArchivo();
        }
        return e;
    }

    public int getIncidenciaId() { return incidenciaId; }
    public void setIncidenciaId(int incidenciaId) { this.incidenciaId = incidenciaId; }
    public int getIdRutaPunto() { return idRutaPunto; }
    public void setIdRutaPunto(int idRutaPunto) { this.idRutaPunto = idRutaPunto; }
    public int getIdRuta() { return idRuta; }
    public void setIdRuta(int idRuta) { this.idRuta = idRuta; }
    public String getNombreUsuario() { return nombreUsuario; }
    public void setNombreUsuario(String nombreUsuario) { this.nombreUsuario = nombreUsuario; }
    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public String getObservacionRevision() { return observacionRevision; }
    public void setObservacionRevision(String observacionRevision) { this.observacionRevision = observacionRevision; }
    public String getFechaRegistro() { return fechaRegistro; }
    public void setFechaRegistro(String fechaRegistro) { this.fechaRegistro = fechaRegistro; }
    public String getNombrePunto() { return nombrePunto; }
    public void setNombrePunto(String nombrePunto) { this.nombrePunto = nombrePunto; }
    public String getRutaEvidencia() { return rutaEvidencia; }
    public void setRutaEvidencia(String rutaEvidencia) { this.rutaEvidencia = rutaEvidencia; }
}
