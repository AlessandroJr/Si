package com.example.ecoruta.data.remote.dto.request;

public class LoginRequest {
    private String correo;
    private String password;
    private String fcm_token;

    public LoginRequest(String correo, String password) {
        this(correo, password, null);
    }

    public LoginRequest(String correo, String password, String fcmToken) {
        this.correo = correo;
        this.password = password;
        this.fcm_token = fcmToken;
    }

    public String getCorreo() {
        return correo;
    }

    public String getPassword() {
        return password;
    }

    public String getFcmToken() {
        return fcm_token;
    }
}
