package com.blyp.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class NombresProductoTest {

    @Test
    void pluralesYTildes_sonElMismoProducto() {
        assertThat(NombresProducto.iguales("Huevos", "huevo")).isTrue();
        assertThat(NombresProducto.iguales("Yogures", "Yogur")).isTrue();
        assertThat(NombresProducto.iguales("Tomates", "Tomate")).isTrue();
        assertThat(NombresProducto.iguales("Limones", "limón")).isTrue();
        assertThat(NombresProducto.iguales("Nueces", "Nuez")).isTrue();
        assertThat(NombresProducto.iguales("Atún", "atun")).isTrue();
        assertThat(NombresProducto.iguales("  Leche  ", "LECHE")).isTrue();
        assertThat(NombresProducto.iguales("Cereales", "cereal")).isTrue();
    }

    @Test
    void productosDistintos_noSeJuntan() {
        assertThat(NombresProducto.iguales("Leche", "Lechuga")).isFalse();
        assertThat(NombresProducto.iguales("Pan", "Pasta")).isFalse();
        assertThat(NombresProducto.iguales("Piña", "Pina")).isFalse();
        assertThat(NombresProducto.iguales("", "")).isFalse();
    }
}
