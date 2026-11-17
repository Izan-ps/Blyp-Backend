package com.blyp.service;

import com.blyp.model.Nevera;
import com.blyp.repository.NeveraRepository;
import com.blyp.repository.UsuarioRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Crea la despensa en su propia transacción. Si dos peticiones la crean a la vez,
 * la que pierde falla aquí sin estropear la transacción de quien la llamó.
 */
@Component
class CreadorDespensa {

    private final NeveraRepository neveras;
    private final UsuarioRepository usuarios;

    CreadorDespensa(NeveraRepository neveras, UsuarioRepository usuarios) {
        this.neveras = neveras;
        this.usuarios = usuarios;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Nevera crear(UUID usuarioId) {
        Nevera nueva = new Nevera();
        nueva.setUsuario(usuarios.getReferenceById(usuarioId));
        return neveras.saveAndFlush(nueva);
    }
}
