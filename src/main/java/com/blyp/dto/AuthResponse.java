package com.blyp.dto;

/** Respuesta de login/verificación: JWT y datos básicos para mostrar en la interfaz. */
public record AuthResponse(String token, String nombre, String email, boolean isPro) {}
