package com.blyp.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import org.springframework.http.client.JdkClientHttpRequestFactory;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;

@Service
public class TicketAnalisisService implements com.blyp.application.port.in.TicketUseCase {

    private static final Logger log = LoggerFactory.getLogger(TicketAnalisisService.class);

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    @Value("${groq.api-key:}")
    private String apiKey;

    /*
     * Modelos de Groq. Groq retira modelos cada pocos meses (llama-3.3-70b y llama-4-scout dejaron de
     * funcionar en verano de 2026), así que se pueden cambiar sin tocar código: GROQ_MODELO_TEXTO,
     * GROQ_MODELO_VISION y GROQ_MODELO_RAPIDO. Lista viva: https://console.groq.com/docs/deprecations
     */
    @Value("${groq.modelo-texto:openai/gpt-oss-120b}")
    private String modeloTexto;

    @Value("${groq.modelo-vision:qwen/qwen3.8-27b}")
    private String modeloVision;

    @Value("${groq.modelo-rapido:openai/gpt-oss-20b}")
    private String modeloRapido;

    /*
     * En el plan gratuito, Groq limita el modelo de visión a ~1000 tokens de respuesta por minuto y
     * cuenta el máximo pedido, no lo que se usa: con 4096 solo pasaba una foto por minuto (y a veces ninguna).
     * Un ticket o una nevera caben de sobra en 1000 tokens de JSON.
     */
    @Value("${groq.max-tokens-vision:1000}")
    private int maxTokensVision;

    /** Lo que ve el usuario si Groq está saturado (sin detalles internos de la cuenta). */
    static final String MENSAJE_SATURADO = "Ahora mismo hay muchas fotos en cola. Vuelve a intentarlo en un minuto.";

    private static final String TEXT_PROMPT =
        "Analiza el siguiente texto de un ticket de compra español.\n\n" +
        "CRITERIO DE INCLUSIÓN: incluye SOLO los productos que una persona come o bebe directamente. " +
        "Es decir: frutas, verduras, carnes, pescados, lácteos, huevos, pan, pasta, arroz, legumbres, conservas, " +
        "aceites, condimentos, especias, snacks, dulces, bebidas (agua, zumo, leche, refrescos, vino, cerveza…).\n\n" +
        "PREGUNTA DE VERIFICACIÓN: antes de incluir cada producto, pregúntate '¿se mete en la boca para comer o beber?' " +
        "Si la respuesta es NO, EXCLÚYELO sin excepción.\n\n" +
        "EXCLUYE SIEMPRE — estos productos NUNCA son comestibles:\n" +
        "- Gel de baño, gel de ducha, jabón corporal → NO son comida\n" +
        "- Colonia, perfume, desodorante, crema → NO son comida\n" +
        "- Champú, acondicionador, mascarilla capilar → NO son comida\n" +
        "- Detergente, suavizante, lejía, limpiador → NO son comida\n" +
        "- Papel higiénico, toallitas, compresas, pañales → NO son comida\n" +
        "- Rollo de cocina, papel de cocina, papel de aluminio, film → NO son comida\n" +
        "- Bolsa de basura, bolsa de supermercado, bolsa reutilizable → NO son comida\n" +
        "- Tabaco, pilas, prensa, revista → NO son comida\n\n" +
        "ABREVIATURAS: los tickets usan nombres truncados. Deduce el producto real. " +
        "Ejemplos: 'R. COCINA' → Rollo de cocina (EXCLUIR); 'B. BASUR' → Bolsa de basura (EXCLUIR); " +
        "'B. EROSKI' → Bolsa Eroski (EXCLUIR); 'CACH. CASC.' → Cacahuete; 'CERV. LAT.' → Cerveza.\n\n" +
        "IDENTIFICACIÓN CORRECTA — errores frecuentes:\n" +
        "- PASTA: las marcas de pasta (Barilla, Garofalo, Gallo, De Cecco…) siempre van acompañadas de " +
        "una forma italiana. Cualquier palabra italiana que nombre una forma de pasta — reconocible porque " +
        "termina en -ale, -ini, -etti, -oni, -ine, -elle, -ette, -elli, -illi, -acci o suena a forma " +
        "italiana (elicoidale, penne, rigatoni, fusilli, spaghetti, farfalle, tagliatelle, orecchiette, " +
        "tortiglioni, sedanini, ditalini…) — es 'Pasta', independientemente de cómo esté escrito o truncado.\n" +
        "- Cebolla, ajo, puerro, chalota → son VERDURAS, no especias → 'Cebolla', 'Ajo', 'Puerro'\n" +
        "- Pan de barra, pan de molde, pan integral, baguette → 'Pan' (NUNCA 'Dulce')\n" +
        "- Solo son 'Dulce': galletas, magdalenas, bizcocho, donuts, croissant, palmera\n" +
        "- Berlina, napolitana, ensaimada → 'Bollería' (no 'Pan' ni 'Dulce')\n\n" +
        "REGLAS DE EXTRACCIÓN:\n" +
        "1. CANTIDAD: el primer número entero de la línea es la cantidad de unidades. " +
        "Ejemplos: '2 ZANAHORIA 1/2 KG 0,89 1,78' → cantidad=2; '2 JUDIA PLANA 1/2 K 1,20 2,40' → cantidad=2. " +
        "Sin número al inicio → cantidad=1. NUNCA uses fracciones ni decimales: cantidad es SIEMPRE entero ≥ 1.\n" +
        "2. PRECIO_UNIDAD: si hay dos precios en la línea (EUROS/UD y EUROS/TOT), el primero es precio_unidad " +
        "(ej: '2 HUEVO M EROSKI 3,10 6,20' → precio_unidad=3,10, NO 6,20).\n" +
        "3. Si cantidad=1 y solo hay un precio, ese es precio_unidad.\n" +
        "4. Productos por peso ('0,520kg 7,49Eu/kg 3,89'): cantidad=1, precio_unidad=importe total (3,89).\n" +
        "5. DESCUENTOS al final ('1 TOMATE FRITO -0,95'): precio_unidad=(EUROS/TOT - |descuento|)÷cantidad.\n" +
        "6. NOMBRE y CATEGORIA (mismo valor para los dos): usa el nombre común del producto en español, " +
        "sin marca, sin variedad botánica, sin adjetivo de calidad. Máximo 2 palabras.\n" +
        "   NIVEL CORRECTO: el nombre que cualquier persona diría en casa ('Lechuga', 'Tomate', 'Leche', 'Yogur', 'Cerveza').\n" +
        "   NUNCA uses palabras de categoría amplia como 'Lácteo', 'Verdura', 'Carne', 'Bebida' — usa el producto concreto.\n" +
        "   NUNCA uses nombres de variedad o cultivar: 'Batavia'→'Lechuga', 'Garofalo'→'Pasta', 'Piel de sapo'→'Melón', 'Angus'→'Ternera'.\n" +
        "   NUNCA uses adjetivos de calidad/procedencia: 'Selección', 'Premium', 'Especial', 'Bio', 'ECO', 'De la abuela'.\n" +
        "   Aplica el MISMO nivel de generalización a todos los productos del ticket.\n" +
        "   Si el ticket tiene abreviaturas, deduce el producto real antes de aplicar esta regla.\n\n" +
        "TIENDA: busca el nombre del supermercado o tienda en el encabezado del ticket. " +
        "Escribe solo el nombre comercial (ej: 'Mercadona', 'Eroski', 'Lidl'). Si no puedes identificarlo, usa null.\n\n" +
        "Responde ÚNICAMENTE con un objeto JSON válido, sin texto, sin markdown. Si no hay alimentos en items, usa [].\n" +
        "Formato: {\"tienda\":\"...\",\"items\":[{\"nombre\":\"...\",\"cantidad\":N,\"precio_unidad\":X.XX,\"categoria\":\"...\"}]}\n\n" +
        "TEXTO DEL TICKET:\n";

    private static final String VISION_PROMPT =
        "Analiza esta imagen de un ticket de compra español.\n\n" +
        "CRITERIO DE INCLUSIÓN: incluye SOLO los productos que una persona come o bebe directamente. " +
        "Es decir: frutas, verduras, carnes, pescados, lácteos, huevos, pan, pasta, arroz, legumbres, conservas, " +
        "aceites, condimentos, especias, snacks, dulces, bebidas (agua, zumo, leche, refrescos, vino, cerveza…).\n\n" +
        "PREGUNTA DE VERIFICACIÓN: antes de incluir cada producto, pregúntate '¿se mete en la boca para comer o beber?' " +
        "Si la respuesta es NO, EXCLÚYELO sin excepción.\n\n" +
        "EXCLUYE SIEMPRE — estos productos NUNCA son comestibles:\n" +
        "- Gel de baño, gel de ducha, jabón corporal → NO son comida\n" +
        "- Colonia, perfume, desodorante, crema → NO son comida\n" +
        "- Champú, acondicionador, mascarilla capilar → NO son comida\n" +
        "- Detergente, suavizante, lejía, limpiador → NO son comida\n" +
        "- Papel higiénico, toallitas, compresas, pañales → NO son comida\n" +
        "- Rollo de cocina, papel de cocina, papel de aluminio, film → NO son comida\n" +
        "- Bolsa de basura, bolsa de supermercado, bolsa reutilizable → NO son comida\n" +
        "- Tabaco, pilas, prensa, revista → NO son comida\n\n" +
        "ABREVIATURAS: los tickets usan nombres truncados. Deduce el producto real. " +
        "Ejemplos: 'R. COCINA' → Rollo de cocina (EXCLUIR); 'B. BASUR' → Bolsa de basura (EXCLUIR); " +
        "'B. EROSKI' → Bolsa Eroski (EXCLUIR); 'CACH. CASC.' → Cacahuete; 'CERV. LAT.' → Cerveza.\n\n" +
        "IDENTIFICACIÓN CORRECTA — errores frecuentes:\n" +
        "- PASTA: las marcas de pasta (Barilla, Garofalo, Gallo, De Cecco…) siempre van acompañadas de " +
        "una forma italiana. Cualquier palabra italiana que nombre una forma de pasta — reconocible porque " +
        "termina en -ale, -ini, -etti, -oni, -ine, -elle, -ette, -elli, -illi, -acci o suena a forma " +
        "italiana (elicoidale, penne, rigatoni, fusilli, spaghetti, farfalle, tagliatelle, orecchiette, " +
        "tortiglioni, sedanini, ditalini…) — es 'Pasta', independientemente de cómo esté escrito o truncado.\n" +
        "- Cebolla, ajo, puerro, chalota → son VERDURAS, no especias → 'Cebolla', 'Ajo', 'Puerro'\n" +
        "- Pan de barra, pan de molde, pan integral, baguette → 'Pan' (NUNCA 'Dulce')\n" +
        "- Solo son 'Dulce': galletas, magdalenas, bizcocho, donuts, croissant, palmera\n" +
        "- Berlina, napolitana, ensaimada → 'Bollería' (no 'Pan' ni 'Dulce')\n\n" +
        "REGLAS DE EXTRACCIÓN:\n" +
        "1. CANTIDAD: el primer número entero de la línea es la cantidad de unidades. " +
        "Ejemplos: '2 ZANAHORIA 1/2 KG ...' → cantidad=2; '2 JUDIA PLANA 1/2 K ...' → cantidad=2. " +
        "Sin número al inicio → cantidad=1. NUNCA uses fracciones ni decimales: cantidad es SIEMPRE entero ≥ 1.\n" +
        "2. PRECIO_UNIDAD: si hay dos precios en la línea, el primero es precio_unidad (nunca el total).\n" +
        "3. Productos por peso: cantidad=1, precio_unidad=importe total de la línea.\n" +
        "4. DESCUENTOS al final del ticket: réstalos del total y recalcula precio_unidad.\n" +
        "5. NOMBRE y CATEGORIA (mismo valor para los dos): usa el nombre común del producto en español, " +
        "sin marca, sin variedad botánica, sin adjetivo de calidad. Máximo 2 palabras.\n" +
        "   NIVEL CORRECTO: el nombre que cualquier persona diría en casa ('Lechuga', 'Tomate', 'Leche', 'Yogur', 'Cerveza').\n" +
        "   NUNCA uses palabras de categoría amplia como 'Lácteo', 'Verdura', 'Carne', 'Bebida' — usa el producto concreto.\n" +
        "   NUNCA uses nombres de variedad o cultivar: 'Batavia'→'Lechuga', 'Garofalo'→'Pasta', 'Piel de sapo'→'Melón', 'Angus'→'Ternera'.\n" +
        "   NUNCA uses adjetivos de calidad/procedencia: 'Selección', 'Premium', 'Especial', 'Bio', 'ECO', 'De la abuela'.\n" +
        "   Aplica el MISMO nivel de generalización a todos los productos del ticket.\n" +
        "   Si el ticket tiene abreviaturas, deduce el producto real antes de aplicar esta regla.\n\n" +
        "TIENDA: busca el nombre del supermercado o tienda en el encabezado del ticket. " +
        "Escribe solo el nombre comercial (ej: 'Mercadona', 'Eroski', 'Lidl'). Si no puedes identificarlo, usa null.\n\n" +
        "Responde ÚNICAMENTE con un objeto JSON válido, sin texto, sin markdown. Si no hay alimentos en items, usa [].\n" +
        "Formato: {\"tienda\":\"...\",\"items\":[{\"nombre\":\"...\",\"cantidad\":N,\"precio_unidad\":X.XX,\"categoria\":\"...\"}]}";

    private static final String DESPENSA_PROMPT =
        "Esta foto es de una nevera, un congelador o un armario de cocina de una casa en España. " +
        "Haz la lista de los alimentos y bebidas que se ven. Recorre la foto entera, balda a balda y también " +
        "las puertas (botellas, tarros, salsas, leche, huevos, fruta, táperes con comida).\n\n" +
        "REGLAS:\n" +
        "1. Solo lo que se ve con claridad. No inventes lo que podría haber detrás ni dentro de cajones cerrados.\n" +
        "2. Solo comida y bebida. Nada de envases vacíos, utensilios, medicinas ni productos de limpieza.\n" +
        "3. NOMBRE: el nombre común que cualquiera diría en casa, sin marca, " +
        "sin variedad y sin adjetivos. Máximo 2 palabras. Ejemplos: 'Central Lechera Semidesnatada'→'Leche', " +
        "'Danone natural'→'Yogur', 'Mahou'→'Cerveza', 'Pechuga de pollo fileteada'→'Pollo'. " +
        "NUNCA uses categorías amplias como 'Lácteo', 'Verdura' o 'Bebida': usa el producto concreto.\n" +
        "4. Si hay varias marcas o tamaños del mismo producto, júntalos en UNA sola línea y suma la cantidad " +
        "(3 bricks de Pascual y 2 de Hacendado → Leche, 5).\n" +
        "5. CANTIDAD: número de envases o piezas que se ven (bricks, botellas, latas, paquetes, tarros, piezas de fruta, huevos). " +
        "Un pack de 4 yogures son 4. Si no puedes contarlos bien, pon una estimación prudente. Entero ≥ 1, nunca kilos ni litros. " +
        "Los números impresos en las etiquetas (gramos, ml, %, precios, lotes) NO son cantidades: cuenta envases.\n\n" +
        "Responde ÚNICAMENTE con un objeto JSON válido, sin texto, sin markdown. Si no ves alimentos, items es [].\n" +
        "Formato: {\"items\":[{\"nombre\":\"...\",\"cantidad\":N}]}";

    /** Tope de unidades de un mismo producto en una foto de la despensa. */
    static final int MAX_POR_FOTO = 24;

    private static final String NOMBRE_PROMPT =
        "Te doy el nombre de un producto de supermercado leído de su código de barras. Devuelve el nombre común " +
        "que se usa en casa, sin marca, sin variedad, sin tamaño y sin adjetivos, máximo 2 palabras " +
        "('Leche entera Central Lechera Asturiana 1L'→'Leche', 'Yogur griego Danone pack 4'→'Yogur', " +
        "'Cerveza Mahou Cinco Estrellas lata'→'Cerveza'). Si en la lista de productos de su despensa hay uno que es lo mismo, " +
        "devuelve ESE nombre exactamente como está escrito.\n" +
        "Responde ÚNICAMENTE con JSON: {\"nombre\":\"...\"}\n\n";

    /** Cliente con tiempos cortos para lo que se espera con la cámara abierta (nombre de un código). */
    private final RestClient rapido;

    public TicketAnalisisService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.restClient = RestClient.builder()
                .baseUrl("https://api.groq.com")
                .build();
        HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.rapido = RestClient.builder()
                .baseUrl("https://api.groq.com")
                .requestFactory(factory)
                .build();
    }

    /**
     * Lee una foto de la nevera, el congelador o un armario y devuelve los alimentos que se ven,
     * con nombres de casa («Leche», no la marca) y la cantidad en envases o piezas.
     * Si ya tienes productos con ese nombre, se usa tu forma de escribirlo para que sumen.
     */
    @Override
    public Map<String, Object> analizarDespensa(String imagenBase64, List<String> nombresDespensa) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Servicio de análisis no configurado");
        }
        String dataUrl = imagenBase64;
        if (!imagenBase64.startsWith("data:")) {
            dataUrl = "data:image/jpeg;base64," + imagenBase64;
        } else if (!imagenBase64.startsWith("data:image/") || imagenBase64.indexOf(',') == -1) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Formato no compatible. Sube una foto (JPEG, PNG o WEBP).");
        }
        Map<String, Object> r = callGroq(modeloVision, List.of(
                Map.of("type", "image_url", "image_url", Map.of("url", dataUrl)),
                Map.of("type", "text", "text", DESPENSA_PROMPT)
        ));
        return Map.of("items", juntarConDespensa(r.get("items"), nombresDespensa));
    }

    /**
     * Junta las líneas que son el mismo producto («Huevo» y «Huevos») y, si ya hay uno igual en la
     * despensa, le pone ese nombre. La IA a veces repite producto aunque se le pida que no.
     */
    static List<Map<String, Object>> juntarConDespensa(Object items, List<String> nombresDespensa) {
        Map<String, Map<String, Object>> juntos = new java.util.LinkedHashMap<>();
        if (!(items instanceof List<?> lista)) return List.of();
        for (Object o : lista) {
            if (!(o instanceof Map<?, ?> m) || !(m.get("nombre") instanceof String nombre) || nombre.isBlank()) continue;
            int cantidad = 1;
            if (m.get("cantidad") instanceof Number n) cantidad = Math.max(1, (int) Math.ceil(n.doubleValue()));
            // En una foto de casa no se ven 100 botes de nada: cifras así son números leídos de una etiqueta
            cantidad = Math.min(cantidad, MAX_POR_FOTO);
            String clave = NombresProducto.clave(nombre);
            String nombreFinal = nombre.trim();
            for (String propio : nombresDespensa) {
                if (NombresProducto.clave(propio).equals(clave)) { nombreFinal = propio; break; }
            }
            Object categoria = m.get("categoria") instanceof String c && !c.isBlank() ? c.trim() : nombreFinal;
            Map<String, Object> previa = juntos.get(clave);
            if (previa == null) {
                Map<String, Object> linea = new java.util.HashMap<>();
                linea.put("nombre", nombreFinal);
                linea.put("cantidad", cantidad);
                linea.put("categoria", categoria);
                juntos.put(clave, linea);
            } else {
                previa.put("cantidad", Math.min(MAX_POR_FOTO, (Integer) previa.get("cantidad") + cantidad));
            }
        }
        return List.copyOf(juntos.values());
    }

    /**
     * Nombre de casa para un producto leído por código de barras («Leche entera Central Lechera 1L» → «Leche»),
     * reutilizando el nombre de la despensa si es lo mismo. Si la IA no está o tarda, devuelve el nombre tal cual.
     */
    @Override
    public String nombreComun(String nombreProducto, String categoria, List<String> nombresDespensa) {
        if (apiKey == null || apiKey.isBlank() || nombreProducto == null || nombreProducto.isBlank()) return nombreProducto;
        try {
            String texto = NOMBRE_PROMPT +
                    "Producto: " + nombreProducto + (categoria != null ? " (categoría: " + categoria + ")" : "") + "\n" +
                    "Productos de su despensa: " + String.join(", ", nombresDespensa.stream().limit(300).toList());
            String contenido = completar(rapido, modeloRapido, List.of(Map.of("type", "text", "text", texto)), 400);
            int start = contenido.indexOf('{');
            int end = contenido.lastIndexOf('}') + 1;
            if (start == -1 || end == 0) return nombreProducto;
            Object nombre = objectMapper.readValue(contenido.substring(start, end), Map.class).get("nombre");
            if (nombre instanceof String n && !n.isBlank() && n.length() <= 60) {
                String limpio = n.trim();
                for (String propio : nombresDespensa) {
                    if (NombresProducto.iguales(propio, limpio)) return propio;
                }
                return limpio;
            }
        } catch (Exception e) {
            log.warn("No se pudo simplificar el nombre del código: {}", e.getMessage());
        }
        return nombreProducto;
    }

    /**
     * Extrae productos, precios y nombre de tienda de una imagen o PDF de ticket codificado en base64, usando Groq.
     * Si un producto del ticket ya está en la despensa (aunque allí tenga un nombre más concreto, como
     * «Pechuga de pollo» o «Leche sin lactosa»), se devuelve con ese nombre para que sume al mismo.
     */
    @Override
    public Map<String, Object> analizarTicket(String imagenBase64, List<String> nombresDespensa) {
        List<String> propios = nombresDespensa == null ? List.of() : nombresDespensa;
        return usarNombresPropios(leerTicket(imagenBase64, seccionNombres(propios)), propios);
    }

    private Map<String, Object> leerTicket(String imagenBase64, String seccionNombres) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Servicio de análisis no configurado");
        }

        String mimeType   = "image/jpeg";
        String base64Data = imagenBase64;
        if (imagenBase64.startsWith("data:")) {
            int semi  = imagenBase64.indexOf(';');
            int comma = imagenBase64.indexOf(',');
            if (semi == -1 || comma == -1) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "Formato de imagen inválido. Sube una foto del ticket (JPEG, PNG, WEBP o PDF).");
            }
            mimeType   = imagenBase64.substring(5, semi);
            base64Data = imagenBase64.substring(comma + 1);
        }

        if ("application/pdf".equals(mimeType)) {
            String texto = extractPdfText(base64Data);
            if (texto != null && texto.length() > 50) {
                log.debug("PDF con texto extraído ({} chars), usando prompt de texto", texto.length());
                String prompt = TEXT_PROMPT.replace("TEXTO DEL TICKET:\n", seccionNombres + "TEXTO DEL TICKET:\n");
                return callGroq(modeloTexto, List.of(Map.of("type", "text", "text", prompt + texto)));
            }
            log.debug("PDF sin texto extraíble, convirtiendo a imagen");
            base64Data = pdfFirstPageToJpeg(base64Data);
            mimeType   = "image/jpeg";
        }

        if (!mimeType.startsWith("image/")) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Formato no compatible. Sube una foto del ticket (JPEG, PNG, WEBP o PDF).");
        }

        String dataUrl = "data:" + mimeType + ";base64," + base64Data;
        return callGroq(modeloVision, List.of(
                Map.of("type", "image_url", "image_url", Map.of("url", dataUrl)),
                Map.of("type", "text", "text", VISION_PROMPT + "\n\n" + seccionNombres)
        ));
    }

    /** Parte del prompt con los productos que ya tiene: tienen prioridad sobre el nombre genérico. */
    static String seccionNombres(List<String> nombresDespensa) {
        List<String> nombres = nombresDespensa.stream()
                .filter(n -> n != null && !n.isBlank())
                .map(n -> n.trim().length() > 60 ? n.trim().substring(0, 60) : n.trim())
                .distinct().limit(300).toList();
        if (nombres.isEmpty()) return "";
        return "PRODUCTOS QUE YA TIENE EN SU DESPENSA (tienen prioridad sobre la regla 6):\n" +
                String.join(", ", nombres) + "\n" +
                "- Si un producto del ticket es el mismo que uno de esta lista, usa ESE nombre exactamente como está escrito, " +
                "aunque tenga más de 2 palabras ('PECHUGA POLLO' y en la lista está 'Pechuga de pollo' → 'Pechuga de pollo').\n" +
                "- Si la lista distingue variantes, respétalas: con 'Leche' y 'Leche sin lactosa' en la lista, " +
                "'LECHE S/LACT' → 'Leche sin lactosa' y 'LECHE SEMI' → 'Leche'.\n" +
                "- No fuerces parecidos: si no es el mismo producto, aplica la regla 6 como siempre.\n\n";
    }

    /** Pone a cada línea la forma exacta en que el usuario escribe ese producto («huevo» → «Huevos»). */
    @SuppressWarnings("unchecked")
    static Map<String, Object> usarNombresPropios(Map<String, Object> resultado, List<String> nombresDespensa) {
        if (resultado == null || nombresDespensa.isEmpty() || !(resultado.get("items") instanceof List<?> items)) return resultado;
        List<Object> nuevos = new java.util.ArrayList<>();
        for (Object o : items) {
            if (o instanceof Map<?, ?> m && m.get("nombre") instanceof String nombre && !nombre.isBlank()) {
                Map<String, Object> linea = new java.util.HashMap<>((Map<String, Object>) m);
                for (String propio : nombresDespensa) {
                    if (NombresProducto.iguales(propio, nombre)) { linea.put("nombre", propio); break; }
                }
                nuevos.add(linea);
            } else {
                nuevos.add(o);
            }
        }
        Map<String, Object> copia = new java.util.HashMap<>(resultado);
        copia.put("items", nuevos);
        return copia;
    }

    private Map<String, Object> callGroq(String model, List<Map<String, Object>> content) {
        try {
            String text = completar(restClient, model, content, model.equals(modeloVision) ? maxTokensVision : 4096);
            int start = text.indexOf('{');
            int end   = text.lastIndexOf('}') + 1;
            if (start == -1 || end == 0) {
                Map<String, Object> vacio = new java.util.HashMap<>();
                vacio.put("tienda", null);
                vacio.put("items", List.of());
                return vacio;
            }
            return objectMapper.readValue(
                    text.substring(start, end),
                    new TypeReference<Map<String, Object>>() {}
            );
        } catch (ResponseStatusException rse) {
            throw rse;
        } catch (RestClientResponseException rce) {
            log.error("Groq API error {}: {}", rce.getStatusCode(), rce.getResponseBodyAsString());
            if (rce.getStatusCode().value() == 429) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, MENSAJE_SATURADO);
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, extractErrorMessage(rce.getResponseBodyAsString()));
        } catch (Exception e) {
            log.error("Error llamando a Groq API: {}", e.getMessage(), e);
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,
                    e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    /**
     * Pide una respuesta a Groq y devuelve el texto sin el razonamiento del modelo.
     * Los modelos nuevos razonan antes de contestar: se les pide razonar poco (o nada) y no devolverlo.
     * Si Groq rechaza alguno de esos parámetros (400), se reintenta con menos, hasta la petición básica.
     */
    String completar(RestClient cliente, String model, List<Map<String, Object>> content, int maxTokens) {
        RestClientResponseException ultimo = null;
        boolean esperado = false;
        for (int nivel = 0; nivel <= 2; nivel++) {
            try {
                Map<?, ?> response = cliente.post()
                        .uri("/openai/v1/chat/completions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + apiKey)
                        .body(cuerpo(model, content, maxTokens, nivel))
                        .retrieve()
                        .body(Map.class);
                List<?> choices = (List<?>) response.get("choices");
                Map<?, ?> message = (Map<?, ?>) ((Map<?, ?>) choices.get(0)).get("message");
                Object texto = message.get("content");
                return sinRazonamiento(texto instanceof String t ? t : "");
            } catch (RestClientResponseException rce) {
                // Límite por minuto: si Groq dice que en pocos segundos hay sitio, se espera una vez y se reintenta
                long espera = rce.getStatusCode().value() == 429 && !esperado
                        ? segundosDeEspera(rce.getResponseHeaders() == null ? null : rce.getResponseHeaders().getFirst("retry-after"))
                        : -1;
                if (espera >= 0) {
                    esperado = true;
                    try { Thread.sleep(espera * 1000); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); throw rce; }
                    nivel--;
                    continue;
                }
                if (rce.getStatusCode().value() != 400) throw rce;
                log.warn("Groq rechazó la petición (nivel {}), reintento con menos parámetros: {}", nivel, rce.getResponseBodyAsString());
                ultimo = rce;
            }
        }
        throw ultimo;
    }

    /**
     * Cuerpo de la petición. Nivel 0: JSON + razonamiento mínimo y oculto. Nivel 1: JSON sin ajustar
     * el esfuerzo. Nivel 2: lo básico. Si no hay imágenes, el contenido va como texto plano.
     */
    static Map<String, Object> cuerpo(String model, List<Map<String, Object>> content, int maxTokens, int nivel) {
        boolean soloTexto = content.stream().allMatch(c -> "text".equals(c.get("type")));
        Object contenido = soloTexto
                ? String.join("\n\n", content.stream().map(c -> String.valueOf(c.get("text"))).toList())
                : content;
        Map<String, Object> b = new java.util.LinkedHashMap<>();
        b.put("model", model);
        b.put("messages", List.of(Map.of("role", "user", "content", contenido)));
        b.put("temperature", 0);
        b.put("max_completion_tokens", maxTokens);
        boolean gptOss = model.startsWith("openai/gpt-oss");
        boolean qwen = model.startsWith("qwen/");
        if (nivel <= 1) {
            b.put("response_format", Map.of("type", "json_object"));
            if (gptOss) b.put("include_reasoning", false);
            if (qwen) b.put("reasoning_format", "hidden");
        }
        if (nivel == 0) {
            if (gptOss) b.put("reasoning_effort", "low");
            if (qwen) b.put("reasoning_effort", "none");
        }
        return b;
    }

    /** Segundos a esperar según la cabecera retry-after de Groq; -1 si no hay o es demasiado (más de 12 s). */
    static long segundosDeEspera(String retryAfter) {
        if (retryAfter == null || retryAfter.isBlank()) return -1;
        try {
            double s = Double.parseDouble(retryAfter.trim());
            return s >= 0 && s <= 12 ? (long) Math.ceil(s) : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Quita el razonamiento que algunos modelos escriben entre etiquetas <think>. */
    static String sinRazonamiento(String texto) {
        return texto.replaceAll("(?s)<think>.*?</think>", "").trim();
    }

    private String extractPdfText(String base64Pdf) {
        try {
            byte[] pdfBytes = Base64.getDecoder().decode(base64Pdf);
            try (PDDocument doc = Loader.loadPDF(pdfBytes)) {
                PDFTextStripper stripper = new PDFTextStripper();
                return stripper.getText(doc);
            }
        } catch (Exception e) {
            log.warn("No se pudo extraer texto del PDF: {}", e.getMessage());
            return null;
        }
    }

    private String pdfFirstPageToJpeg(String base64Pdf) {
        try {
            byte[] pdfBytes = Base64.getDecoder().decode(base64Pdf);
            try (PDDocument doc = Loader.loadPDF(pdfBytes)) {
                PDFRenderer renderer = new PDFRenderer(doc);
                BufferedImage image = renderer.renderImageWithDPI(0, 150, ImageType.RGB);
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                ImageIO.write(image, "jpeg", baos);
                return Base64.getEncoder().encodeToString(baos.toByteArray());
            }
        } catch (Exception e) {
            log.error("Error al convertir PDF a imagen: {}", e.getMessage(), e);
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "No se pudo procesar el PDF. Prueba con una imagen del ticket.");
        }
    }

    private String extractErrorMessage(String body) {
        try {
            Map<?, ?> json = objectMapper.readValue(body, Map.class);
            Object error = json.get("error");
            if (error instanceof Map<?, ?> err) {
                Object msg = err.get("message");
                if (msg instanceof String s) {
                    int newline = s.indexOf('\n');
                    return newline > 0 ? s.substring(0, newline) : s;
                }
            }
        } catch (Exception ignored) {}
        return "El servicio de análisis no está disponible temporalmente";
    }
}
