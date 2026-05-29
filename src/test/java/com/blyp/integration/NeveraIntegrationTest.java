package com.blyp.integration;

import com.blyp.model.Usuario;
import com.blyp.model.VerificacionEmail;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class NeveraIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UsuarioRepository usuarioRepository;
    @Autowired VerificacionEmailRepository verificacionRepository;
    @MockitoBean EmailService emailService;

    @Test
    void nevera_retorna403_sinToken() throws Exception {
        mockMvc.perform(get("/api/nevera"))
                .andExpect(status().isForbidden());
    }

    @Test
    void nevera_retornaListaVacia_trasRegistroYVerificacion() throws Exception {
        String token = registrarYLogin("nevera1@blyp.com");

        mockMvc.perform(get("/api/nevera")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void añadirProducto_yLuegoListar_devuelveProductoCreado() throws Exception {
        String token = registrarYLogin("nevera2@blyp.com");

        mockMvc.perform(post("/api/nevera/productos")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Leche","cantidad":2}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Leche"));

        mockMvc.perform(get("/api/nevera")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombre").value("Leche"))
                .andExpect(jsonPath("$[0].cantidad").value(2));
    }

    @Test
    void añadirProductoDuplicado_incrementaCantidad() throws Exception {
        String token = registrarYLogin("nevera3@blyp.com");

        mockMvc.perform(post("/api/nevera/productos")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Pan","cantidad":1}
                                """))
                .andExpect(status().isCreated());

        MvcResult result = mockMvc.perform(post("/api/nevera/productos")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Pan","cantidad":2}
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        assertThat(body.path("cantidad").asInt()).isEqualTo(3);
    }

    @Test
    void eliminarProducto_retorna204_yNoAparececEnListado() throws Exception {
        String token = registrarYLogin("nevera4@blyp.com");

        MvcResult addResult = mockMvc.perform(post("/api/nevera/productos")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Yogur","cantidad":3}
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        String id = objectMapper.readTree(addResult.getResponse().getContentAsString()).path("id").asText();

        mockMvc.perform(delete("/api/nevera/productos/" + id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/nevera")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    // ── helpers ───────────────────────────────────────────────────────────────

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

        MvcResult loginResult = mockMvc.perform(post("/api/auth/verificar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"%s","codigo":"%s"}
                                """.formatted(email, v.getCodigo())))
                .andExpect(status().isOk())
                .andReturn();

        return objectMapper.readTree(loginResult.getResponse().getContentAsString())
                .path("token").asText();
    }
}
