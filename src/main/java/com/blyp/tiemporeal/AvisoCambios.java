package com.blyp.tiemporeal;

import com.blyp.repository.UsuarioRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * Después de cada cambio que salga bien en la lista o en la despensa (la lista automática depende
 * del stock), avisa a la casa. Se hace aquí, al terminar la petición, cuando los datos ya están
 * guardados, y no en cada servicio.
 */
public class AvisoCambios implements HandlerInterceptor {

    // Se resuelven al usarse: así los tests de controladores (que no cargan la app entera) no los necesitan
    private final ObjectProvider<EventosCompra> eventos;
    private final ObjectProvider<UsuarioRepository> usuarios;

    public AvisoCambios(ObjectProvider<EventosCompra> eventos, ObjectProvider<UsuarioRepository> usuarios) {
        this.eventos = eventos;
        this.usuarios = usuarios;
    }

    static boolean cambiaLaLista(String metodo, String ruta) {
        if ("GET".equals(metodo) || "HEAD".equals(metodo) || "OPTIONS".equals(metodo)) return false;
        return ruta.startsWith("/api/compra/") || ruta.startsWith("/api/despensa");
    }

    @Override
    public void afterCompletion(HttpServletRequest req, HttpServletResponse res, Object handler, Exception ex) {
        if (ex != null || res.getStatus() >= 300 || !cambiaLaLista(req.getMethod(), req.getRequestURI())) return;
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        EventosCompra ev = eventos.getIfAvailable();
        UsuarioRepository repo = usuarios.getIfAvailable();
        if (auth == null || !auth.isAuthenticated() || ev == null || repo == null) return;
        repo.findByEmail(auth.getName()).ifPresent(u -> {
            var casa = u.getHogarDe() != null ? u.getHogarDe() : u.getId();
            String origen = req.getHeader("X-Cliente");
            ev.avisar(casa, origen != null && origen.length() <= 64 ? origen : null);
        });
    }
}
