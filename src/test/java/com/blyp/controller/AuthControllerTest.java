package com.blyp.controller;

import com.blyp.security.JwtAuthFilter;
import com.blyp.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests funcionales de la capa web de AuthController.
 * addFilters=false desactiva los filtros de seguridad para aislar la validación de @Valid.
 */
@WebMvcTest(AuthController.class)
@AutoConfigureMockMvc(addFilters = false)
class AuthControllerTest {

    @Autowired MockMvc mockMvc;

    @MockitoBean AuthService authService;
    // Necesario para que SecurityConfig pueda instanciarse en el slice de @WebMvcTest
    @MockitoBean JwtAuthFilter jwtAuthFilter;

    @Test
    void register_retorna201_conCuerpoValido() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "Izan",
                                  "email": "test@blyp.com",
                                  "password": "Password1!"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mensaje").exists());
    }

    @Test
    void register_retorna400_siCuerpoEstaVacio() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void register_retorna400_siEmailEsInvalido() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "Izan",
                                  "email": "no-es-un-email",
                                  "password": "Password1!"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void login_retorna400_sinPassword() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "test@blyp.com" }
                                """))
                .andExpect(status().isBadRequest());
    }
}
