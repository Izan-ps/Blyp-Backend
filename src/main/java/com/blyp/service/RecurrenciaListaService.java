package com.blyp.service;

import com.blyp.dto.RecurrenciaListaDto;
import com.blyp.model.ItemListaAuto;
import com.blyp.model.RecurrenciaLista;
import com.blyp.model.Usuario;
import com.blyp.repository.ItemListaAutoRepository;
import com.blyp.repository.RecurrenciaListaRepository;
import com.blyp.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class RecurrenciaListaService implements com.blyp.application.port.in.RecurrenciaListaUseCase {

    private static final Logger log = LoggerFactory.getLogger(RecurrenciaListaService.class);

    private final RecurrenciaListaRepository recurrenciaRepo;
    private final ItemListaAutoRepository itemListaAutoRepo;
    private final UsuarioRepository usuarioRepo;
    private final MensajeService mensajeService;

    public RecurrenciaListaService(RecurrenciaListaRepository recurrenciaRepo,
                                   ItemListaAutoRepository itemListaAutoRepo,
                                   UsuarioRepository usuarioRepo,
                                   MensajeService mensajeService) {
        this.recurrenciaRepo   = recurrenciaRepo;
        this.itemListaAutoRepo = itemListaAutoRepo;
        this.usuarioRepo       = usuarioRepo;
        this.mensajeService    = mensajeService;
    }

    public List<RecurrenciaListaDto> listar(String email) {
        Usuario usuario = getUsuario(email);
        return recurrenciaRepo.findByUsuarioId(usuario.getId())
                .stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public RecurrenciaListaDto crear(String email, String nombre, int cantidad, int cadaDias) {
        Usuario usuario = getUsuario(email);
        RecurrenciaLista r = new RecurrenciaLista();
        r.setUsuario(usuario);
        r.setNombre(nombre);
        r.setCantidad(cantidad);
        r.setCadaDias(cadaDias);
        r.setUltimoAñadido(LocalDate.now());
        return toDto(recurrenciaRepo.save(r));
    }

    @Transactional
    public RecurrenciaListaDto editar(String email, UUID id, String nombre, int cantidad, int cadaDias) {
        RecurrenciaLista r = getRecurrencia(email, id);
        r.setNombre(nombre);
        r.setCantidad(cantidad);
        r.setCadaDias(cadaDias);
        return toDto(recurrenciaRepo.save(r));
    }

    @Transactional
    public void eliminar(String email, UUID id) {
        recurrenciaRepo.delete(getRecurrencia(email, id));
    }

    /** Se ejecuta cada día a medianoche. Añade a la lista automática los productos cuyo plazo ha vencido. */
    @Scheduled(cron = "0 0 0 * * *")
    @Transactional
    public void procesarRecurrencias() {
        LocalDate hoy = LocalDate.now();
        List<RecurrenciaLista> todas = recurrenciaRepo.findAll();
        for (RecurrenciaLista r : todas) {
            LocalDate ultimo = r.getUltimoAñadido();
            if (ultimo == null || !hoy.isBefore(ultimo.plusDays(r.getCadaDias()))) {
                try {
                    ItemListaAuto item = new ItemListaAuto();
                    item.setUsuario(r.getUsuario());
                    item.setNombre(r.getNombre());
                    item.setCantidad(r.getCantidad());
                    itemListaAutoRepo.save(item);
                    r.setUltimoAñadido(hoy);
                    recurrenciaRepo.save(r);
                    mensajeService.crear(r.getUsuario(),
                            "Se ha añadido automáticamente " + r.getNombre() + " (x" + r.getCantidad() + ") a tu lista.",
                            "info");
                    log.info("[Recurrencia] Añadido '{}' x{} a lista auto de {}", r.getNombre(), r.getCantidad(), r.getUsuario().getEmail());
                } catch (Exception e) {
                    log.error("[Recurrencia] Error procesando recurrencia {}: {}", r.getId(), e.getMessage());
                }
            }
        }
    }

    private RecurrenciaListaDto toDto(RecurrenciaLista r) {
        LocalDate ultimo = r.getUltimoAñadido();
        LocalDate proximo = ultimo != null ? ultimo.plusDays(r.getCadaDias()) : LocalDate.now();
        return new RecurrenciaListaDto(r.getId(), r.getNombre(), r.getCantidad(), r.getCadaDias(), ultimo, proximo);
    }

    private RecurrenciaLista getRecurrencia(String email, UUID id) {
        RecurrenciaLista r = recurrenciaRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!r.getUsuario().getEmail().equals(email))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return r;
    }

    private Usuario getUsuario(String email) {
        return usuarioRepo.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }
}
