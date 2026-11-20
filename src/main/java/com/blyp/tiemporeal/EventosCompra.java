package com.blyp.tiemporeal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Avisos en directo de la lista de la compra (Server-Sent Events).
 * <p>
 * Cada móvil con la lista abierta mantiene una conexión; cuando alguien de la casa cambia la lista
 * o la despensa, se avisa a todos los de esa casa para que vuelvan a pedir la lista. El aviso no
 * lleva datos de la lista: solo el identificador de la pestaña que hizo el cambio, para que esa
 * no recargue otra vez.
 */
@Component
public class EventosCompra {

    private static final Logger log = LoggerFactory.getLogger(EventosCompra.class);
    /** Una conexión dura como mucho 30 min; el navegador vuelve a conectarse solo. */
    static final long DURACION_MS = 30 * 60_000L;
    /** Tope por casa, para que nadie pueda abrir miles de conexiones. */
    static final int MAX_POR_CASA = 20;

    private final Map<UUID, CopyOnWriteArrayList<SseEmitter>> porCasa = new ConcurrentHashMap<>();

    public SseEmitter suscribir(UUID casa) {
        SseEmitter emisor = new SseEmitter(DURACION_MS);
        var lista = porCasa.computeIfAbsent(casa, k -> new CopyOnWriteArrayList<>());
        while (lista.size() >= MAX_POR_CASA) {
            SseEmitter viejo = lista.remove(0);
            viejo.complete();
        }
        lista.add(emisor);
        Runnable quitar = () -> quitar(casa, emisor);
        emisor.onCompletion(quitar);
        emisor.onTimeout(quitar);
        emisor.onError(e -> quitar.run());
        try {
            emisor.send(SseEmitter.event().comment("conectado"));
        } catch (IOException e) {
            quitar.run();
        }
        return emisor;
    }

    /** Avisa a todos los móviles de la casa de que la lista ha cambiado. */
    public void avisar(UUID casa, String origen) {
        var lista = porCasa.get(casa);
        if (lista == null) return;
        for (SseEmitter emisor : lista) {
            try {
                emisor.send(SseEmitter.event().name("compra").data(origen == null ? "" : origen));
            } catch (IOException | IllegalStateException e) {
                quitar(casa, emisor);
            }
        }
    }

    /** Un latido cada 25 s: sin él, los proxies cortan la conexión por inactividad. */
    @Scheduled(fixedRate = 25_000)
    public void latido() {
        porCasa.forEach((casa, lista) -> {
            for (SseEmitter emisor : lista) {
                try {
                    emisor.send(SseEmitter.event().comment("latido"));
                } catch (IOException | IllegalStateException e) {
                    quitar(casa, emisor);
                }
            }
        });
    }

    int conexiones(UUID casa) {
        var lista = porCasa.get(casa);
        return lista == null ? 0 : lista.size();
    }

    private void quitar(UUID casa, SseEmitter emisor) {
        porCasa.computeIfPresent(casa, (k, lista) -> {
            lista.remove(emisor);
            return lista.isEmpty() ? null : lista;
        });
        log.debug("Conexión en directo cerrada");
    }
}
