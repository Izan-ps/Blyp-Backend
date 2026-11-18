package com.blyp.service;

import com.blyp.application.port.in.CompraUseCase;
import com.blyp.application.port.in.DespensaUseCase;
import com.blyp.dto.*;
import com.blyp.model.ItemCompra;
import com.blyp.model.Movimiento;
import com.blyp.model.Nevera;
import com.blyp.model.ProductoNevera;
import com.blyp.model.Usuario;
import com.blyp.repository.ItemCompraRepository;
import com.blyp.repository.ProductoNeveraRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.*;

/**
 * Lista de la compra = productos que han llegado a su mínimo (automáticos)
 * + artículos añadidos a mano. Al terminar la compra, lo comprado entra en la
 * despensa y desaparece de la lista: los automáticos porque ya hay stock,
 * los manuales porque se borran.
 */
@Service
public class CompraService implements CompraUseCase {

    static final String PREFIJO_AUTO = "auto-";

    private final Propietarios propietarios;
    private final ProductoNeveraRepository productos;
    private final ItemCompraRepository items;
    private final DespensaUseCase despensa;

    public CompraService(Propietarios propietarios,
                         ProductoNeveraRepository productos,
                         ItemCompraRepository items,
                         DespensaUseCase despensa) {
        this.propietarios = propietarios;
        this.productos = productos;
        this.items = items;
        this.despensa = despensa;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ItemCompraDto> obtener(String email) {
        Usuario usuario = propietarios.usuario(email);
        return construir(usuario);
    }

    @Override
    @Transactional
    public List<ItemCompraDto> anadir(String email, ItemCompraRequest req) {
        Usuario usuario = propietarios.usuario(email);
        String nombre = DespensaService.capitalizar(req.nombre().trim());
        ItemCompra item = items.findFirstByUsuarioIdAndNombreIgnoreCase(usuario.getId(), nombre)
                .map(existente -> {
                    existente.setCantidad(existente.getCantidad() + req.cantidadOUno());
                    return existente;
                })
                .orElseGet(() -> {
                    ItemCompra nuevo = new ItemCompra();
                    nuevo.setUsuario(usuario);
                    nuevo.setNombre(nombre);
                    // Si ya estaba en la lista automática, la línea manual la sustituye: se suma lo que
                    // faltaba para no bajar en silencio de «4 l» a «1 l»
                    int yaPedido = productos.findFirstByNeveraIdAndNombreIgnoreCase(propietarios.despensa(usuario).getId(), nombre)
                            .filter(ProductoNevera::necesitaReponer)
                            .map(p -> p.cantidadAReponer().setScale(0, java.math.RoundingMode.CEILING).intValue())
                            .orElse(0);
                    nuevo.setCantidad(yaPedido + req.cantidadOUno());
                    return nuevo;
                });
        items.save(item);
        return construir(usuario);
    }

    @Override
    @Transactional
    public List<ItemCompraDto> editar(String email, UUID itemId, ItemCompraRequest req) {
        Usuario usuario = propietarios.usuario(email);
        ItemCompra item = items.findByIdAndUsuarioId(itemId, usuario.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Artículo no encontrado"));
        item.setNombre(DespensaService.capitalizar(req.nombre().trim()));
        item.setCantidad(req.cantidadOUno());
        items.save(item);
        return construir(usuario);
    }

    @Override
    @Transactional
    public List<ItemCompraDto> eliminar(String email, UUID itemId) {
        Usuario usuario = propietarios.usuario(email);
        items.findByIdAndUsuarioId(itemId, usuario.getId()).ifPresent(items::delete);
        return construir(usuario);
    }

    @Override
    @Transactional
    public List<ItemCompraDto> finalizar(String email, FinalizarCompraRequest req) {
        Usuario usuario = propietarios.usuario(email);

        List<EntradaRequest.Linea> lineas = req.items().stream()
                .map(l -> new EntradaRequest.Linea(l.nombre(), l.cantidad(), null, null, null, null))
                .toList();
        despensa.registrarEntrada(email, new EntradaRequest(Movimiento.Origen.COMPRA, req.tienda(), lineas));

        for (FinalizarCompraRequest.Linea l : req.items()) {
            UUID id = idManual(l.itemId());
            if (id != null) items.findByIdAndUsuarioId(id, usuario.getId()).ifPresent(items::delete);
        }
        return construir(usuario);
    }

    // ── Auxiliares ────────────────────────────────────────────────────────────

    private List<ItemCompraDto> construir(Usuario usuario) {
        Nevera nevera = propietarios.despensa(usuario);
        List<ItemCompra> manuales = items.findByUsuarioIdOrderByCreadoEnAsc(usuario.getId());
        Map<String, ProductoNevera> porNombre = new HashMap<>();
        List<ProductoNevera> todos = productos.findByNeveraIdOrderByNombreAsc(nevera.getId());
        todos.forEach(p -> porNombre.put(DespensaService.clave(p.getNombre()), p));

        Set<String> nombresManuales = new HashSet<>();
        List<ItemCompraDto> lista = new ArrayList<>();

        for (ItemCompra m : manuales) {
            nombresManuales.add(DespensaService.clave(m.getNombre()));
            ProductoNevera enDespensa = porNombre.get(DespensaService.clave(m.getNombre()));
            lista.add(new ItemCompraDto(
                    m.getId().toString(), "manual", m.getNombre(), BigDecimal.valueOf(m.getCantidad()),
                    enDespensa != null ? enDespensa.getUnidad() : null,
                    enDespensa != null ? enDespensa.getCategoria() : null,
                    enDespensa != null ? enDespensa.getId() : null,
                    enDespensa != null ? enDespensa.getCantidad().stripTrailingZeros() : null,
                    enDespensa != null ? enDespensa.minimoEfectivo() : null));
        }

        // Los automáticos van primero; si el usuario ya lo ha añadido a mano, manda lo manual
        List<ItemCompraDto> automaticos = todos.stream()
                .filter(ProductoNevera::necesitaReponer)
                .filter(p -> !nombresManuales.contains(DespensaService.clave(p.getNombre())))
                .map(p -> new ItemCompraDto(
                        PREFIJO_AUTO + p.getId(), "auto", p.getNombre(), p.cantidadAReponer(),
                        p.getUnidad(), p.getCategoria(), p.getId(),
                        p.getCantidad().stripTrailingZeros(), p.minimoEfectivo()))
                .toList();

        List<ItemCompraDto> resultado = new ArrayList<>(automaticos);
        resultado.addAll(lista);
        return resultado;
    }

    private static UUID idManual(String itemId) {
        if (itemId == null || itemId.startsWith(PREFIJO_AUTO)) return null;
        try {
            return UUID.fromString(itemId);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
