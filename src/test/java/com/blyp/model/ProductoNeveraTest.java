package com.blyp.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class ProductoNeveraTest {

    private ProductoNevera producto(String cantidad, Integer minimo, Integer ideal) {
        ProductoNevera p = new ProductoNevera();
        p.setCantidad(new BigDecimal(cantidad));
        p.setStockMinimo(minimo);
        p.setStockIdeal(ideal);
        return p;
    }

    @Test
    void sinMinimo_entraCuandoSeAcaba_yPideUno() {
        assertThat(producto("1", null, null).necesitaReponer()).isFalse();
        ProductoNevera agotado = producto("0", null, null);
        assertThat(agotado.necesitaReponer()).isTrue();
        assertThat(agotado.cantidadAReponer()).isEqualByComparingTo("1");
    }

    @Test
    void porEncimaDelMinimo_noSeRepone() {
        assertThat(producto("3", 2, 6).necesitaReponer()).isFalse();
    }

    @Test
    void repone_hastaElIdeal_redondeandoHaciaArriba() {
        ProductoNevera p = producto("0.5", 1, 4);
        assertThat(p.necesitaReponer()).isTrue();
        assertThat(p.cantidadAReponer()).isEqualByComparingTo("4");
    }

    @Test
    void idealMenorQueMinimo_seIgnora() {
        ProductoNevera p = producto("0", 3, 2);
        assertThat(p.cantidadAReponer()).isEqualByComparingTo("4");
    }

    @Test
    void minimoCero_soloEntraCuandoSeAcaba() {
        assertThat(producto("1", 0, null).necesitaReponer()).isFalse();
        assertThat(producto("0", 0, null).necesitaReponer()).isTrue();
    }

    @Test
    void sinCompraAutomatica_nuncaEntra() {
        ProductoNevera p = producto("0", 2, 5);
        p.setAutoCompra(false);
        assertThat(p.necesitaReponer()).isFalse();
    }
}
