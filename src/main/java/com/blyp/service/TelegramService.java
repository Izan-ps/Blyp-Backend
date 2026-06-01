package com.blyp.service;

import com.blyp.dto.MensajeDto;
import com.blyp.dto.ProductoNeveraDto;
import com.blyp.dto.ProductoRequest;
import com.blyp.model.TelegramCuenta;
import com.blyp.model.Usuario;
import com.blyp.repository.TelegramCuentaRepository;
import com.blyp.repository.UsuarioRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class TelegramService implements com.blyp.application.port.in.TelegramUseCase {

    private static final Logger log = LoggerFactory.getLogger(TelegramService.class);
    private static final String GROQ_WHISPER_MODEL = "whisper-large-v3-turbo";
    private static final String GROQ_LLM_MODEL     = "llama-3.3-70b-versatile";

    @Value("${telegram.bot.token:}")
    private String botToken;

    @Value("${groq.api-key:}")
    private String groqApiKey;

    private final TelegramCuentaRepository telegramCuentaRepository;
    private final UsuarioRepository usuarioRepository;
    private final NeveraService neveraService;
    private final ListaService listaService;
    private final GastosService gastosService;
    private final MensajeService mensajeService;
    private final RecetasService recetasService;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    private final ConcurrentHashMap<String, VinculacionPendiente> pendingLinks = new ConcurrentHashMap<>();

    private record VinculacionPendiente(UUID usuarioId, LocalDateTime expiry) {}

    public TelegramService(TelegramCuentaRepository telegramCuentaRepository,
                           UsuarioRepository usuarioRepository,
                           NeveraService neveraService,
                           ListaService listaService,
                           GastosService gastosService,
                           MensajeService mensajeService,
                           RecetasService recetasService,
                           ObjectMapper objectMapper) {
        this.telegramCuentaRepository = telegramCuentaRepository;
        this.usuarioRepository        = usuarioRepository;
        this.neveraService            = neveraService;
        this.listaService             = listaService;
        this.gastosService            = gastosService;
        this.mensajeService           = mensajeService;
        this.recetasService           = recetasService;
        this.objectMapper             = objectMapper;
        this.restClient               = RestClient.builder().build();
    }

    /** Genera un código de vinculación de 6 caracteres con validez de 15 minutos. */
    public String generarCodigoVinculacion(String email) {
        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

        pendingLinks.entrySet().removeIf(e -> e.getValue().expiry().isBefore(LocalDateTime.now()));

        String codigo = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        pendingLinks.put(codigo, new VinculacionPendiente(usuario.getId(), LocalDateTime.now().plusMinutes(15)));
        return codigo;
    }

    /** Devuelve true si el usuario tiene una cuenta de Telegram vinculada. */
    public boolean tieneCuentaVinculada(String email) {
        return usuarioRepository.findByEmail(email)
                .map(u -> telegramCuentaRepository.existsByUsuarioId(u.getId()))
                .orElse(false);
    }

    /** Elimina la vinculación de Telegram del usuario indicado. */
    public void desvincular(String email) {
        usuarioRepository.findByEmail(email).ifPresent(u ->
                telegramCuentaRepository.findByUsuarioId(u.getId())
                        .ifPresent(telegramCuentaRepository::delete));
    }

    /** Procesa un update de Telegram: transcribe el audio si es necesario, detecta la intención y ejecuta la acción correspondiente. */
    public void procesarUpdate(Map<String, Object> update) {
        Map<?, ?> message = (Map<?, ?>) update.get("message");
        if (message == null) return;

        String chatId = String.valueOf(((Map<?, ?>) message.get("chat")).get("id"));

        String texto  = null;

        if (message.containsKey("voice") || message.containsKey("audio")) {
            Map<?, ?> audioObj = message.containsKey("voice")
                    ? (Map<?, ?>) message.get("voice")
                    : (Map<?, ?>) message.get("audio");
            String fileId = (String) audioObj.get("file_id");
            try {
                texto = transcribirAudio(fileId);
            } catch (Exception e) {
                log.error("Error transcribiendo audio: {}", e.getMessage());
                enviarMensaje(chatId, "No pude entender el audio. Inténtalo de nuevo.");
                return;
            }
        } else if (message.containsKey("text")) {
            texto = (String) message.get("text");
        }

        if (texto == null || texto.isBlank()) return;

        if (texto.equalsIgnoreCase("/start") || texto.equalsIgnoreCase("/ayuda")) {
            enviarMensaje(chatId,
                    "Hola, soy el bot de Blyp.\n\n" +
                    "Comandos disponibles:\n" +
                    "/nevera - Ver el contenido de tu nevera\n" +
                    "/autolista - Ver productos que necesitas comprar\n" +
                    "/listas - Ver tus listas de la compra guardadas\n" +
                    "/gastos - Ver gastos del mes actual\n" +
                    "/avisos - Ver avisos de stock bajo\n" +
                    "/vincular CODIGO - Vincular tu cuenta de Blyp\n\n" +
                    "También puedes hablarme por voz o texto:\n" +
                    "- \"Añade 2 yogures\"\n" +
                    "- \"Me comí las galletas\"\n" +
                    "- \"El mínimo de leche es 2\"\n" +
                    "- \"¿Qué tengo en la nevera?\"");
            return;
        }

        if (texto.toUpperCase().startsWith("/VINCULAR") || texto.toUpperCase().startsWith("/START ")) {
            String[] parts = texto.trim().split("\\s+");
            if (parts.length < 2) {
                enviarMensaje(chatId, "Usa el formato: /vincular CODIGO\nObtén tu código en Blyp → Cuenta.");
                return;
            }
            procesarVinculacion(chatId, parts[1].toUpperCase());
            return;
        }

        Optional<TelegramCuenta> cuentaOpt = telegramCuentaRepository.findByChatId(chatId);
        if (cuentaOpt.isEmpty()) {
            enviarMensaje(chatId, "Primero vincula tu cuenta de Blyp.\nEscribe /start para ver cómo.");
            return;
        }

        Usuario usuario = cuentaOpt.get().getUsuario();

        if (!usuario.isPro()) {
            enviarMensaje(chatId, "El bot de Telegram es exclusivo del plan Pro. Actualiza tu cuenta en la app de Blyp.");
            return;
        }

        if (texto.equalsIgnoreCase("/nevera")) {
            List<ProductoNeveraDto> productos = neveraService.listarProductos(usuario.getEmail());
            enviarMensaje(chatId, formatNevera(productos));
            return;
        }

        if (texto.equalsIgnoreCase("/autolista")) {
            List<Map<String, Object>> auto = listaService.listaAuto(usuario.getEmail());
            if (auto.isEmpty()) {
                enviarMensaje(chatId, "No necesitas comprar nada ahora mismo.");
            } else {
                String lista = auto.stream()
                        .map(i -> "- " + i.get("nombre") + ": " + i.get("cantidad") + " uds")
                        .collect(Collectors.joining("\n"));
                enviarMensaje(chatId, "Necesitas comprar:\n" + lista);
            }
            return;
        }

        if (texto.equalsIgnoreCase("/listas")) {
            var listas = listaService.listar(usuario.getEmail());
            if (listas.isEmpty()) {
                enviarMensaje(chatId, "No tienes listas de la compra guardadas.");
            } else {
                String resp = listas.stream()
                        .map(l -> "- " + l.getNombre() + " (" + l.getItems().size() + " productos)")
                        .collect(Collectors.joining("\n"));
                enviarMensaje(chatId, "Tus listas:\n" + resp);
            }
            return;
        }

        if (texto.equalsIgnoreCase("/gastos")) {
            Map<String, Object> gastos = gastosService.getGastos(usuario.getEmail(), "mes");
            BigDecimal total = (BigDecimal) gastos.get("total");
            String totalStr  = total != null ? total.setScale(2, java.math.RoundingMode.HALF_UP) + " EUR" : "0.00 EUR";
            enviarMensaje(chatId, "Gastos este mes: " + totalStr);
            return;
        }

        if (texto.equalsIgnoreCase("/avisos")) {
            List<MensajeDto> mensajes = mensajeService.listar(usuario.getEmail());
            List<MensajeDto> avisos   = mensajes.stream().filter(m -> "warning".equals(m.tipo())).toList();
            if (avisos.isEmpty()) {
                enviarMensaje(chatId, "No tienes avisos de stock bajo.");
            } else {
                String resp = avisos.stream().map(m -> "- " + m.texto()).collect(Collectors.joining("\n"));
                enviarMensaje(chatId, "Avisos:\n" + resp);
            }
            return;
        }

        try {
            List<ProductoNeveraDto> productos = neveraService.listarProductos(usuario.getEmail());
            Map<String, Object> intencion    = detectarIntencion(texto, productos);
            String respuesta                 = ejecutarAccion(usuario.getEmail(), texto, intencion, productos);
            enviarMensaje(chatId, respuesta);
        } catch (Exception e) {
            log.error("Error procesando mensaje del bot: {}", e.getMessage(), e);
            enviarMensaje(chatId, "Ocurrió un error. Inténtalo de nuevo.");
        }
    }

    private void procesarVinculacion(String chatId, String codigo) {
        VinculacionPendiente pendiente = pendingLinks.get(codigo);
        if (pendiente == null || pendiente.expiry().isBefore(LocalDateTime.now())) {
            enviarMensaje(chatId, "Código no válido o expirado. Genera uno nuevo desde la app de Blyp.");
            return;
        }

        telegramCuentaRepository.findByChatId(chatId)
                .ifPresent(telegramCuentaRepository::delete);

        Usuario usuario = usuarioRepository.findById(pendiente.usuarioId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        TelegramCuenta cuenta = new TelegramCuenta();
        cuenta.setUsuario(usuario);
        cuenta.setChatId(chatId);
        telegramCuentaRepository.save(cuenta);
        pendingLinks.remove(codigo);

        enviarMensaje(chatId,
                "Cuenta vinculada correctamente.\n\n" +
                "Puedes gestionar tu nevera con mensajes de voz o texto:\n" +
                "- \"Añade 3 yogures\"\n" +
                "- \"Me comí el pan\"\n" +
                "- \"¿Qué tengo en la nevera?\"");
    }

    private String transcribirAudio(String fileId) {
        Map<?, ?> fileInfo = restClient.get()
                .uri("https://api.telegram.org/bot" + botToken + "/getFile?file_id=" + fileId)
                .retrieve()
                .body(Map.class);

        Map<?, ?> result   = (Map<?, ?>) fileInfo.get("result");
        String filePath    = (String) result.get("file_path");

        byte[] audioBytes  = restClient.get()
                .uri("https://api.telegram.org/file/bot" + botToken + "/" + filePath)
                .retrieve()
                .body(byte[].class);

        MultiValueMap<String, Object> formData = new LinkedMultiValueMap<>();
        formData.add("file", new ByteArrayResource(audioBytes) {
            @Override public String getFilename() { return "audio.ogg"; }
        });
        formData.add("model", GROQ_WHISPER_MODEL);
        formData.add("language", "es");
        formData.add("response_format", "text");

        HttpHeaders whisperHeaders = new HttpHeaders();
        whisperHeaders.setContentType(MediaType.MULTIPART_FORM_DATA);
        whisperHeaders.set("Authorization", "Bearer " + groqApiKey);

        HttpEntity<MultiValueMap<String, Object>> requestEntity = new HttpEntity<>(formData, whisperHeaders);
        RestTemplate whisperClient = new RestTemplate();
        String transcripcion = whisperClient.postForObject(
                "https://api.groq.com/openai/v1/audio/transcriptions",
                requestEntity,
                String.class
        );

        return transcripcion != null ? transcripcion.trim() : "";
    }

    private Map<String, Object> detectarIntencion(String texto, List<ProductoNeveraDto> productos) {
        String listaProductos = productos.isEmpty()
                ? "La nevera está vacía"
                : productos.stream()
                        .map(p -> "- " + p.getNombre() + " (cantidad: " + p.getCantidad() + ")")
                        .collect(Collectors.joining("\n"));

        String prompt =
                "Tienes los siguientes productos en la nevera del usuario:\n" + listaProductos +
                "\n\nEl usuario dice: \"" + texto + "\"\n\n" +
                "Detecta la intención. Responde ÚNICAMENTE con un objeto JSON válido.\n\n" +
                "Para acciones sobre productos (pueden ser UNO o VARIOS a la vez) usa el campo \"items\":\n" +
                "- AÑADIR: {\"accion\":\"añadir\",\"items\":[{\"producto\":\"nombre_exacto_nevera\",\"cantidad\":N,\"precio\":P_o_null}]}\n" +
                "  (usa el nombre EXACTO de la nevera si el producto existe; si no existe usa el nombre del usuario; incluye \"precio\" en EUR/ud si lo menciona, si no ponlo null)\n" +
                "- ELIMINAR/REDUCIR: {\"accion\":\"eliminar\",\"items\":[{\"producto\":\"nombre_exacto_nevera\",\"cantidad\":N}]}\n" +
                "- FIJAR MINIMO: {\"accion\":\"minimo\",\"items\":[{\"producto\":\"nombre_exacto_nevera\",\"cantidad\":N}]}\n" +
                "- REGISTRAR PRECIO por unidad (solo si el usuario dice un número explícito): {\"accion\":\"precio\",\"items\":[{\"producto\":\"nombre_exacto_nevera\",\"precio\":N}]}\n" +
                "- CONSULTAR CANTIDAD de un producto concreto: {\"accion\":\"consultar_producto\",\"items\":[{\"producto\":\"nombre_exacto_nevera\"}]}\n\n" +
                "Para consultas generales usa \"items\":[]:\n" +
                "- Ver toda la nevera: {\"accion\":\"consultar\",\"items\":[]}\n" +
                "- Ver listas guardadas: {\"accion\":\"listas\",\"items\":[]}\n" +
                "- Ver qué necesita comprar: {\"accion\":\"autolista\",\"items\":[]}\n" +
                "- Ver gastos del mes: {\"accion\":\"gastos\",\"items\":[]}\n" +
                "- Ver avisos de stock bajo: {\"accion\":\"avisos\",\"items\":[]}\n" +
                "- Generar receta: {\"accion\":\"receta\",\"items\":[]}\n" +
                "- Intención desconocida: {\"accion\":\"desconocido\",\"items\":[]}\n\n" +
                "Reglas:\n" +
                "- Si el usuario menciona varios productos en un mismo mensaje, inclúyelos todos en \"items\"\n" +
                "- \"cantidad\" es siempre un entero positivo, por defecto 1 si no se especifica\n" +
                "- CRÍTICO: para \"producto\" usa SIEMPRE el nombre exacto que aparece en la lista de la nevera si el producto existe (aunque el usuario diga una forma distinta: \"huevo\" → \"huevos\", \"leche entera\" → \"leche\"). Si no existe en la nevera, usa el nombre que menciona el usuario\n" +
                "- \"me comí X\", \"se acabó X\", \"ya no queda X\" → accion=eliminar\n" +
                "- \"tengo que comprar X\", \"necesito comprar X\", \"apunta X para comprar\" → accion=desconocido (NO es añadir)\n" +
                "- accion=añadir SOLO si el usuario ya tiene el producto: \"compré X\", \"añade X\", \"llena la nevera con X\"\n" +
                "- \"¿cuántos X tengo?\", \"¿cuánta X me queda?\", \"¿tengo X?\" → accion=consultar_producto\n" +
                "- \"qué hay\", \"qué tengo\", \"qué me queda\" (sin producto específico) → accion=consultar\n" +
                "- \"mis listas\", \"listas de la compra\" → accion=listas\n" +
                "- \"qué necesito comprar\", \"qué me falta\" → accion=autolista\n" +
                "- \"cuánto he gastado\", \"mis gastos\" → accion=gastos\n" +
                "- \"stock bajo\", \"qué se me acaba\" → accion=avisos\n" +
                "- \"qué puedo cocinar\", \"hazme una receta\" → accion=receta\n" +
                "- \"el mínimo de X es N\", \"quiero tener siempre N X\" → accion=minimo\n" +
                "- \"X cuesta N€\", \"cada ud de X costó N€\", \"el precio de X es N\" → accion=precio (solo si hay un número concreto; si no hay precio explícito → accion=desconocido)";

        Map<String, Object> requestBody = Map.of(
                "model", GROQ_LLM_MODEL,
                "messages", List.of(Map.of("role", "user", "content", prompt)),
                "temperature", 0,
                "max_tokens", 300
        );

        try {
            Map<?, ?> response = restClient.post()
                    .uri("https://api.groq.com/openai/v1/chat/completions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("Authorization", "Bearer " + groqApiKey)
                    .body(requestBody)
                    .retrieve()
                    .body(Map.class);

            List<?> choices = (List<?>) response.get("choices");
            Map<?, ?> msg   = (Map<?, ?>) ((Map<?, ?>) choices.get(0)).get("message");
            String content  = (String) msg.get("content");

            int start = content.indexOf('{');
            int end   = content.lastIndexOf('}') + 1;
            if (start == -1 || end == 0) return Map.of("accion", "desconocido");

            return objectMapper.readValue(content.substring(start, end),
                    new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            log.error("Error detectando intención: {}", e.getMessage(), e);
            return Map.of("accion", "desconocido");
        }
    }

    private String ejecutarAccion(String email, String textoOriginal, Map<String, Object> intencion, List<ProductoNeveraDto> productos) {
        String accion = (String) intencion.getOrDefault("accion", "desconocido");

        return switch (accion) {
            case "añadir" -> {
                List<?> items = (List<?>) intencion.get("items");
                if (items == null || items.isEmpty()) yield "No entendí qué productos añadir.";
                StringBuilder sb = new StringBuilder();
                for (Object item : items) {
                    Map<?, ?> it = (Map<?, ?>) item;
                    String nombre = (String) it.get("producto");
                    java.math.BigDecimal cantidad = it.get("cantidad") instanceof Number n
                            ? java.math.BigDecimal.valueOf(n.doubleValue()) : java.math.BigDecimal.ONE;
                    if (nombre == null || nombre.isBlank()) continue;
                    java.math.BigDecimal precio = it.get("precio") instanceof Number n2 && n2.doubleValue() > 0
                            ? java.math.BigDecimal.valueOf(n2.doubleValue()) : null;
                    ProductoRequest req = new ProductoRequest();
                    req.setNombre(nombre);
                    req.setCantidad(cantidad);
                    if (precio != null) req.setPrecioUnidad(precio);
                    ProductoNeveraDto resultado = neveraService.añadirProducto(email, req);
                    sb.append(resultado.getNombre()).append(": ").append(formatCantidad(resultado.getCantidad()))
                      .append(" ud").append(resultado.getCantidad().compareTo(java.math.BigDecimal.ONE) != 0 ? "s" : "").append(" en la nevera.\n");
                }
                yield sb.isEmpty() ? "No entendí qué productos añadir." : sb.toString().trim();
            }
            case "eliminar" -> {
                List<?> items = (List<?>) intencion.get("items");
                if (items == null || items.isEmpty()) yield "No entendí qué productos eliminar.";
                StringBuilder sb = new StringBuilder();
                for (Object item : items) {
                    Map<?, ?> it       = (Map<?, ?>) item;
                    String nombre      = (String) it.get("producto");
                    if (nombre == null || nombre.isBlank()) continue;
                    java.math.BigDecimal cantBD = it.get("cantidad") instanceof Number n
                            ? java.math.BigDecimal.valueOf(n.doubleValue()) : java.math.BigDecimal.ONE;
                    String nombreLower = nombre.toLowerCase();
                    Optional<ProductoNeveraDto> productoOpt = productos.stream()
                            .filter(p -> p.getNombre().toLowerCase().contains(nombreLower)
                                      || nombreLower.contains(p.getNombre().toLowerCase()))
                            .findFirst();
                    if (productoOpt.isEmpty()) {
                        sb.append("No encontre \"").append(nombre).append("\" en tu nevera.\n");
                        continue;
                    }
                    ProductoNeveraDto producto = productoOpt.get();
                    if (producto.getCantidad().compareTo(cantBD) <= 0) {
                        neveraService.eliminarProducto(email, producto.getId());
                        sb.append(producto.getNombre()).append(" eliminado de la nevera.\n");
                    } else {
                        java.math.BigDecimal nuevaCantidad = producto.getCantidad().subtract(cantBD);
                        ProductoRequest req = new ProductoRequest();
                        req.setNombre(producto.getNombre());
                        req.setCantidad(nuevaCantidad);
                        req.setCategoria(producto.getCategoria());
                        req.setStockMinimo(producto.getStockMinimo());
                        neveraService.editarProducto(email, producto.getId(), req);
                        sb.append(producto.getNombre()).append(": quedan ").append(formatCantidad(nuevaCantidad))
                          .append(" ud").append(nuevaCantidad.compareTo(java.math.BigDecimal.ONE) != 0 ? "s" : "").append(".\n");
                    }
                }
                yield sb.isEmpty() ? "No entendí qué productos eliminar." : sb.toString().trim();
            }
            case "consultar" -> formatNevera(productos);
            case "consultar_producto" -> {
                List<?> items = (List<?>) intencion.get("items");
                if (items == null || items.isEmpty()) yield formatNevera(productos);
                StringBuilder sb = new StringBuilder();
                for (Object item : items) {
                    Map<?, ?> it = (Map<?, ?>) item;
                    String nombre = (String) it.get("producto");
                    if (nombre == null || nombre.isBlank()) continue;
                    String nombreLower = nombre.toLowerCase();
                    Optional<ProductoNeveraDto> productoOpt = productos.stream()
                            .filter(p -> p.getNombre().toLowerCase().contains(nombreLower)
                                      || nombreLower.contains(p.getNombre().toLowerCase()))
                            .findFirst();
                    if (productoOpt.isEmpty()) {
                        sb.append("No tengo \"").append(nombre).append("\" en tu nevera.\n");
                    } else {
                        ProductoNeveraDto p = productoOpt.get();
                        sb.append(p.getNombre()).append(": ").append(formatCantidad(p.getCantidad()))
                          .append(" ud").append(p.getCantidad().compareTo(java.math.BigDecimal.ONE) != 0 ? "s" : "").append(".\n");
                    }
                }
                yield sb.isEmpty() ? formatNevera(productos) : sb.toString().trim();
            }
            case "listas" -> {
                var listas = listaService.listar(email);
                if (listas.isEmpty()) yield "No tienes listas de la compra guardadas.";
                yield "Tus listas:\n" + listas.stream()
                        .map(l -> "- " + l.getNombre() + " (" + l.getItems().size() + " productos)")
                        .collect(Collectors.joining("\n"));
            }
            case "autolista" -> {
                List<Map<String, Object>> auto = listaService.listaAuto(email);
                if (auto.isEmpty()) yield "No necesitas comprar nada ahora mismo.";
                yield "Necesitas comprar:\n" + auto.stream()
                        .map(i -> "- " + i.get("nombre") + ": " + i.get("cantidad") + " uds")
                        .collect(Collectors.joining("\n"));
            }
            case "gastos" -> {
                Map<String, Object> gastos = gastosService.getGastos(email, "mes");
                BigDecimal total = (BigDecimal) gastos.get("total");
                String totalStr = total != null ? total.setScale(2, java.math.RoundingMode.HALF_UP) + " EUR" : "0.00 EUR";
                yield "Gastos este mes: " + totalStr;
            }
            case "avisos" -> {
                List<MensajeDto> mensajes = mensajeService.listar(email);
                List<MensajeDto> avisos   = mensajes.stream().filter(m -> "warning".equals(m.tipo())).toList();
                if (avisos.isEmpty()) yield "No tienes avisos de stock bajo.";
                yield "Avisos:\n" + avisos.stream().map(m -> "- " + m.texto()).collect(Collectors.joining("\n"));
            }
            case "receta" -> {
                try {
                    Map<String, Object> receta = recetasService.generarReceta(email, textoOriginal);
                    StringBuilder sb = new StringBuilder();
                    sb.append(receta.get("nombre")).append("\n");
                    sb.append("Tiempo: ").append(receta.get("tiempo")).append("\n\n");
                    sb.append("Ingredientes:\n");
                    ((List<?>) receta.get("ingredientes")).forEach(i -> sb.append("- ").append(i).append("\n"));
                    sb.append("\nElaboracion:\n").append(receta.get("elaboracion"));
                    Object notas = receta.get("notas");
                    if (notas != null && !notas.toString().isBlank() && !"null".equals(notas.toString())) {
                        sb.append("\n\nNotas: ").append(notas);
                    }
                    yield sb.toString();
                } catch (Exception e) {
                    log.error("Error generando receta para el bot: {}", e.getMessage());
                    yield "No pude generar una receta en este momento. Inténtalo de nuevo.";
                }
            }
            case "minimo" -> {
                List<?> items = (List<?>) intencion.get("items");
                if (items == null || items.isEmpty()) yield "No entendí para qué producto fijar el mínimo.";
                StringBuilder sb = new StringBuilder();
                for (Object item : items) {
                    Map<?, ?> it   = (Map<?, ?>) item;
                    String nombre  = (String) it.get("producto");
                    int minimo     = it.get("cantidad") instanceof Number n ? n.intValue() : 1;
                    if (nombre == null || nombre.isBlank()) continue;
                    String nombreLower = nombre.toLowerCase();
                    Optional<ProductoNeveraDto> productoOpt = productos.stream()
                            .filter(p -> p.getNombre().toLowerCase().contains(nombreLower)
                                      || nombreLower.contains(p.getNombre().toLowerCase()))
                            .findFirst();
                    if (productoOpt.isEmpty()) {
                        sb.append("No encontre \"").append(nombre).append("\" en tu nevera.\n");
                        continue;
                    }
                    ProductoNeveraDto producto = productoOpt.get();
                    ProductoRequest req = new ProductoRequest();
                    req.setNombre(producto.getNombre());
                    req.setCantidad(producto.getCantidad());
                    req.setCategoria(producto.getCategoria());
                    req.setStockMinimo(minimo);
                    neveraService.editarProducto(email, producto.getId(), req);
                    sb.append("Minimo de ").append(producto.getNombre()).append(" fijado a ")
                      .append(formatCantidad(java.math.BigDecimal.valueOf(minimo)))
                      .append(" ud").append(minimo != 1 ? "s" : "").append(".\n");
                }
                yield sb.isEmpty() ? "No entendí para qué producto fijar el mínimo." : sb.toString().trim();
            }
            case "precio" -> {
                List<?> items = (List<?>) intencion.get("items");
                if (items == null || items.isEmpty()) yield "No entendí para qué producto registrar el precio.";
                StringBuilder sb = new StringBuilder();
                for (Object item : items) {
                    Map<?, ?> it  = (Map<?, ?>) item;
                    String nombre = (String) it.get("producto");
                    if (nombre == null || nombre.isBlank()) continue;
                    java.math.BigDecimal precio = it.get("precio") instanceof Number n
                            ? java.math.BigDecimal.valueOf(n.doubleValue()) : null;
                    if (precio == null || precio.compareTo(java.math.BigDecimal.ZERO) <= 0) {
                        sb.append("Indica un precio concreto, por ejemplo: \"la zanahoria cuesta 1.50€\".\n");
                        continue;
                    }
                    String nombreLower = nombre.toLowerCase();
                    Optional<ProductoNeveraDto> productoOpt = productos.stream()
                            .filter(p -> p.getNombre().toLowerCase().contains(nombreLower)
                                      || nombreLower.contains(p.getNombre().toLowerCase()))
                            .findFirst();
                    if (productoOpt.isEmpty()) {
                        sb.append("No encontre \"").append(nombre).append("\" en tu nevera.\n");
                        continue;
                    }
                    ProductoNeveraDto producto = productoOpt.get();
                    ProductoRequest req = new ProductoRequest();
                    req.setNombre(producto.getNombre());
                    req.setCantidad(producto.getCantidad());
                    req.setCategoria(producto.getCategoria());
                    req.setStockMinimo(producto.getStockMinimo());
                    req.setPrecioUnidad(precio);
                    neveraService.editarProducto(email, producto.getId(), req);
                    sb.append("Precio de ").append(producto.getNombre()).append(" actualizado a ")
                      .append(precio.setScale(2, java.math.RoundingMode.HALF_UP)).append(" EUR/ud.\n");
                }
                yield sb.isEmpty() ? "No entendí para qué producto registrar el precio." : sb.toString().trim();
            }
            default -> "No entendí qué querías hacer.\n\nPara gestionar la nevera:\n- \"Añade 2 yogures\" (cuando ya los tienes)\n- \"Me comí el pan\" o \"Se acabó la leche\"\n- \"¿Qué tengo en la nevera?\"\n\nPara listas y compras usa la app de Blyp o los comandos /listas y /autolista.";
        };
    }

    private String formatNevera(List<ProductoNeveraDto> productos) {
        if (productos.isEmpty()) return "Tu nevera está vacía.";
        return "Tu nevera:\n" + productos.stream()
                .map(p -> {
                    String cant = formatCantidad(p.getCantidad());
                    String line = "- " + p.getNombre() + ": " + cant
                            + " ud" + (p.getCantidad().compareTo(java.math.BigDecimal.ONE) != 0 ? "s" : "");
                    if (p.getPrecioUnidad() != null) {
                        line += " (" + p.getPrecioUnidad().setScale(2, java.math.RoundingMode.HALF_UP) + " EUR/ud)";
                    }
                    return line;
                })
                .collect(Collectors.joining("\n"));
    }

    private String formatCantidad(java.math.BigDecimal val) {
        if (val == null) return "0";
        int whole = val.intValue();
        double frac = val.doubleValue() - whole;
        String fracStr = "";
        if (Math.abs(frac - 0.5)  < 0.01) fracStr = "1/2";
        else if (Math.abs(frac - 0.25) < 0.01) fracStr = "1/4";
        else if (Math.abs(frac - 0.75) < 0.01) fracStr = "3/4";
        else if (Math.abs(frac - 0.333) < 0.01) fracStr = "1/3";
        else if (Math.abs(frac - 0.667) < 0.01) fracStr = "2/3";
        if (fracStr.isEmpty()) return String.valueOf(whole == 0 ? val.stripTrailingZeros().toPlainString() : whole);
        return whole == 0 ? fracStr : whole + " " + fracStr;
    }

    /** Envía un mensaje de texto al chat de Telegram indicado mediante la Bot API. */
    public void enviarMensaje(String chatId, String texto) {
        try {
            restClient.post()
                    .uri("https://api.telegram.org/bot" + botToken + "/sendMessage")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("chat_id", chatId, "text", texto))
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception e) {
            log.error("Error enviando mensaje a Telegram chat {}: {}", chatId, e.getMessage());
        }
    }
}
