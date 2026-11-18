package com.blyp.service;

import com.blyp.model.Nevera;
import com.blyp.model.Usuario;
import com.blyp.repository.NeveraRepository;
import com.blyp.repository.UsuarioRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Resuelve el usuario autenticado y su despensa (la crea la primera vez). */
@Component
public class Propietarios {

    private final UsuarioRepository usuarioRepository;
    private final NeveraRepository neveraRepository;
    private final CreadorDespensa creador;

    public Propietarios(UsuarioRepository usuarioRepository, NeveraRepository neveraRepository, CreadorDespensa creador) {
        this.usuarioRepository = usuarioRepository;
        this.neveraRepository = neveraRepository;
        this.creador = creador;
    }

    /**
     * El dueño de los datos con los que trabaja este usuario: él mismo o, si comparte casa, el dueño de
     * la despensa compartida. Así despensa, lista, historial, tickets y gastos son los de toda la casa,
     * y el cupo de tickets es uno por casa (no uno por persona).
     */
    public Usuario usuario(String email) {
        Usuario u = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario no encontrado"));
        if (u.getHogarDe() == null) return u;
        return usuarioRepository.findById(u.getHogarDe()).orElse(u);
    }

    public Nevera despensa(Usuario usuario) {
        return neveraRepository.findByUsuarioId(usuario.getId()).orElseGet(() -> {
            try {
                return creador.crear(usuario.getId());
            } catch (DataIntegrityViolationException e) {
                // Otra petición la ha creado a la vez: se usa esa
                return neveraRepository.findByUsuarioId(usuario.getId())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "No se pudo crear la despensa"));
            }
        });
    }

    /**
     * La despensa, bloqueada hasta el final de la transacción. Lo usan todas las operaciones que cambian
     * el stock: si llegan varias a la vez (tres toques rápidos en «+»), se aplican una detrás de otra
     * en vez de pisarse y perder unidades.
     */
    public Nevera despensaBloqueada(Usuario usuario) {
        Nevera despensa = despensa(usuario);
        return neveraRepository.bloquear(despensa.getId()).orElse(despensa);
    }
}
