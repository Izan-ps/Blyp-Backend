package com.blyp.dto;

import com.blyp.model.Usuario;
import java.time.LocalDateTime;

public record PerfilDto(String nombre, String email, LocalDateTime joinDate, boolean isPro, boolean has2fa) {

    public static PerfilDto desde(Usuario u) {
        return new PerfilDto(u.getNombre(), u.getEmail(), u.getCreatedAt(), u.isPro(), u.isHas2fa());
    }
}
