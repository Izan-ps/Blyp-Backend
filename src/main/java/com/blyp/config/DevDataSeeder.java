package com.blyp.config;

import com.blyp.model.*;
import com.blyp.repository.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Solo en desarrollo: crea un usuario verificado con una despensa de ejemplo
 * y algo de historial para poder probar la app sin registrarse.
 */
@Component
@Profile("dev")
public class DevDataSeeder implements CommandLineRunner {

    static final String EMAIL = "a@gmail.com";

    private final UsuarioRepository usuarios;
    private final NeveraRepository neveras;
    private final ProductoNeveraRepository productos;
    private final MovimientoRepository movimientos;
    private final ItemCompraRepository itemsCompra;
    private final TicketRepository tickets;
    private final ItemTicketRepository itemsTicket;
    private final PasswordEncoder passwordEncoder;

    public DevDataSeeder(UsuarioRepository usuarios, NeveraRepository neveras, ProductoNeveraRepository productos,
                         MovimientoRepository movimientos, ItemCompraRepository itemsCompra,
                         TicketRepository tickets, ItemTicketRepository itemsTicket,
                         PasswordEncoder passwordEncoder) {
        this.tickets = tickets;
        this.itemsTicket = itemsTicket;
        this.usuarios = usuarios;
        this.neveras = neveras;
        this.productos = productos;
        this.movimientos = movimientos;
        this.itemsCompra = itemsCompra;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (usuarios.findByEmail("b@gmail.com").isEmpty()) {
            // Usuario gratuito y sin datos, para ver la app como alguien que acaba de llegar
            Usuario libre = new Usuario();
            libre.setNombre("Prueba");
            libre.setEmail("b@gmail.com");
            libre.setPasswordHash(passwordEncoder.encode("Demo-Blyp-2026"));
            libre.setRole(Role.ROLE_USER);
            libre.setVerificado(true);
            usuarios.save(libre);
        }
        if (usuarios.findByEmail(EMAIL).isPresent()) return;

        Usuario u = new Usuario();
        u.setNombre("Izan");
        u.setEmail(EMAIL);
        u.setPasswordHash(passwordEncoder.encode("Demo-Blyp-2026"));
        u.setRole(Role.ROLE_PRO);
        u.setVerificado(true);
        usuarios.save(u);

        Nevera n = new Nevera();
        n.setUsuario(u);
        neveras.save(n);

        // nombre, cantidad, unidad, categoría, mínimo, ideal
        Object[][] base = {
                {"Leche", 2, "l", "Lácteos", 2, 6},
                {"Huevos", 4, "ud", "Huevos", 6, 12},
                {"Yogur natural", 3, "ud", "Lácteos", 2, 8},
                {"Pan de molde", 1, "paquete", "Panadería", 1, 2},
                {"Tomate", 5, "ud", "Fruta y verdura", 3, 8},
                {"Plátano", 0, "ud", "Fruta y verdura", 2, 6},
                {"Pasta", 3, "paquete", "Despensa", 1, 3},
                {"Arroz", 1, "kg", "Despensa", 1, 2},
                {"Aceite de oliva", 1, "l", "Despensa", 1, 2},
                {"Atún en lata", 6, "ud", "Conservas", 3, 6},
                {"Pechuga de pollo", 0, "bandeja", "Carne y pescado", 1, 2},
                {"Queso fresco", 1, "ud", "Lácteos", 1, 2},
                {"Café molido", 2, "paquete", "Desayuno", 1, 2},
                {"Agua mineral", 8, "botella", "Bebidas", 4, 12},
        };
        LocalDateTime ahora = LocalDateTime.now();
        int i = 0;
        for (Object[] f : base) {
            ProductoNevera p = new ProductoNevera();
            p.setNevera(n);
            p.setNombre((String) f[0]);
            p.setCantidad(BigDecimal.valueOf((Integer) f[1]));
            p.setUnidad((String) f[2]);
            p.setCategoria((String) f[3]);
            p.setStockMinimo((Integer) f[4]);
            p.setStockIdeal((Integer) f[5]);
            productos.save(p);

            int ideal = (Integer) f[5];
            int actual = (Integer) f[1];
            Movimiento entrada = Movimiento.de(u, p, Movimiento.Tipo.ENTRADA,
                    i % 3 == 0 ? Movimiento.Origen.TICKET : Movimiento.Origen.COMPRA, BigDecimal.valueOf(ideal));
            entrada.setFecha(ahora.minusDays(6).withHour(18).withMinute(10 + i));
            movimientos.save(entrada);
            if (ideal > actual) {
                Movimiento salida = Movimiento.de(u, p, Movimiento.Tipo.SALIDA, Movimiento.Origen.MANUAL,
                        BigDecimal.valueOf(ideal - actual));
                salida.setFecha(ahora.minusDays(i % 5).withHour(8 + i % 12).withMinute(5 * (i % 10)));
                movimientos.save(salida);
            }
            i++;
        }

        // Tickets con precio para que Gastos tenga datos (este mes y el anterior)
        Object[][] compras = {
                {0, "Mercadona", new Object[][]{{"Leche", 6, "0.95", "Lácteos"}, {"Huevos", 1, "2.60", "Huevos"}, {"Tomate", 8, "0.45", "Fruta y verdura"}, {"Pasta", 3, "1.10", "Despensa"}}},
                {3, "Lidl", new Object[][]{{"Atún en lata", 6, "0.89", "Conservas"}, {"Café molido", 2, "3.49", "Desayuno"}, {"Yogur natural", 8, "0.35", "Lácteos"}}},
                {9, "Frutería Ana", new Object[][]{{"Plátano", 6, "0.30", "Fruta y verdura"}, {"Tomate", 4, "0.50", "Fruta y verdura"}}},
                {33, "Mercadona", new Object[][]{{"Aceite de oliva", 2, "8.95", "Despensa"}, {"Leche", 6, "0.95", "Lácteos"}, {"Pechuga de pollo", 2, "4.20", "Carne y pescado"}}},
        };
        for (Object[] c : compras) {
            Ticket t = new Ticket();
            t.setUsuario(u);
            t.setFecha(java.time.LocalDate.now().minusDays((Integer) c[0]));
            t.setTienda((String) c[1]);
            tickets.save(t);
            for (Object[] l : (Object[][]) c[2]) {
                ItemTicket it = new ItemTicket();
                it.setTicket(t);
                it.setNombre((String) l[0]);
                it.setCantidad((Integer) l[1]);
                it.setPrecioUnidad(new BigDecimal((String) l[2]));
                it.setCategoria((String) l[3]);
                itemsTicket.save(it);
            }
        }

        ItemCompra extra = new ItemCompra();
        extra.setUsuario(u);
        extra.setNombre("Papel de horno");
        extra.setCantidad(1);
        itemsCompra.save(extra);

        System.out.println(">>> [DEV] Usuario de prueba con despensa de ejemplo: " + EMAIL);
    }
}
