package com.blyp.controller;

import com.blyp.security.JwtAuthFilter;
import com.blyp.service.RecetasService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(RecetasController.class)
@AutoConfigureMockMvc(addFilters = false)
class RecetasControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean RecetasService recetasService;
    @MockitoBean JwtAuthFilter jwtAuthFilter;

    @Test
    @WithMockUser(username = "test@blyp.com")
    void generar_retorna200_conMensajeValido() throws Exception {
        when(recetasService.generarReceta(eq("test@blyp.com"), any()))
                .thenReturn(Map.of(
                        "nombre", "Tortilla de patatas",
                        "ingredientes", List.of("3 huevos", "2 patatas"),
                        "elaboracion", "1. Pelar patatas...",
                        "tiempo", "30 minutos"
                ));

        mockMvc.perform(post("/api/recetas/generar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"mensaje":"algo rico con huevos"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Tortilla de patatas"))
                .andExpect(jsonPath("$.tiempo").value("30 minutos"));
    }

    @Test
    @WithMockUser(username = "test@blyp.com")
    void generar_retorna400_conMensajeVacio() throws Exception {
        mockMvc.perform(post("/api/recetas/generar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"mensaje":"   "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    @WithMockUser(username = "test@blyp.com")
    void generar_retorna400_conMensajeSuperior300Caracteres() throws Exception {
        String mensajeLargo = "a".repeat(301);

        mockMvc.perform(post("/api/recetas/generar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mensaje\":\"" + mensajeLargo + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    @WithMockUser(username = "test@blyp.com")
    void generar_retorna400_sinCampomensaje() throws Exception {
        mockMvc.perform(post("/api/recetas/generar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }
}
