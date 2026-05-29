package com.blyp.controller;

import com.blyp.security.JwtAuthFilter;
import com.blyp.service.PagosService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(PagosController.class)
@AutoConfigureMockMvc(addFilters = false)
class PagosControllerTest {

    @Autowired MockMvc mockMvc;
    @MockitoBean PagosService pagosService;
    @MockitoBean JwtAuthFilter jwtAuthFilter;

    @Test
    void webhook_retorna200_cuandoProcesaCorrectamente() throws Exception {
        mockMvc.perform(post("/api/pagos/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Stripe-Signature", "t=123,v1=abc")
                        .content("{}"))
                .andExpect(status().isOk());
    }

    @Test
    void webhook_retorna400_cuandoFirmaEsInvalida() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, "Firma inválida"))
                .when(pagosService).procesarWebhook(any(), any());

        mockMvc.perform(post("/api/pagos/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Stripe-Signature", "firma-invalida")
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "test@blyp.com")
    void crearSesion_retorna503_cuandoStripeNoEstaConfigurado() throws Exception {
        when(pagosService.crearSesion("test@blyp.com"))
                .thenThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Stripe no configurado"));

        mockMvc.perform(post("/api/pagos/crear-sesion"))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    @WithMockUser(username = "test@blyp.com")
    void crearSesion_retorna200_conUrlDeCheckout() throws Exception {
        when(pagosService.crearSesion("test@blyp.com"))
                .thenReturn("https://checkout.stripe.com/pay/cs_test_abc123");

        mockMvc.perform(post("/api/pagos/crear-sesion"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value("https://checkout.stripe.com/pay/cs_test_abc123"));
    }

    @Test
    @WithMockUser(username = "test@blyp.com")
    void cancelar_retorna200_cuandoCancelaCorrectamente() throws Exception {
        mockMvc.perform(post("/api/pagos/cancelar"))
                .andExpect(status().isOk());
    }
}
