package com.blyp.controller;

import com.blyp.dto.ProductoNeveraDto;
import com.blyp.security.JwtAuthFilter;
import com.blyp.service.NeveraService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(NeveraController.class)
@AutoConfigureMockMvc(addFilters = false)
class NeveraControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean NeveraService neveraService;
    @MockitoBean JwtAuthFilter jwtAuthFilter;

    @Test
    @WithMockUser(username = "test@blyp.com")
    void listar_retorna200_conProductos() throws Exception {
        ProductoNeveraDto p = new ProductoNeveraDto(UUID.randomUUID(), "Leche", new BigDecimal("2"), "Lácteos", null, null, null);
        when(neveraService.listarProductos("test@blyp.com")).thenReturn(List.of(p));

        mockMvc.perform(get("/api/nevera"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombre").value("Leche"))
                .andExpect(jsonPath("$[0].cantidad").value(2));
    }

    @Test
    @WithMockUser(username = "test@blyp.com")
    void listar_retorna200_conListaVacia() throws Exception {
        when(neveraService.listarProductos("test@blyp.com")).thenReturn(List.of());

        mockMvc.perform(get("/api/nevera"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    @WithMockUser(username = "test@blyp.com")
    void añadir_retorna201_conDatosValidos() throws Exception {
        ProductoNeveraDto p = new ProductoNeveraDto(UUID.randomUUID(), "Pan", BigDecimal.ONE, null, null, null, null);
        when(neveraService.añadirProducto(eq("test@blyp.com"), any())).thenReturn(p);

        mockMvc.perform(post("/api/nevera/productos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Pan","cantidad":1}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Pan"));
    }

    @Test
    @WithMockUser(username = "test@blyp.com")
    void añadir_retorna400_sinNombre() throws Exception {
        mockMvc.perform(post("/api/nevera/productos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"cantidad":1}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "test@blyp.com")
    void editar_retorna200_conDatosValidos() throws Exception {
        UUID id = UUID.randomUUID();
        ProductoNeveraDto p = new ProductoNeveraDto(id, "Leche", new BigDecimal("3"), null, null, null, null);
        when(neveraService.editarProducto(eq("test@blyp.com"), eq(id), any())).thenReturn(p);

        mockMvc.perform(patch("/api/nevera/productos/" + id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"nombre":"Leche","cantidad":3}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cantidad").value(3));
    }

    @Test
    @WithMockUser(username = "test@blyp.com")
    void eliminar_retorna204() throws Exception {
        UUID id = UUID.randomUUID();

        mockMvc.perform(delete("/api/nevera/productos/" + id))
                .andExpect(status().isNoContent());

        verify(neveraService).eliminarProducto("test@blyp.com", id);
    }
}
