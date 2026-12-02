package com.example.ecoruta.data.remote.dto.request;

import com.google.gson.annotations.SerializedName;

public class CrearUsuarioRequest {
    @SerializedName("nombre")
    private String nombre;

    @SerializedName("correo")
    private String correo;

    @SerializedName("password")
    private String password;

    @SerializedName("rol")
    private String rol;

    public CrearUsuarioRequest(String nombre, String correo, String password, String rol) {
        this.nombre = nombre;
        this.correo = correo;
        this.password = password;
        this.rol = rol;
    }

    public String getNombre() { return nombre; }
    public String getCorreo() { return correo; }
    public String getPassword() { return password; }
    public String getRol() { return rol; }
}
