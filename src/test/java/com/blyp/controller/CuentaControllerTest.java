package com.blyp.controller;

import com.blyp.dto.PerfilDto;
import com.blyp.security.JwtAuthFilter;
import com.blyp.service.CuentaService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(CuentaController.class)
@AutoConfigureMockMvc(addFilters = false)
class CuentaControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean CuentaService cuentaService;
    @MockitoBean JwtAuthFilter jwtAuthFilter;

    @Test
    @WithMockUser(username = "test@blyp.com")
    void getPerfil_retorna200_conDatosDelUsuario() throws Exception {
        PerfilDto perfil = new PerfilDto("Izan", "test@blyp.com", LocalDateTime.now(), false, false, null);
        when(cuentaService.getPerfil("test@blyp.com")).thenReturn(perfil);

        mockMvc.perform(get("/api/cuenta/perfil"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("test@blyp.com"))
                .andExpect(jsonPath("$.nombre").value("Izan"));
    }

    @Test
    @WithMockUser(username = "test@blyp.com")
    void toggle2fa_retorna200_conNuevoEstado() throws Exception {
        when(cuentaService.toggle2fa("test@blyp.com")).thenReturn(true);

        mockMvc.perform(post("/api/cuenta/toggle-2fa"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.has2fa").value(true));
    }

    @Test
    @WithMockUser(username = "test@blyp.com")
    void solicitarCambio_retorna200_conMensaje() throws Exception {
        mockMvc.perform(post("/api/cuenta/solicitar-cambio-password"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensaje").exists());

        verify(cuentaService).solicitarCambioPassword("test@blyp.com");
    }

    @Test
    @WithMockUser(username = "test@blyp.com")
    void cambiarPassword_retorna200_conDatosValidos() throws Exception {
        mockMvc.perform(post("/api/cuenta/cambiar-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"codigo":"123456","nuevaPassword":"NuevoPas1!"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mensaje").exists());

        verify(cuentaService).cambiarPassword("test@blyp.com", "123456", "NuevoPas1!");
    }

    @Test
    @WithMockUser(username = "test@blyp.com")
    void eliminarCuenta_retorna204() throws Exception {
        mockMvc.perform(delete("/api/cuenta"))
                .andExpect(status().isNoContent());

        verify(cuentaService).eliminarCuenta("test@blyp.com");
    }
}
