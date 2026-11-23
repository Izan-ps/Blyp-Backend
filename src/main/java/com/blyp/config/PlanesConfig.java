package com.blyp.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "planes")
public class PlanesConfig {

    private Plan user = new Plan();
    private Plan pro  = new Plan();

    public Plan getUser() { return user; }
    public Plan getPro()  { return pro; }

    public static class Plan {
        private int ticketsMes = 4;
        /** Fotos de la despensa (nevera, armarios…) que se pueden guardar en 12 meses. */
        private int fotosAnio = 2;
        /** Precio tal como se muestra en la web (el cobro real lo define el precio de Stripe). */
        private String precio = "";
        public int getTicketsMes()             { return ticketsMes; }
        public void setTicketsMes(int v)       { this.ticketsMes = v; }
        public int getFotosAnio()              { return fotosAnio; }
        public void setFotosAnio(int v)        { this.fotosAnio = v; }
        public String getPrecio()              { return precio; }
        public void setPrecio(String v)        { this.precio = v; }
    }

    public int getLimiteTickets(String role) {
        if ("ROLE_PRO".equals(role) || "ROLE_ADMIN".equals(role)) return pro.ticketsMes;
        return user.ticketsMes;
    }

    public int getLimiteFotos(String role) {
        if ("ROLE_PRO".equals(role) || "ROLE_ADMIN".equals(role)) return pro.fotosAnio;
        return user.fotosAnio;
    }
}
