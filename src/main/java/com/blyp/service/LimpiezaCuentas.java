package com.blyp.service;

import com.blyp.model.Usuario;
import com.blyp.repository.UsuarioRepository;
import com.blyp.repository.VerificacionEmailRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Borra las cuentas que nunca se verificaron tras {@link #DIAS} días: no se pueden usar
 * (no dejan iniciar sesión) y guardar sus datos no sirve para nada. Además libera el email
 * para que esa persona pueda volver a registrarse.
 */
@Component
public class LimpiezaCuentas {

    static final int DIAS = 7;
    private static final Logger log = LoggerFactory.getLogger(LimpiezaCuentas.class);

    private final UsuarioRepository usuarios;
    private final VerificacionEmailRepository verificaciones;
    private final BorradoDatos borradoDatos;

    public LimpiezaCuentas(UsuarioRepository usuarios, VerificacionEmailRepository verificaciones,
                           BorradoDatos borradoDatos) {
        this.usuarios = usuarios;
        this.verificaciones = verificaciones;
        this.borradoDatos = borradoDatos;
    }

    /** Cada día a las 4:00 (hora de España). */
    @Scheduled(cron = "0 0 4 * * *", zone = "Europe/Madrid")
    @Transactional
    public int borrarSinVerificar() {
        List<Usuario> viejas = usuarios.findByVerificadoFalseAndCreatedAtBefore(LocalDateTime.now().minusDays(DIAS));
        for (Usuario u : viejas) {
            borradoDatos.borrarTodo(u);
            verificaciones.deleteByUsuarioId(u.getId());
            usuarios.delete(u);
        }
        if (!viejas.isEmpty()) log.info("Borradas {} cuentas sin verificar de más de {} días", viejas.size(), DIAS);
        return viejas.size();
    }
}
