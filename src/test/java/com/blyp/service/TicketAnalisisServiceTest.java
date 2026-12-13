package com.blyp.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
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

        assertThatThrownBy(() -> ticketAnalisisService.analizarTicket("data:image/jpeg;base64,abc", List.of()))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode().value()).isEqualTo(503));
    }

    @Test
    void analizarTicket_lanza503_cuandoApiKeyEsNull() {
        ReflectionTestUtils.setField(ticketAnalisisService, "apiKey", null);

        assertThatThrownBy(() -> ticketAnalisisService.analizarTicket("data:image/jpeg;base64,abc", List.of()))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode().value()).isEqualTo(503));
    }

    @Test
    void analizarTicket_lanzaUnprocessable_cuandoDataUrlNoTieneSemicolon() {
        ReflectionTestUtils.setField(ticketAnalisisService, "apiKey", "valid-key");

        // "data:" presente pero sin ";" ni ","
        assertThatThrownBy(() -> ticketAnalisisService.analizarTicket("data:invalidformat", List.of()))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode().value()).isEqualTo(422));
    }

    @Test
    void analizarTicket_lanzaUnprocessable_cuandoMimeTypeNoEsImagenNiPdf() {
        ReflectionTestUtils.setField(ticketAnalisisService, "apiKey", "valid-key");

        // MIME type text/plain: no es imagen ni PDF
        assertThatThrownBy(() -> ticketAnalisisService.analizarTicket("data:text/plain;base64,aGVsbG8=", List.of()))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode().value()).isEqualTo(422));
    }

    @Test
    void fotoDespensa_juntaRepetidos_yUsaElNombreQueYaTienes() {
        var items = java.util.List.of(
                java.util.Map.of("nombre", "Huevos", "cantidad", 6, "categoria", "Huevos"),
                java.util.Map.of("nombre", "huevo", "cantidad", 2),
                java.util.Map.of("nombre", "Leche", "cantidad", 3.4),
                java.util.Map.of("nombre", "  ", "cantidad", 1));

        var r = TicketAnalisisService.juntarConDespensa(items, java.util.List.of("Huevo"), 99);

        assertThat(r).hasSize(2);
        assertThat(r.get(0)).containsEntry("nombre", "Huevo").containsEntry("cantidad", 8);
        assertThat(r.get(1)).containsEntry("nombre", "Leche").containsEntry("cantidad", 4);
    }

    @Test
    void esperaRetryAfter_soloSiEsCorta() {
        assertThat(TicketAnalisisService.segundosDeEspera("2.5")).isEqualTo(3);
        assertThat(TicketAnalisisService.segundosDeEspera("0")).isZero();
        assertThat(TicketAnalisisService.segundosDeEspera("40")).isEqualTo(-1);
        assertThat(TicketAnalisisService.segundosDeEspera(null)).isEqualTo(-1);
        assertThat(TicketAnalisisService.segundosDeEspera("Wed, 21 Oct")).isEqualTo(-1);
    }

    @Test
    void dictado_cantidadesAbsurdasSeQuedanEnElTope() {
        var items = java.util.List.of(
                java.util.Map.of("nombre", "Yogur", "cantidad", 500),
                java.util.Map.of("nombre", "Queso", "cantidad", 60),
                java.util.Map.of("nombre", "quesos", "cantidad", 60));

        var r = TicketAnalisisService.juntarConDespensa(items, java.util.List.of(), TicketAnalisisService.MAX_DICTADO);

        assertThat(r.get(0)).containsEntry("cantidad", TicketAnalisisService.MAX_DICTADO);
        assertThat(r.get(1)).containsEntry("nombre", "Queso").containsEntry("cantidad", TicketAnalisisService.MAX_DICTADO);
    }

    @Test
    void dictado_leeElAudioDelNavegador() {
        String b64 = java.util.Base64.getEncoder().encodeToString(new byte[500]);
        var webm = TicketAnalisisService.leerAudio("data:audio/webm;codecs=opus;base64," + b64);
        assertThat(webm.tipo()).isEqualTo("audio/webm");
        assertThat(webm.extension()).isEqualTo("webm");
        assertThat(webm.bytes()).hasSize(500);
        assertThat(TicketAnalisisService.leerAudio("data:audio/mp4;base64," + b64).extension()).isEqualTo("mp4");
        assertThat(TicketAnalisisService.leerAudio(b64).extension()).isEqualTo("webm");
    }

    @Test
    void dictado_rechazaAudioVacioORaro() {
        String b64 = java.util.Base64.getEncoder().encodeToString(new byte[500]);
        assertThatThrownBy(() -> TicketAnalisisService.leerAudio(null)).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> TicketAnalisisService.leerAudio("data:image/png;base64," + b64)).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> TicketAnalisisService.leerAudio("data:audio/webm;base64,%%%")).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> TicketAnalisisService.leerAudio("data:audio/webm;base64,AAAA")).isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void dictado_pistaYNombresDeSuDespensa() {
        assertThat(TicketAnalisisService.pistaVoz(java.util.List.of())).isEmpty();
        assertThat(TicketAnalisisService.pistaVoz(java.util.List.of("Leche sin lactosa", " ", "Huevo")))
                .isEqualTo("Lo que tengo en casa: Leche sin lactosa, Huevo.");
        var muchos = java.util.Collections.nCopies(200, "Producto largo de prueba");
        assertThat(TicketAnalisisService.pistaVoz(muchos).length()).isLessThan(450);
        assertThat(TicketAnalisisService.nombresDictado(java.util.List.of())).isEmpty();
        assertThat(TicketAnalisisService.nombresDictado(java.util.List.of("Huevo", "Huevo"))).contains("Huevo\n");
    }

    @Test
    void dictado_sinIa_es503() {
        ReflectionTestUtils.setField(ticketAnalisisService, "apiKey", "");
        assertThatThrownBy(() -> ticketAnalisisService.analizarDictado(null, "dos quesos", java.util.List.of()))
                .isInstanceOf(ResponseStatusException.class)
                .satisfies(ex -> assertThat(((ResponseStatusException) ex).getStatusCode().value()).isEqualTo(503));
    }

    @Test
    void nombreComun_sinIa_devuelveElNombreOriginal() {
        ReflectionTestUtils.setField(ticketAnalisisService, "apiKey", "");
        assertThat(ticketAnalisisService.nombreComun("Leche entera Pascual 1L", null, java.util.List.of()))
                .isEqualTo("Leche entera Pascual 1L");
    }

    @Test
    void ticket_usaElNombreExactoDeLaDespensa() {
        java.util.Map<String, Object> leido = java.util.Map.of("tienda", "Mercadona", "items", List.of(
                java.util.Map.of("nombre", "huevo", "cantidad", 1, "precio_unidad", 2.1, "categoria", "Huevo"),
                java.util.Map.of("nombre", "Pan", "cantidad", 1, "precio_unidad", 0.9, "categoria", "Pan")));
        var r = TicketAnalisisService.usarNombresPropios(leido, List.of("Huevos", "Leche sin lactosa"));
        var items = (List<?>) r.get("items");
        assertThat(((java.util.Map<?, ?>) items.get(0)).get("nombre")).isEqualTo("Huevos");
        assertThat(((java.util.Map<?, ?>) items.get(0)).get("precio_unidad")).isEqualTo(2.1);
        assertThat(((java.util.Map<?, ?>) items.get(1)).get("nombre")).isEqualTo("Pan");
        assertThat(r.get("tienda")).isEqualTo("Mercadona");
    }

    @Test
    void ticket_sinDespensaNoCambiaNadaNiAnadeTextoAlPrompt() {
        java.util.Map<String, Object> leido = java.util.Map.of("items", List.of(java.util.Map.of("nombre", "Leche")));
        assertThat(TicketAnalisisService.usarNombresPropios(leido, List.of())).isSameAs(leido);
        assertThat(TicketAnalisisService.seccionNombres(List.of())).isEmpty();
    }

    @Test
    void ticket_elPromptLlevaLosNombresDeLaDespensaSinRepetirNiPasarse() {
        String seccion = TicketAnalisisService.seccionNombres(List.of("Pechuga de pollo", "Leche sin lactosa", "Pechuga de pollo", " "));
        assertThat(seccion).contains("Pechuga de pollo, Leche sin lactosa").contains("prioridad");
        assertThat(seccion.indexOf("Pechuga de pollo")).isEqualTo(seccion.lastIndexOf("Pechuga de pollo, "));
        String largo = "x".repeat(200);
        assertThat(TicketAnalisisService.seccionNombres(List.of(largo))).doesNotContain(largo).contains("x".repeat(60));
    }

    @Test
    void groq_cuerpoSoloTextoVaComoTextoPlanoYConRazonamientoBajo() {
        var c = TicketAnalisisService.cuerpo("openai/gpt-oss-120b",
                List.of(java.util.Map.of("type", "text", "text", "Hola JSON")), 4096, 0);
        var msg = (java.util.Map<?, ?>) ((List<?>) c.get("messages")).get(0);
        assertThat(msg.get("content")).isEqualTo("Hola JSON");
        assertThat(c.get("reasoning_effort")).isEqualTo("low");
        assertThat(c.get("include_reasoning")).isEqualTo(false);
        assertThat(c).containsKey("response_format").doesNotContainKey("reasoning_format");
    }

    @Test
    void groq_cuerpoConImagenParaQwenSinRazonar() {
        List<java.util.Map<String, Object>> partes = List.of(
                java.util.Map.of("type", "image_url", "image_url", java.util.Map.of("url", "data:image/jpeg;base64,abc")),
                java.util.Map.of("type", "text", "text", "Lee JSON"));
        var c = TicketAnalisisService.cuerpo("qwen/qwen3.8-27b", partes, 4096, 0);
        var msg = (java.util.Map<?, ?>) ((List<?>) c.get("messages")).get(0);
        assertThat(msg.get("content")).isEqualTo(partes);
        assertThat(c.get("reasoning_effort")).isEqualTo("none");
        assertThat(c.get("reasoning_format")).isEqualTo("hidden");
    }

    @Test
    void groq_losReintentosQuitanParametros() {
        var partes = List.of(java.util.Map.<String, Object>of("type", "text", "text", "x"));
        assertThat(TicketAnalisisService.cuerpo("qwen/qwen3.8-27b", partes, 100, 1))
                .doesNotContainKey("reasoning_effort").containsEntry("reasoning_format", "hidden");
        assertThat(TicketAnalisisService.cuerpo("qwen/qwen3.8-27b", partes, 100, 2))
                .doesNotContainKeys("reasoning_effort", "reasoning_format", "response_format");
    }

    @Test
    void groq_quitaElRazonamientoEntreEtiquetas() {
        assertThat(TicketAnalisisService.sinRazonamiento("<think>a {b}\nc</think>\n{\"items\":[]}"))
                .isEqualTo("{\"items\":[]}");
    }
}
