package com.blyp.controller;

import com.blyp.dto.ListaDto;
import com.blyp.security.JwtAuthFilter;
import com.blyp.service.ListaService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ListaController.class)
@AutoConfigureMockMvc(addFilters = false)
class ListaControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean ListaService listaService;
    @MockitoBean JwtAuthFilter jwtAuthFilter;

    @Test
    @WithMockUser(username = "test@blyp.com")
    void listar_retorna200_conListas() throws Exception {
        ListaDto lista = new ListaDto(UUID.randomUUID(), "Compra semanal", List.of(), LocalDateTime.now(), LocalDateTime.now());
        when(listaService.listar("test@blyp.com")).thenReturn(List.of(lista));

        mockMvc.perform(get("/api/listas"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombre").value("Compra semanal"));
    }

    @Test
    @WithMockUser(username = "test@blyp.com")
    void crear_retorna201_conDatosValidos() throws Exception {
        ListaDto lista = new ListaDto(UUID.randomUUID(), "Mercadona", List.of(), LocalDateTime.now(), LocalDateTime.now());
        when(listaService.crear(eq("test@blyp.com"), any())).thenReturn(lista);

        mockMvc.perform(post("/api/listas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Mercadona","items":[{"nombre":"Leche","cantidad":2}]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Mercadona"));
    }

    @Test
    @WithMockUser(username = "test@blyp.com")
    void crear_retorna400_sinNombre() throws Exception {
        mockMvc.perform(post("/api/listas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"items":[]}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "test@blyp.com")
    void crear_retorna400_sinItems() throws Exception {
        mockMvc.perform(post("/api/listas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Mercadona"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "test@blyp.com")
    void eliminar_retorna204() throws Exception {
        UUID id = UUID.randomUUID();

        mockMvc.perform(delete("/api/listas/" + id))
                .andExpect(status().isNoContent());

        verify(listaService).eliminar("test@blyp.com", id);
    }

    @Test
    @WithMockUser(username = "test@blyp.com")
    void listaAuto_retorna200_conResultado() throws Exception {
        when(listaService.listaAuto("test@blyp.com"))
                .thenReturn(List.of(Map.of("nombre", "Leche", "cantidad", 2)));

        mockMvc.perform(get("/api/listas/auto"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombre").value("Leche"));
    }
}
