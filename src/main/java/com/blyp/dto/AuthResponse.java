package com.blyp.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public class AuthResponse {

    private String token;
    private String nombre;
    private String email;
    private boolean isPro;
    private boolean isAdmin;

    public AuthResponse(String token, String nombre, String email, boolean isPro, boolean isAdmin) {
        this.token   = token;
        this.nombre  = nombre;
        this.email   = email;
        this.isPro   = isPro;
        this.isAdmin = isAdmin;
    }

    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    @JsonProperty("isPro")
    public boolean isPro() { return isPro; }
    public void setPro(boolean isPro) { this.isPro = isPro; }

    @JsonProperty("isAdmin")
    public boolean isAdmin() { return isAdmin; }
    public void setAdmin(boolean isAdmin) { this.isAdmin = isAdmin; }
}
