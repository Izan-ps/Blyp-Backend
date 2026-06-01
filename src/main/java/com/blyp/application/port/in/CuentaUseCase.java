package com.blyp.application.port.in;

import com.blyp.dto.PerfilDto;

public interface CuentaUseCase {
    PerfilDto getPerfil(String email);
    boolean toggle2fa(String email);
    void eliminarCuenta(String email);
    void solicitarCambioPassword(String email);
    void cambiarPassword(String email, String codigo, String nuevaPassword);
}
