package com.blyp.integration;

import com.blyp.model.Usuario;
import com.blyp.model.VerificacionEmail;
import com.blyp.repository.MovimientoRepository;
import com.blyp.repository.UsuarioRepository;
import com.blyp.repository.VerificacionEmailRepository;
import com.blyp.service.EmailService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Flujo completo: entra comida, sale, aparece en la compra, se compra y vuelve a la despensa. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class DespensaIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UsuarioRepository usuarioRepository;
    @Autowired VerificacionEmailRepository verificacionRepository;
    @Autowired MovimientoRepository movimientoRepository;
    @MockitoBean EmailService emailService;

    @Test
    void despensa_retorna403_sinToken() throws Exception {
        mockMvc.perform(get("/api/despensa")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/compra")).andExpect(status().isForbidden());
    }

    @Test
    void entrada_creaProducto_yRepetirSumaCantidad() throws Exception {
        String token = registrarYLogin("entrada@blyp.com");

        enviar(token, "/api/despensa/entradas", """
                {"items":[{"nombre":"leche","cantidad":2,"unidad":"l"}]}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombre").value("Leche"))
                .andExpect(jsonPath("$[0].cantidad").value(2));

        enviar(token, "/api/despensa/entradas", """
                {"origen":"CODIGO","items":[{"nombre":"Leche","cantidad":1}]}""")
                .andExpect(jsonPath("$[0].cantidad").value(3));

        mockMvc.perform(get("/api/despensa").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].unidad").value("l"));
    }

    @Test
    void salida_noBajaDeCero_yElProductoSeQueda() throws Exception {
        String token = registrarYLogin("salida@blyp.com");
        enviar(token, "/api/despensa/entradas", """
                {"items":[{"nombre":"Huevos","cantidad":2}]}""");

        enviar(token, "/api/despensa/salidas", """
                {"items":[{"nombre":"huevos","cantidad":5}]}""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].cantidad").value(0))
                .andExpect(jsonPath("$[0].bajoMinimo").value(true));

        enviar(token, "/api/despensa/salidas", """
                {"items":[{"nombre":"Huevos","cantidad":1}]}""")
                .andExpect(status().isConflict());

        enviar(token, "/api/despensa/salidas", """
                {"items":[{"nombre":"Caviar","cantidad":1}]}""")
                .andExpect(status().isNotFound());
    }

    @Test
    void flujoCompleto_stockBajo_listaAutomatica_terminarCompra() throws Exception {
        String token = registrarYLogin("compra@blyp.com");

        String id = leer(enviar(token, "/api/despensa/entradas", """
                {"items":[{"nombre":"Yogur","cantidad":6}]}""")).get(0).path("id").asText();

        // Mínimo 2, ideal 8
        mockMvc.perform(patch("/api/despensa/productos/" + id)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"stockMinimo":2,"stockIdeal":8}"""))
                .andExpect(status().isOk());

        // Con 6 no está en la lista
        mockMvc.perform(get("/api/compra").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$", hasSize(0)));

        // Salen 4 → quedan 2 → entra en la lista con 6 (hasta 8)
        enviar(token, "/api/despensa/salidas", """
                {"items":[{"productoId":"%s","cantidad":4}]}""".formatted(id));

        // Y uno a mano
        enviar(token, "/api/compra/items", """
                {"nombre":"servilletas","cantidad":1}""");

        JsonNode lista = leer(mockMvc.perform(get("/api/compra").header("Authorization", "Bearer " + token)));
        assertThat(lista).hasSize(2);
        assertThat(lista.get(0).path("tipo").asText()).isEqualTo("auto");
        assertThat(lista.get(0).path("cantidad").asInt()).isEqualTo(6);
        assertThat(lista.get(1).path("tipo").asText()).isEqualTo("manual");
        assertThat(lista.get(1).path("nombre").asText()).isEqualTo("Servilletas");

        String autoId = lista.get(0).path("id").asText();
        String manualId = lista.get(1).path("id").asText();

        // Se compra todo
        enviar(token, "/api/compra/finalizar", """
                {"items":[
                  {"itemId":"%s","nombre":"Yogur","cantidad":6},
                  {"itemId":"%s","nombre":"Servilletas","cantidad":1}
                ]}""".formatted(autoId, manualId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/despensa").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$[?(@.nombre=='Yogur')].cantidad").value(contains(8)))
                .andExpect(jsonPath("$[?(@.nombre=='Servilletas')].cantidad").value(contains(1)));

        mockMvc.perform(get("/api/movimientos").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$[?(@.origen=='COMPRA')]", hasSize(2)))
                .andExpect(jsonPath("$[?(@.tipo=='SALIDA')]", hasSize(1)))
                .andExpect(jsonPath("$[?(@.tipo=='AJUSTE')]", hasSize(0)));

        mockMvc.perform(get("/api/movimientos/resumen").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.productos").value(2))
                .andExpect(jsonPath("$.enLista").value(0))
                .andExpect(jsonPath("$.masConsumidos[0].nombre").value("Yogur"));
    }

    @Test
    void sinCompraAutomatica_noApareceEnLista() throws Exception {
        String token = registrarYLogin("noauto@blyp.com");
        String id = leer(enviar(token, "/api/despensa/entradas", """
                {"items":[{"nombre":"Turrón","cantidad":1}]}""")).get(0).path("id").asText();

        mockMvc.perform(patch("/api/despensa/productos/" + id)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"autoCompra":false,"cantidad":0}"""))
                .andExpect(jsonPath("$.bajoMinimo").value(false));

        mockMvc.perform(get("/api/compra").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(get("/api/movimientos?tipo=AJUSTE").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$[0].cantidad").value(-1));
    }

    @Test
    void eliminarCuenta_borraTambienLaDespensaYElHistorial() throws Exception {
        String token = registrarYLogin("borrar@blyp.com");
        enviar(token, "/api/despensa/entradas", """
                {"origen":"TICKET","tienda":"Mercado","items":[{"nombre":"Pan","cantidad":1,"precioUnidad":1.2}]}""");
        enviar(token, "/api/compra/items", """
                {"nombre":"Sal"}""");

        mockMvc.perform(delete("/api/cuenta").header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        assertThat(usuarioRepository.findByEmail("borrar@blyp.com")).isEmpty();
        assertThat(movimientoRepository.count()).isZero();
    }

    @Test
    void otroUsuario_noPuedeTocarMisProductos() throws Exception {
        String mio = registrarYLogin("mio@blyp.com");
        String suyo = registrarYLogin("suyo@blyp.com");
        String id = leer(enviar(mio, "/api/despensa/entradas", """
                {"items":[{"nombre":"Queso","cantidad":1}]}""")).get(0).path("id").asText();

        mockMvc.perform(delete("/api/despensa/productos/" + id).header("Authorization", "Bearer " + suyo))
                .andExpect(status().isNotFound());
    }

    @Test
    void gastosYRecetas_soloParaPro_yGastosSumaLosTickets() throws Exception {
        String token = registrarYLogin("gastos@blyp.com");
        enviar(token, "/api/despensa/entradas", """
                {"origen":"TICKET","tienda":"Mercado","items":[
                  {"nombre":"Pan","cantidad":2,"precioUnidad":1.25,"categoria":"Panadería"},
                  {"nombre":"Leche","cantidad":1,"precioUnidad":0.95,"categoria":"Lácteos"}]}""");

        mockMvc.perform(get("/api/gastos").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());

        Usuario u = usuarioRepository.findByEmail("gastos@blyp.com").orElseThrow();
        u.setRole(com.blyp.model.Role.ROLE_PRO);
        usuarioRepository.save(u);
        // El rol va en el usuario, no en el token: basta con volver a llamar
        mockMvc.perform(get("/api/gastos").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(3.45))
                .andExpect(jsonPath("$.numTickets").value(1))
                .andExpect(jsonPath("$.tiendas[0].tienda").value("Mercado"))
                .andExpect(jsonPath("$.categorias[0].categoria").value("Panadería"));

        mockMvc.perform(get("/api/tickets/uso").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.limite").value(7))
                .andExpect(jsonPath("$.pro").value(true));
    }

    @Test
    void usuarioNuevo_peticionesALaVez_noFallanAlCrearLaDespensa() throws Exception {
        String token = registrarYLogin("concurrente@blyp.com");
        java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(6);
        java.util.List<java.util.concurrent.Future<Integer>> estados = new java.util.ArrayList<>();
        for (int i = 0; i < 6; i++) {
            String url = i % 2 == 0 ? "/api/despensa" : "/api/movimientos/resumen";
            estados.add(pool.submit(() -> mockMvc.perform(get(url).header("Authorization", "Bearer " + token))
                    .andReturn().getResponse().getStatus()));
        }
        for (var f : estados) assertThat(f.get()).isEqualTo(200);
        pool.shutdown();
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private ResultActions enviar(String token, String url, String json) throws Exception {
        return mockMvc.perform(post(url)
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private JsonNode leer(ResultActions r) throws Exception {
        return objectMapper.readTree(r.andReturn().getResponse().getContentAsString());
    }

    private String registrarYLogin(String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Test","email":"%s","password":"Password1!"}
                                """.formatted(email)))
                .andExpect(status().isCreated());

        Usuario usuario = usuarioRepository.findByEmail(email).orElseThrow();
        VerificacionEmail v = verificacionRepository
                .findTopByUsuarioIdOrderByCreadoEnDesc(usuario.getId()).orElseThrow();

        MvcResult login = mockMvc.perform(post("/api/auth/verificar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","codigo":"%s"}
                                """.formatted(email, v.getCodigo())))
                .andExpect(status().isOk())
                .andReturn();

        return objectMapper.readTree(login.getResponse().getContentAsString()).path("token").asText();
    }
}
