package com.blyp.service;

import com.blyp.dto.ItemListaDto;
import com.blyp.dto.ItemRequest;
import com.blyp.dto.ListaDto;
import com.blyp.dto.ListaRequest;
import com.blyp.model.ItemLista;
import com.blyp.model.ItemListaAuto;
import com.blyp.model.Lista;
import com.blyp.model.Usuario;
import com.blyp.repository.ItemListaAutoRepository;
import com.blyp.repository.ItemListaRepository;
import com.blyp.repository.ListaRepository;
import com.blyp.repository.NeveraRepository;
import com.blyp.repository.ProductoNeveraRepository;
import com.blyp.repository.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class ListaService implements com.blyp.application.port.in.ListaUseCase {

    private final ListaRepository listaRepository;
    private final ItemListaRepository itemListaRepository;
    private final ItemListaAutoRepository itemListaAutoRepository;
    private final UsuarioRepository usuarioRepository;
    private final NeveraRepository neveraRepository;
    private final ProductoNeveraRepository productoNeveraRepository;

    public ListaService(ListaRepository listaRepository,
                        ItemListaRepository itemListaRepository,
                        ItemListaAutoRepository itemListaAutoRepository,
                        UsuarioRepository usuarioRepository,
                        NeveraRepository neveraRepository,
                        ProductoNeveraRepository productoNeveraRepository) {
        this.listaRepository          = listaRepository;
        this.itemListaRepository      = itemListaRepository;
        this.itemListaAutoRepository  = itemListaAutoRepository;
        this.usuarioRepository        = usuarioRepository;
        this.neveraRepository         = neveraRepository;
        this.productoNeveraRepository = productoNeveraRepository;
    }

    /** Devuelve todas las listas del usuario ordenadas por fecha de modificación descendente. */
    public List<ListaDto> listar(String email) {
        Usuario usuario = getUsuario(email);
        return listaRepository.findByUsuarioIdOrderByUpdatedAtDesc(usuario.getId())
                .stream()
                .map(this::toDto)
                .toList();
    }

    /** Crea una nueva lista de la compra con el nombre e ítems indicados. */
    @Transactional
    public ListaDto crear(String email, ListaRequest request) {
        Usuario usuario = getUsuario(email);
        Lista lista = new Lista();
        lista.setUsuario(usuario);
        lista.setNombre(request.getNombre());
        lista = listaRepository.save(lista);
        guardarItems(lista, request.getItems());
        return toDto(lista);
    }

    /** Reemplaza el nombre y todos los ítems de una lista existente. */
    @Transactional
    public ListaDto editar(String email, UUID id, ListaRequest request) {
        Lista lista = listaRepository.findByIdAndUsuarioId(id, getUsuario(email).getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lista no encontrada"));
        lista.setNombre(request.getNombre());
        itemListaRepository.deleteByListaId(lista.getId());
        guardarItems(lista, request.getItems());
        return toDto(listaRepository.save(lista));
    }

    /** Elimina una lista y todos sus ítems. */
    @Transactional
    public void eliminar(String email, UUID id) {
        Lista lista = listaRepository.findByIdAndUsuarioId(id, getUsuario(email).getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lista no encontrada"));
        itemListaRepository.deleteByListaId(lista.getId());
        listaRepository.delete(lista);
    }

    /** Calcula la lista automática: productos bajo mínimo + items añadidos manualmente desde la nevera. */
    public List<Map<String, Object>> listaAuto(String email) {
        Usuario usuario = getUsuario(email);

        List<Map<String, Object>> result = new ArrayList<>(
            neveraRepository.findByUsuarioId(usuario.getId())
                .map(nevera -> productoNeveraRepository.findByNeveraId(nevera.getId())
                        .stream()
                        .filter(p -> {
                            BigDecimal minimo = BigDecimal.valueOf(p.getStockMinimo() != null ? p.getStockMinimo() : 1);
                            return p.getCantidad().compareTo(minimo) <= 0;
                        })
                        .map(p -> {
                            BigDecimal minimo = BigDecimal.valueOf(p.getStockMinimo() != null ? p.getStockMinimo() : 1);
                            BigDecimal necesita = minimo.subtract(p.getCantidad()).add(BigDecimal.ONE);
                            java.util.HashMap<String, Object> m = new java.util.HashMap<>();
                            m.put("id", null);
                            m.put("nombre", p.getNombre());
                            m.put("cantidad", necesita.stripTrailingZeros().toPlainString());
                            m.put("manual", false);
                            return (Map<String, Object>) m;
                        })
                        .toList())
                .orElse(List.of())
        );

        itemListaAutoRepository.findByUsuarioId(usuario.getId()).forEach(item ->
            result.add(Map.of(
                    "id", item.getId(),
                    "nombre", item.getNombre(),
                    "cantidad", String.valueOf(item.getCantidad()),
                    "manual", true
            ))
        );

        return result;
    }

    /** Añade un item manual a la lista automática del usuario. */
    @Transactional
    public Map<String, Object> añadirItemAuto(String email, String nombre, int cantidad) {
        Usuario usuario = getUsuario(email);
        ItemListaAuto item = new ItemListaAuto();
        item.setUsuario(usuario);
        item.setNombre(nombre);
        item.setCantidad(cantidad);
        item = itemListaAutoRepository.save(item);
        return Map.of("id", item.getId(), "nombre", item.getNombre(), "cantidad", String.valueOf(item.getCantidad()), "manual", true);
    }

    /** Elimina un item manual de la lista automática. */
    @Transactional
    public void eliminarItemAuto(String email, UUID itemId) {
        ItemListaAuto item = itemListaAutoRepository.findById(itemId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!item.getUsuario().getEmail().equals(email))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        itemListaAutoRepository.delete(item);
    }

    private void guardarItems(Lista lista, List<ItemRequest> items) {
        for (ItemRequest req : items) {
            ItemLista item = new ItemLista();
            item.setLista(lista);
            item.setNombre(req.getNombre());
            item.setCantidad(req.getCantidad());
            itemListaRepository.save(item);
        }
    }

    private ListaDto toDto(Lista lista) {
        List<ItemListaDto> items = itemListaRepository.findByListaId(lista.getId())
                .stream()
                .map(i -> new ItemListaDto(i.getId(), i.getNombre(), i.getCantidad()))
                .toList();
        return new ListaDto(lista.getId(), lista.getNombre(), items, lista.getCreatedAt(), lista.getUpdatedAt());
    }

    private Usuario getUsuario(String email) {
        return usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario no encontrado"));
    }
}
