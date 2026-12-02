package com.example.ecoruta.data.model;

import com.google.gson.annotations.SerializedName;

public class HistorialRuta {
    private int id;

    @SerializedName("id_ruta")
    private int idRuta;

    @SerializedName("id_usuario")
    private int idUsuario;

    @SerializedName("usuario_nombre")
    private String usuarioNombre;

    @SerializedName("usuario_rol")
    private String usuarioRol;

    @SerializedName("estado_anterior")
    private String estadoAnterior;

    @SerializedName("estado_nuevo")
    private String estadoNuevo;

    private String comentario;

    @SerializedName("fecha_registro")
    private String fechaRegistro;

    public int getId() { return id; }
    public int getIdRuta() { return idRuta; }
    public int getIdUsuario() { return idUsuario; }
    public String getUsuarioNombre() { return usuarioNombre; }
    public String getUsuarioRol() { return usuarioRol; }
    public String getEstadoAnterior() { return estadoAnterior; }
    public String getEstadoNuevo() { return estadoNuevo; }
    public String getComentario() { return comentario; }
    public String getFechaRegistro() { return fechaRegistro; }
}
