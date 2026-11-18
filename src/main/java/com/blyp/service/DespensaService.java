package com.blyp.service;

import com.blyp.application.port.in.DespensaUseCase;
import com.blyp.dto.*;
import com.blyp.model.*;
import com.blyp.repository.ItemTicketRepository;
import com.blyp.repository.MovimientoRepository;
import com.blyp.repository.ProductoNeveraRepository;
import com.blyp.repository.TicketRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Lógica de la despensa. Toda variación de stock pasa por aquí y deja un {@link Movimiento},
 * de modo que el historial y la lista de la compra siempre cuadran con lo que hay.
 */
@Service
public class DespensaService implements DespensaUseCase {

    private static final Pattern CODIGO_VALIDO = Pattern.compile("^\\d{6,14}$");

    private final Propietarios propietarios;
    private final ProductoNeveraRepository productos;
    private final MovimientoRepository movimientos;
    private final TicketRepository tickets;
    private final ItemTicketRepository itemsTicket;
    private final OpenFoodFactsClient openFoodFacts;

    public DespensaService(Propietarios propietarios,
                           ProductoNeveraRepository productos,
                           MovimientoRepository movimientos,
                           TicketRepository tickets,
                           ItemTicketRepository itemsTicket,
                           OpenFoodFactsClient openFoodFacts) {
        this.propietarios = propietarios;
        this.productos = productos;
        this.movimientos = movimientos;
        this.tickets = tickets;
        this.itemsTicket = itemsTicket;
        this.openFoodFacts = openFoodFacts;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductoDto> listar(String email) {
        Nevera despensa = propietarios.despensa(propietarios.usuario(email));
        return productos.findByNeveraIdOrderByNombreAsc(despensa.getId()).stream()
                .map(ProductoDto::desde)
                .toList();
    }

    @Override
    @Transactional
    public List<ProductoDto> registrarEntrada(String email, EntradaRequest request) {
        Usuario usuario = propietarios.usuario(email);
        Nevera despensa = propietarios.despensaBloqueada(usuario);
        Movimiento.Origen origen = request.origenOManual();

        // Agrupa líneas repetidas (p. ej. dos "Leche" en el mismo ticket) para hacer un solo movimiento
        Map<String, EntradaRequest.Linea> agrupadas = new LinkedHashMap<>();
        for (EntradaRequest.Linea l : request.items()) {
            String clave = clave(l.nombre());
            agrupadas.merge(clave, l, (a, b) -> new EntradaRequest.Linea(
                    a.nombre(), a.cantidad().add(b.cantidad()),
                    a.categoria() != null ? a.categoria() : b.categoria(),
                    a.unidad() != null ? a.unidad() : b.unidad(),
                    a.codigoBarras() != null ? a.codigoBarras() : b.codigoBarras(),
                    a.precioUnidad() != null ? a.precioUnidad() : b.precioUnidad()));
        }

        List<ProductoDto> resultado = new ArrayList<>();
        for (EntradaRequest.Linea linea : agrupadas.values()) {
            ProductoNevera p = localizarParaEntrada(despensa, linea);
            // Producto nuevo: cuando se acabe, la lista propone volver a comprar lo mismo que hoy
            // (2 leches → pide 2), en vez de 1 por defecto
            if (p.getId() == null && p.getStockIdeal() == null) {
                int comprado = linea.cantidad().setScale(0, RoundingMode.CEILING).intValue();
                if (comprado > 1) p.setStockIdeal(Math.min(comprado, 10000));
            }
            p.setCantidad(p.getCantidad().add(linea.cantidad()));
            if (vacio(p.getCategoria()) && !vacio(linea.categoria())) p.setCategoria(linea.categoria().trim());
            if (vacio(p.getUnidad()) && !vacio(linea.unidad())) p.setUnidad(linea.unidad().trim());
            if (vacio(p.getCodigoBarras()) && !vacio(linea.codigoBarras())) p.setCodigoBarras(linea.codigoBarras().trim());
            if (linea.precioUnidad() != null && linea.precioUnidad().signum() > 0) p.setPrecioUnidad(linea.precioUnidad());
            p = productos.save(p);

            movimientos.save(Movimiento.de(usuario, p, Movimiento.Tipo.ENTRADA, origen, linea.cantidad()));
            resultado.add(ProductoDto.desde(p));
        }

        if (origen == Movimiento.Origen.TICKET) guardarTicket(usuario, request);
        return resultado;
    }

    @Override
    @Transactional
    public List<ProductoDto> registrarSalida(String email, SalidaRequest request) {
        Usuario usuario = propietarios.usuario(email);
        Nevera despensa = propietarios.despensaBloqueada(usuario);
        Movimiento.Origen origen = request.origenOManual();

        List<ProductoDto> resultado = new ArrayList<>();
        for (SalidaRequest.Linea linea : request.items()) {
            ProductoNevera p = localizarParaSalida(despensa, linea);
            BigDecimal disponible = p.getCantidad();
            if (disponible.signum() <= 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "No queda " + p.getNombre() + " en la despensa");
            }
            BigDecimal sale = linea.cantidad().min(disponible);
            p.setCantidad(disponible.subtract(sale));
            p = productos.save(p);

            movimientos.save(Movimiento.de(usuario, p, Movimiento.Tipo.SALIDA, origen, sale));
            resultado.add(ProductoDto.desde(p));
        }
        return resultado;
    }

    @Override
    @Transactional
    public ProductoDto editar(String email, UUID productoId, EditarProductoRequest req) {
        Usuario usuario = propietarios.usuario(email);
        Nevera despensa = propietarios.despensaBloqueada(usuario);
        ProductoNevera p = productos.findByIdAndNeveraId(productoId, despensa.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Producto no encontrado"));

        if (req.nombre() != null && !req.nombre().isBlank() && !req.nombre().trim().equalsIgnoreCase(p.getNombre())) {
            String nuevo = req.nombre().trim();
            productos.findFirstByNeveraIdAndNombreIgnoreCase(despensa.getId(), nuevo)
                    .filter(otro -> !otro.getId().equals(p.getId()))
                    .ifPresent(otro -> {
                        throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya tienes un producto llamado " + otro.getNombre());
                    });
            p.setNombre(nuevo);
        } else if (req.nombre() != null && !req.nombre().isBlank()) {
            p.setNombre(req.nombre().trim()); // solo cambia mayúsculas/minúsculas
        }
        if (req.categoria() != null) p.setCategoria(req.categoria().isBlank() ? null : req.categoria().trim());
        if (req.unidad() != null) p.setUnidad(req.unidad().isBlank() ? null : req.unidad().trim());
        if (req.stockMinimo() != null) p.setStockMinimo(req.stockMinimo());
        if (req.stockIdeal() != null) p.setStockIdeal(req.stockIdeal() == 0 ? null : req.stockIdeal());
        if (req.autoCompra() != null) p.setAutoCompra(req.autoCompra());

        BigDecimal delta = null;
        if (req.cantidad() != null && req.cantidad().compareTo(p.getCantidad()) != 0) {
            delta = req.cantidad().subtract(p.getCantidad());
            p.setCantidad(req.cantidad());
        }
        ProductoNevera guardado = productos.save(p);
        if (delta != null) {
            movimientos.save(Movimiento.de(usuario, guardado, Movimiento.Tipo.AJUSTE, Movimiento.Origen.AJUSTE, delta));
        }
        return ProductoDto.desde(guardado);
    }

    @Override
    @Transactional
    public void eliminar(String email, UUID productoId) {
        Nevera despensa = propietarios.despensa(propietarios.usuario(email));
        ProductoNevera p = productos.findByIdAndNeveraId(productoId, despensa.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Producto no encontrado"));
        productos.delete(p);
    }

    @Override
    @Transactional(readOnly = true)
    public CodigoBarrasDto buscarCodigo(String email, String codigo) {
        if (codigo == null || !CODIGO_VALIDO.matcher(codigo).matches()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Código de barras no válido");
        }
        Nevera despensa = propietarios.despensa(propietarios.usuario(email));
        Optional<ProductoNevera> propio = productos.findFirstByNeveraIdAndCodigoBarras(despensa.getId(), codigo);
        if (propio.isPresent()) {
            ProductoNevera p = propio.get();
            return new CodigoBarrasDto(codigo, p.getNombre(), p.getCategoria(), p.getId());
        }
        return openFoodFacts.buscar(codigo)
                .map(off -> {
                    // Si ya hay un producto con ese nombre, se reutiliza para no duplicar
                    UUID existente = productos.findFirstByNeveraIdAndNombreIgnoreCase(despensa.getId(), off.nombre())
                            .map(ProductoNevera::getId).orElse(null);
                    return new CodigoBarrasDto(codigo, off.nombre(), off.categoria(), existente);
                })
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "No conocemos este código. Escribe el nombre y lo recordaremos."));
    }

    // ── Auxiliares ────────────────────────────────────────────────────────────

    private ProductoNevera localizarParaEntrada(Nevera despensa, EntradaRequest.Linea linea) {
        Optional<ProductoNevera> existente = Optional.empty();
        if (!vacio(linea.codigoBarras())) {
            existente = productos.findFirstByNeveraIdAndCodigoBarras(despensa.getId(), linea.codigoBarras().trim());
        }
        if (existente.isEmpty()) {
            existente = productos.findFirstByNeveraIdAndNombreIgnoreCase(despensa.getId(), linea.nombre().trim());
        }
        return existente.orElseGet(() -> {
            ProductoNevera nuevo = new ProductoNevera();
            nuevo.setNevera(despensa);
            nuevo.setNombre(capitalizar(linea.nombre().trim()));
            nuevo.setCantidad(BigDecimal.ZERO);
            return nuevo;
        });
    }

    private ProductoNevera localizarParaSalida(Nevera despensa, SalidaRequest.Linea linea) {
        Optional<ProductoNevera> p = Optional.empty();
        if (linea.productoId() != null) p = productos.findByIdAndNeveraId(linea.productoId(), despensa.getId());
        if (p.isEmpty() && !vacio(linea.nombre())) {
            p = productos.findFirstByNeveraIdAndNombreIgnoreCase(despensa.getId(), linea.nombre().trim());
        }
        return p.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                vacio(linea.nombre()) ? "Producto no encontrado" : linea.nombre().trim() + " no está en tu despensa"));
    }

    private void guardarTicket(Usuario usuario, EntradaRequest request) {
        Ticket t = new Ticket();
        t.setUsuario(usuario);
        t.setFecha(LocalDate.now());
        t.setTienda(vacio(request.tienda()) ? null : request.tienda().trim());
        tickets.save(t);
        for (EntradaRequest.Linea l : request.items()) {
            ItemTicket it = new ItemTicket();
            it.setTicket(t);
            it.setNombre(l.nombre().trim());
            it.setCategoria(l.categoria());
            it.setCantidad(Math.max(1, l.cantidad().setScale(0, RoundingMode.CEILING).intValue()));
            it.setPrecioUnidad(l.precioUnidad() != null ? l.precioUnidad() : BigDecimal.ZERO);
            itemsTicket.save(it);
        }
    }

    static String clave(String nombre) {
        return nombre == null ? "" : nombre.trim().toLowerCase(Locale.ROOT);
    }

    static String capitalizar(String s) {
        if (s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static boolean vacio(String s) {
        return s == null || s.isBlank();
    }
}
