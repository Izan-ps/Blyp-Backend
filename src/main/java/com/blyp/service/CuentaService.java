package com.blyp.service;

import com.blyp.application.port.in.PagosUseCase;
import com.blyp.dto.PerfilDto;
import com.blyp.model.Usuario;
import com.blyp.model.VerificacionEmail;
import com.blyp.repository.UsuarioRepository;
import com.blyp.repository.VerificacionEmailRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.LocalDateTime;

@Service
public class CuentaService implements com.blyp.application.port.in.CuentaUseCase {

    private final UsuarioRepository usuarioRepository;
    private final VerificacionEmailRepository verificacionRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final BorradoDatos borradoDatos;
    private final PagosUseCase pagos;
    private final ComprobadorCodigo comprobador;

    private static final SecureRandom RANDOM = new SecureRandom();

    public CuentaService(UsuarioRepository usuarioRepository,
                         VerificacionEmailRepository verificacionRepository,
                         PasswordEncoder passwordEncoder,
                         EmailService emailService,
                         BorradoDatos borradoDatos,
                         PagosUseCase pagos) {
        this.usuarioRepository    = usuarioRepository;
        this.verificacionRepository = verificacionRepository;
        this.passwordEncoder      = passwordEncoder;
        this.emailService         = emailService;
        this.borradoDatos         = borradoDatos;
        this.pagos                = pagos;
        this.comprobador          = new ComprobadorCodigo(verificacionRepository);
    }

    /** Devuelve el DTO de perfil del usuario con el email indicado. */
    public PerfilDto getPerfil(String email) {
        Usuario u = getUsuario(email);
        // Si comparte la casa de alguien Pro, se le muestra como Pro
        if (u.getHogarDe() != null) usuarioRepository.findById(u.getHogarDe()).ifPresent(d -> u.setProPorHogar(d.isPro()));
        return new PerfilDto(u.getNombre(), u.getEmail(), u.getCreatedAt(), u.isPro(), u.isHas2fa());
    }

    /** Alterna el estado del 2FA del usuario y devuelve el nuevo estado. */
    @Transactional
    public boolean toggle2fa(String email) {
        Usuario usuario = getUsuario(email);
        usuario.setHas2fa(!usuario.isHas2fa());
        usuarioRepository.save(usuario);
        return usuario.isHas2fa();
    }

    /** Envía un código de 6 dígitos al email del usuario para autorizar el cambio de contraseña. */
    @Transactional
    public void solicitarCambioPassword(String email) {
        Usuario usuario = getUsuario(email);
        String codigo = String.format("%06d", RANDOM.nextInt(1_000_000));
        VerificacionEmail v = new VerificacionEmail();
        v.setUsuario(usuario);
        v.setCodigo(codigo);
        v.setExpiraEn(LocalDateTime.now().plusMinutes(10));
        verificacionRepository.save(v);
        emailService.enviarCodigoCambioPassword(email, usuario.getNombre(), codigo);
    }

    /** Valida el código recibido y actualiza el hash de la contraseña. */
    @Transactional(noRollbackFor = ResponseStatusException.class)
    public void cambiarPassword(String email, String codigo, String nuevaPassword) {
        Usuario usuario = getUsuario(email);

        VerificacionEmail v = verificacionRepository
                .findTopByUsuarioIdOrderByCreadoEnDesc(usuario.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "No hay código pendiente"));

        comprobador.comprobar(v, codigo, "El código ha caducado. Solicita uno nuevo.");
        usuario.setPasswordHash(passwordEncoder.encode(nuevaPassword));
        // Las sesiones abiertas antes del cambio (otro móvil, alguien que se la sabía) dejan de valer
        usuario.setSesionesDesde(LocalDateTime.now().withNano(0));
        usuarioRepository.save(usuario);
    }

    /** Elimina permanentemente el usuario y todos sus registros de verificación. */
    @Transactional
    public void eliminarCuenta(String email) {
        Usuario usuario = getUsuario(email);
        // Antes de borrar nada, se cancela la suscripción Pro: si no, Stripe seguiría cobrando
        // a alguien que ya no tiene cuenta. Si Stripe falla, no se borra y se pide reintentar.
        if (pagos != null && usuario.getStripeSubscriptionId() != null) {
            try {
                pagos.cancelarSuscripcion(email);
            } catch (Exception e) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "No hemos podido cancelar tu suscripción Pro. Inténtalo de nuevo en unos minutos.");
            }
        }
        // Quien compartía su casa vuelve a la suya
        for (Usuario m : usuarioRepository.findByHogarDe(usuario.getId())) { m.setHogarDe(null); usuarioRepository.save(m); }
        borradoDatos.borrarTodo(usuario);
        verificacionRepository.deleteByUsuarioId(usuario.getId());
        usuarioRepository.delete(usuario);
    }

    private Usuario getUsuario(String email) {
        return usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario no encontrado"));
    }
}
