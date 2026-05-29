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
class ListasIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UsuarioRepository usuarioRepository;
    @Autowired VerificacionEmailRepository verificacionRepository;
    @MockitoBean EmailService emailService;

    @Test
    void listas_retorna403_sinToken() throws Exception {
        mockMvc.perform(get("/api/listas"))
                .andExpect(status().isForbidden());
    }

    @Test
    void listar_retornaVacio_siNoHayListas() throws Exception {
        String token = registrarYLogin("listas1@blyp.com");

        mockMvc.perform(get("/api/listas")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void crear_yLuegoListar_devuelveLista() throws Exception {
        String token = registrarYLogin("listas2@blyp.com");

        mockMvc.perform(post("/api/listas")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Mercadona","items":[{"nombre":"Leche","cantidad":2}]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Mercadona"))
                .andExpect(jsonPath("$.items[0].nombre").value("Leche"));

        mockMvc.perform(get("/api/listas")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombre").value("Mercadona"));
    }

    @Test
    void eliminar_retorna204_yNoAparececEnListado() throws Exception {
        String token = registrarYLogin("listas3@blyp.com");

        MvcResult createResult = mockMvc.perform(post("/api/listas")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Lidl","items":[]}
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        String id = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .path("id").asText();

        mockMvc.perform(delete("/api/listas/" + id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/listas")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void editar_actualizaNombreEItems() throws Exception {
        String token = registrarYLogin("listas4@blyp.com");

        MvcResult createResult = mockMvc.perform(post("/api/listas")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Original","items":[{"nombre":"Pan","cantidad":1}]}
                                """))
                .andExpect(status().isCreated())
                .andReturn();

        String id = objectMapper.readTree(createResult.getResponse().getContentAsString())
                .path("id").asText();

        MvcResult editResult = mockMvc.perform(put("/api/listas/" + id)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Actualizada","items":[{"nombre":"Leche","cantidad":3}]}
                                """))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode updated = objectMapper.readTree(editResult.getResponse().getContentAsString());
        assertThat(updated.path("nombre").asText()).isEqualTo("Actualizada");
        assertThat(updated.path("items").get(0).path("nombre").asText()).isEqualTo("Leche");
    }

    @Test
    void listaAuto_retornaVacio_siNeveraEstaVacia() throws Exception {
        String token = registrarYLogin("listas5@blyp.com");

        mockMvc.perform(get("/api/listas/auto")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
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
