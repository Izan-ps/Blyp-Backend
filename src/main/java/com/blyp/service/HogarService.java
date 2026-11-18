package com.blyp.service;

import com.blyp.model.Usuario;
import com.blyp.repository.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Casa compartida: el dueño invita con un código y los demás trabajan sobre su despensa, su lista y su
 * cupo de tickets (uno por casa). Cada uno conserva su cuenta, su contraseña y su perfil.
 */
@Service
public class HogarService {

    /** Personas por casa, contando al dueño. */
    public static final int MAXIMO = 6;
    private static final String LETRAS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UsuarioRepository usuarios;

    public HogarService(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    private Usuario yo(String email) {
        return usuarios.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario no encontrado"));
    }

    private static Map<String, Object> persona(Usuario u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId());
        m.put("nombre", u.getNombre());
        return m;
    }

    /** Estado de la casa para la pantalla de Cuenta. */
    @Transactional(readOnly = true)
    public Map<String, Object> estado(String email) {
        Usuario u = yo(email);
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("maximo", MAXIMO);
        if (u.getHogarDe() != null) {
            Usuario dueno = usuarios.findById(u.getHogarDe()).orElse(null);
            r.put("rol", "miembro");
            r.put("dueno", dueno == null ? null : persona(dueno));
            r.put("miembros", dueno == null ? List.of() : usuarios.findByHogarDe(dueno.getId()).stream().map(HogarService::persona).toList());
            return r;
        }
        List<Usuario> miembros = usuarios.findByHogarDe(u.getId());
        r.put("rol", miembros.isEmpty() ? "solo" : "dueno");
        r.put("codigo", u.getCodigoHogar());
        r.put("miembros", miembros.stream().map(HogarService::persona).toList());
        return r;
    }

    /** Crea (o renueva) el código para invitar. Renovarlo invalida el anterior. */
    @Transactional
    public String invitar(String email) {
        Usuario u = yo(email);
        if (u.getHogarDe() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya compartes la casa de otra persona. Sal de ella para invitar a la tuya.");
        }
        String codigo;
        do {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 8; i++) sb.append(LETRAS.charAt(RANDOM.nextInt(LETRAS.length())));
            codigo = sb.toString();
        } while (usuarios.findByCodigoHogar(codigo).isPresent());
        u.setCodigoHogar(codigo);
        usuarios.save(u);
        return codigo;
    }

    @Transactional
    public void unirse(String email, String codigoIntroducido) {
        Usuario u = yo(email);
        String codigo = codigoIntroducido == null ? "" : codigoIntroducido.trim().toUpperCase().replaceAll("[\\s-]", "");
        Usuario dueno = usuarios.findByCodigoHogar(codigo).filter(d -> !codigo.isEmpty())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ese código no es de ninguna casa. Revísalo."));
        if (dueno.getId().equals(u.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ese es tu propio código: compártelo con quien viva contigo.");
        }
        if (dueno.getHogarDe() != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ese código ya no vale. Pide uno nuevo.");
        }
        if (!usuarios.findByHogarDe(u.getId()).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Otras personas comparten tu casa. Para unirte a otra, primero tienen que salir.");
        }
        if (usuarios.countByHogarDe(dueno.getId()) + 1 >= MAXIMO) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Esa casa ya está completa (" + MAXIMO + " personas).");
        }
        u.setHogarDe(dueno.getId());
        u.setCodigoHogar(null);
        usuarios.save(u);
    }

    /** Deja de compartir: vuelve a su despensa de antes (sigue intacta). */
    @Transactional
    public void salir(String email) {
        Usuario u = yo(email);
        u.setHogarDe(null);
        usuarios.save(u);
    }

    /** El dueño saca a alguien de su casa. */
    @Transactional
    public void quitar(String email, UUID miembroId) {
        Usuario dueno = yo(email);
        Usuario m = usuarios.findById(miembroId)
                .filter(x -> dueno.getId().equals(x.getHogarDe()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Esa persona no comparte tu casa."));
        m.setHogarDe(null);
        usuarios.save(m);
    }

    /** Al borrar una cuenta: quien compartía su casa vuelve a la suya. */
    @Transactional
    public void liberarMiembros(UUID duenoId) {
        for (Usuario m : usuarios.findByHogarDe(duenoId)) {
            m.setHogarDe(null);
            usuarios.save(m);
        }
    }
}
