package com.blyp.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;

/** Consulta el nombre y la categoría de un producto por su código de barras en Open Food Facts. */
@Component
public class OpenFoodFactsClient {

    private static final Logger log = LoggerFactory.getLogger(OpenFoodFactsClient.class);
    private static final String CAMPOS = "product_name_es,product_name,generic_name_es,brands,categories_tags";

    public record Producto(String nombre, String categoria) {}

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
    private final ObjectMapper mapper;

    public OpenFoodFactsClient(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    /** {@code codigo} debe venir ya validado (solo dígitos). */
    public Optional<Producto> buscar(String codigo) {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(
                            "https://world.openfoodfacts.org/api/v2/product/" + codigo + ".json?fields=" + CAMPOS))
                    .timeout(Duration.ofSeconds(6))
                    .header("User-Agent", "Blyp/2.0 (+https://appblyp.com)")
                    .GET().build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() != 200) return Optional.empty();

            JsonNode raiz = mapper.readTree(res.body());
            if (raiz.path("status").asInt() != 1) return Optional.empty();
            JsonNode p = raiz.path("product");

            String nombre = primerTexto(p, "product_name_es", "product_name", "generic_name_es");
            if (nombre == null) return Optional.empty();
            return Optional.of(new Producto(nombre, categoriaEnEspanol(p.path("categories_tags"))));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        } catch (Exception e) {
            log.warn("Open Food Facts no disponible: {}", e.getMessage());
            return Optional.empty();
        }
    }

    private static String primerTexto(JsonNode nodo, String... campos) {
        for (String c : campos) {
            String v = nodo.path(c).asText("").trim();
            if (!v.isEmpty()) return v.length() > 255 ? v.substring(0, 255) : v;
        }
        return null;
    }

    private static String categoriaEnEspanol(JsonNode tags) {
        if (!tags.isArray()) return null;
        String ultima = null;
        for (JsonNode t : tags) {
            String raw = t.asText("");
            if (raw.startsWith("es:")) ultima = raw.substring(3).replace('-', ' ');
        }
        if (ultima == null || ultima.isBlank()) return null;
        String c = Character.toUpperCase(ultima.charAt(0)) + ultima.substring(1);
        return c.length() > 100 ? c.substring(0, 100) : c;
    }
}
