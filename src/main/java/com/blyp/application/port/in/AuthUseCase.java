package com.blyp.application.port.in;

import com.blyp.dto.AuthResponse;
import com.blyp.dto.LoginRequest;
import com.blyp.dto.RegisterRequest;

public interface AuthUseCase {
    void register(RegisterRequest request);
    Object login(LoginRequest request);
    AuthResponse verificarEmail(String email, String codigo);
    void reenviarVerificacion(String email);
    AuthResponse verificar2fa(String email, String codigo);
}
