package com.blyp.application.port.in;

import com.blyp.dto.PerfilDto;

public interface CuentaUseCase {
    PerfilDto getPerfil(String email);
    boolean toggle2fa(String email);
    /** Cambia la foto de perfil (data URL de una imagen) o la quita si es null. */
    void cambiarFoto(String email, String foto);
    void eliminarCuenta(String email);
    void solicitarCambioPassword(String email);
    void cambiarPassword(String email, String codigo, String nuevaPassword);
}
