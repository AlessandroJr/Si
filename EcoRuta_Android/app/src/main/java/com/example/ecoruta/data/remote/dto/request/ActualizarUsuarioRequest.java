package com.example.ecoruta.data.remote.dto.request;

import com.google.gson.annotations.SerializedName;

public class ActualizarUsuarioRequest {
    @SerializedName("nombre")
    private String nombre;

    @SerializedName("correo")
    private String correo;

    @SerializedName("rol")
    private String rol;

    public ActualizarUsuarioRequest(String nombre, String correo, String rol) {
        this.nombre = nombre;
        this.correo = correo;
        this.rol = rol;
    }

    public String getNombre() { return nombre; }
    public String getCorreo() { return correo; }
    public String getRol() { return rol; }
}
