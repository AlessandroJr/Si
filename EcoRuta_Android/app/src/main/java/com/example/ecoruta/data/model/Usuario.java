package com.example.ecoruta.data.model;

import com.google.gson.annotations.SerializedName;

public class Usuario {
    @SerializedName(value = "usuario_id", alternate = {"id"})
    private int usuarioId;

    private String nombre;
    private String nombres;
    private String apellidos;
    private String correo;
    private String email;
    private String rol; // "Supervisor" | "Operario" | "Fiscalizador"
    private String foto;

    @SerializedName("fcm_token")
    private String fcmToken;

    @SerializedName(value = "fecha_registro", alternate = {"fecha_creacion"})
    private String fechaRegistro;

    private String estado;
    private String token;

    public int getUsuarioId() { return usuarioId; }
    public String getNombre() { return nombre != null ? nombre : ""; }
    public String getNombres() {
        if (nombres != null && !nombres.isEmpty()) return nombres;
        String full = getNombre();
        if (full.contains(" ")) return full.split(" ", 2)[0];
        return full;
    }
    public String getApellidos() {
        if (apellidos != null && !apellidos.isEmpty()) return apellidos;
        String full = getNombre();
        if (full.contains(" ")) return full.split(" ", 2)[1];
        return "";
    }
    public String getCorreo() { return correo != null ? correo : (email != null ? email : ""); }
    public String getEmail() { return getCorreo(); }
    public String getRol() { return rol != null ? rol : ""; }
    public String getFoto() { return foto != null ? foto : "default.png"; }
    public String getFcmToken() { return fcmToken; }
    public String getFechaRegistro() { return fechaRegistro != null ? fechaRegistro : ""; }
    public String getFechaCreacion() { return getFechaRegistro(); }
    public String getEstado() {
        if (estado == null) return "ACTIVO";
        String s = estado.trim();
        if ("1".equals(s) || "true".equalsIgnoreCase(s) || "activo".equalsIgnoreCase(s)) {
            return "ACTIVO";
        }
        if ("0".equals(s) || "false".equalsIgnoreCase(s) || "inactivo".equalsIgnoreCase(s)) {
            return "INACTIVO";
        }
        return s.toUpperCase();
    }
    public boolean isActivo() {
        return "ACTIVO".equalsIgnoreCase(getEstado());
    }
    public void setEstado(String estado) { this.estado = estado; }
    public void setFoto(String foto) { this.foto = foto; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public void setCorreo(String correo) { this.correo = correo; }
    public void setRol(String rol) { this.rol = rol; }
    public String getToken() { return token; }
}
