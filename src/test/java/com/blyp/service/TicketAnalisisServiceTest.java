package com.blyp.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@ExtendWith(MockitoExtension.class)
class TicketAnalisisServiceTest {

    @InjectMocks TicketAnalisisService ticketAnalisisService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(ticketAnalisisService, "objectMapper", new ObjectMapper());
    }

    @Test
    void analizarTicket_lanza503_cuandoApiKeyEstaVacia() {
        ReflectionTestUtils.setField(ticketAnalisisService, "apiKey", "");

        assertThatThrownBy(() -> ticketAnalisisService.analizarTicket("data:image/jpeg;base64,abc"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode().value()).isEqualTo(503));
    }

    @Test
    void analizarTicket_lanza503_cuandoApiKeyEsNull() {
        ReflectionTestUtils.setField(ticketAnalisisService, "apiKey", null);

        assertThatThrownBy(() -> ticketAnalisisService.analizarTicket("data:image/jpeg;base64,abc"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode().value()).isEqualTo(503));
    }

    @Test
    void analizarTicket_lanzaUnprocessable_cuandoDataUrlNoTieneSemicolon() {
        ReflectionTestUtils.setField(ticketAnalisisService, "apiKey", "valid-key");

        // "data:" presente pero sin ";" ni ","
        assertThatThrownBy(() -> ticketAnalisisService.analizarTicket("data:invalidformat"))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode().value()).isEqualTo(422));
    }

    @Test
    void analizarTicket_lanzaUnprocessable_cuandoMimeTypeNoEsImagenNiPdf() {
        ReflectionTestUtils.setField(ticketAnalisisService, "apiKey", "valid-key");

        // MIME type text/plain: no es imagen ni PDF
        assertThatThrownBy(() -> ticketAnalisisService.analizarTicket("data:text/plain;base64,aGVsbG8="))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode().value()).isEqualTo(422));
    }
}
