package com.blyp.filter;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

@Component
@Order(1)
public class RateLimitFilter extends OncePerRequestFilter {

    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {

        String path  = req.getRequestURI();

        // Tope de tamaño: una foto de ticket (base64) cabe de sobra en 15 MB; el resto de la API en 1 MB.
        // Sin esto, una sola petición enorme podía agotar la memoria del servidor (512 MB en Render).
        long maximo = path.startsWith("/api/tickets/analizar") ? 15_000_000L : 1_000_000L;
        if (req.getContentLengthLong() > maximo) {
            res.setStatus(413);
            res.setContentType("application/json;charset=UTF-8");
            res.getWriter().write("{\"error\":\"El archivo es demasiado grande. Prueba con una foto más ligera.\"}");
            return;
        }

        String group = rateLimitGroup(path);

        if (group == null) {
            chain.doFilter(req, res);
            return;
        }

        String ip     = clientIp(req);
        Bucket bucket = buckets.computeIfAbsent(ip + ":" + group, k -> buildBucket(group));

        if (bucket.tryConsume(1)) {
            chain.doFilter(req, res);
        } else {
            res.setStatus(429);
            res.setContentType("application/json;charset=UTF-8");
            res.getWriter().write("{\"error\":\"Demasiadas solicitudes. Espera unos minutos e inténtalo de nuevo.\"}");
        }
    }

    private String rateLimitGroup(String path) {
        if (path.startsWith("/api/auth/") ||
            path.startsWith("/api/cuenta/solicitar-cambio-password") ||
            path.startsWith("/api/cuenta/cambiar-password") ||
            path.startsWith("/api/hogar/unirse")) return "auth";
        if (path.startsWith("/api/tickets/analizar") ||
            path.startsWith("/api/recetas/"))        return "ia";
        return null;
    }

    private Bucket buildBucket(String group) {
        Bandwidth limit = switch (group) {
            case "ia"       -> Bandwidth.builder().capacity(5).refillGreedy(5, Duration.ofMinutes(1)).build();
            default         -> Bandwidth.builder().capacity(15).refillGreedy(15, Duration.ofMinutes(1)).build();
        };
        return Bucket.builder().addLimit(limit).build();
    }

    /**
     * IP real del cliente. Antes se usaba la PRIMERA de X-Forwarded-For, que la escribe el propio cliente:
     * cambiándola en cada petición se saltaba el límite. Render va detrás de Cloudflare, que pone
     * CF-Connecting-IP (el cliente no puede falsearla); si no está, la ÚLTIMA de X-Forwarded-For,
     * que es la que añade el proxy de delante.
     */
    static String clientIp(HttpServletRequest req) {
        String cf = req.getHeader("CF-Connecting-IP");
        if (cf != null && !cf.isBlank()) return cf.trim();
        String forwarded = req.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            String[] partes = forwarded.split(",");
            return partes[partes.length - 1].trim();
        }
        return req.getRemoteAddr();
    }
}
