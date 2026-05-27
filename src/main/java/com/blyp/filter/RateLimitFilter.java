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
        if (path.startsWith("/api/auth/"))           return "auth";
        if (path.equals("/api/contacto"))            return "contacto";
        if (path.startsWith("/api/tickets/analizar") ||
            path.startsWith("/api/recetas/"))        return "ia";
        return null;
    }

    private Bucket buildBucket(String group) {
        Bandwidth limit = switch (group) {
            case "ia"       -> Bandwidth.builder().capacity(5).refillGreedy(5, Duration.ofMinutes(1)).build();
            case "contacto" -> Bandwidth.builder().capacity(5).refillGreedy(5, Duration.ofMinutes(5)).build();
            default         -> Bandwidth.builder().capacity(15).refillGreedy(15, Duration.ofMinutes(1)).build();
        };
        return Bucket.builder().addLimit(limit).build();
    }

    private String clientIp(HttpServletRequest req) {
        String forwarded = req.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return req.getRemoteAddr();
    }
}
