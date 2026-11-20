package com.blyp.tiemporeal;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

class EventosCompraTest {

    @Test
    void cadaCasaTieneSusConexiones_yHayTope() {
        EventosCompra eventos = new EventosCompra();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        for (int i = 0; i < EventosCompra.MAX_POR_CASA + 5; i++) eventos.suscribir(a);
        eventos.suscribir(b);
        assertThat(eventos.conexiones(a)).isEqualTo(EventosCompra.MAX_POR_CASA);
        assertThat(eventos.conexiones(b)).isEqualTo(1);
    }

    @Test
    void avisar_aUnaCasaSinConexiones_noFalla() {
        EventosCompra eventos = new EventosCompra();
        assertThatCode(() -> eventos.avisar(UUID.randomUUID(), "x")).doesNotThrowAnyException();
        assertThatCode(eventos::latido).doesNotThrowAnyException();
    }

    @Test
    void soloAvisanLosCambiosDeListaODespensa() {
        assertThat(AvisoCambios.cambiaLaLista("POST", "/api/compra/items")).isTrue();
        assertThat(AvisoCambios.cambiaLaLista("DELETE", "/api/compra/items/1")).isTrue();
        assertThat(AvisoCambios.cambiaLaLista("POST", "/api/despensa/salida")).isTrue();
        assertThat(AvisoCambios.cambiaLaLista("GET", "/api/compra/eventos")).isFalse();
        assertThat(AvisoCambios.cambiaLaLista("GET", "/api/compra")).isFalse();
        assertThat(AvisoCambios.cambiaLaLista("POST", "/api/cuenta/toggle-2fa")).isFalse();
    }
}
