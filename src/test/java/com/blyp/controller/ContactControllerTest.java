package com.blyp.controller;

import com.blyp.security.JwtAuthFilter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ContactController.class)
@AutoConfigureMockMvc(addFilters = false)
class ContactControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean JwtAuthFilter jwtAuthFilter;

    @Test
    void contacto_retorna200_conDatosValidos() throws Exception {
        mockMvc.perform(post("/api/contacto")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "Izan",
                                  "email": "izan@blyp.com",
                                  "asunto": "Consulta de prueba",
                                  "mensaje": "Este es un mensaje de prueba con más de veinte caracteres."
                                }
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void contacto_retorna400_sinNombre() throws Exception {
        mockMvc.perform(post("/api/contacto")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "izan@blyp.com",
                                  "asunto": "Consulta",
                                  "mensaje": "Este es un mensaje de prueba con más de veinte caracteres."
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void contacto_retorna400_conEmailInvalido() throws Exception {
        mockMvc.perform(post("/api/contacto")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "Izan",
                                  "email": "no-es-un-email",
                                  "asunto": "Consulta",
                                  "mensaje": "Este es un mensaje de prueba con más de veinte caracteres."
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void contacto_retorna400_conMensajeMenorDe20Caracteres() throws Exception {
        mockMvc.perform(post("/api/contacto")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "Izan",
                                  "email": "izan@blyp.com",
                                  "asunto": "Consulta",
                                  "mensaje": "Corto"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void contacto_retorna400_sinAsunto() throws Exception {
        mockMvc.perform(post("/api/contacto")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nombre": "Izan",
                                  "email": "izan@blyp.com",
                                  "mensaje": "Este es un mensaje de prueba con más de veinte caracteres."
                                }
                                """))
                .andExpect(status().isBadRequest());
    }
}
