package com.blyp.service;

import com.blyp.dto.ProductoNeveraDto;
import com.blyp.dto.ProductoRequest;
import com.blyp.model.Nevera;
import com.blyp.model.ProductoNevera;
import com.blyp.model.Usuario;
import com.blyp.repository.NeveraRepository;
import com.blyp.repository.ProductoNeveraRepository;
import com.blyp.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class NeveraService implements com.blyp.application.port.in.NeveraUseCase {

    private static final Logger log = LoggerFactory.getLogger(NeveraService.class);

    private final NeveraRepository neveraRepository;
    private final ProductoNeveraRepository productoRepository;
    private final UsuarioRepository usuarioRepository;
    private final MensajeService mensajeService;

    public NeveraService(NeveraRepository neveraRepository,
                         ProductoNeveraRepository productoRepository,
                         UsuarioRepository usuarioRepository,
                         MensajeService mensajeService) {
        this.neveraRepository  = neveraRepository;
        this.productoRepository = productoRepository;
        this.usuarioRepository  = usuarioRepository;
        this.mensajeService    = mensajeService;
    }

    /** Devuelve todos los productos de la nevera del usuario, creándola si aún no existe. */
    public List<ProductoNeveraDto> listarProductos(String email) {
        Nevera nevera = obtenerOCrearNevera(email);
        return productoRepository.findByNeveraId(nevera.getId())
                .stream()
                .map(p -> new ProductoNeveraDto(p.getId(), p.getNombre(), p.getCantidad(), p.getCategoria(), p.getCodigoBarras(), p.getStockMinimo(), p.getPrecioUnidad()))
                .toList();
    }

    /** Añade un producto o incrementa su cantidad si ya existe uno con el mismo nombre. */
    @Transactional
    public ProductoNeveraDto añadirProducto(String email, ProductoRequest request) {
        Nevera nevera = obtenerOCrearNevera(email);

        java.util.Optional<ProductoNevera> existente = productoRepository
                .findByNeveraIdAndNombreIgnoreCase(nevera.getId(), request.getNombre());

        if (existente.isPresent()) {
            ProductoNevera producto = existente.get();
            producto.setCantidad(producto.getCantidad().add(request.getCantidad()));
            if (request.getPrecioUnidad() != null) producto.setPrecioUnidad(request.getPrecioUnidad());
            ProductoNevera guardado = productoRepository.save(producto);
            return new ProductoNeveraDto(guardado.getId(), guardado.getNombre(), guardado.getCantidad(), guardado.getCategoria(), guardado.getCodigoBarras(), guardado.getStockMinimo(), guardado.getPrecioUnidad());
        }

        ProductoNevera producto = new ProductoNevera();
        producto.setNevera(nevera);
        producto.setNombre(request.getNombre());
        producto.setCantidad(request.getCantidad());
        producto.setCategoria(request.getCategoria());
        producto.setCodigoBarras(request.getCodigoBarras());
        if (request.getPrecioUnidad() != null) producto.setPrecioUnidad(request.getPrecioUnidad());

        ProductoNevera guardado = productoRepository.save(producto);
        return new ProductoNeveraDto(guardado.getId(), guardado.getNombre(), guardado.getCantidad(), guardado.getCategoria(), guardado.getCodigoBarras(), guardado.getStockMinimo(), guardado.getPrecioUnidad());
    }

    /** Actualiza los campos del producto y genera un aviso de stock bajo si la cantidad cae por debajo del mínimo. */
    @Transactional
    public ProductoNeveraDto editarProducto(String email, UUID productoId, ProductoRequest request) {
        ProductoNevera producto = productoRepository.findById(productoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Producto no encontrado"));

        verificarPropietario(producto, email);

        BigDecimal cantidadAnterior = producto.getCantidad();
        if (request.getNombre() != null) producto.setNombre(request.getNombre());
        if (request.getCategoria() != null) producto.setCategoria(request.getCategoria());
        producto.setCantidad(request.getCantidad());
        producto.setStockMinimo(request.getStockMinimo());
        if (request.getPrecioUnidad() != null) producto.setPrecioUnidad(request.getPrecioUnidad());

        ProductoNevera guardado = productoRepository.save(producto);

        Integer minimo = guardado.getStockMinimo();
        log.info("[Stock] {} | cantidad: {} | cantidadAnterior: {} | minimo: {}", guardado.getNombre(), guardado.getCantidad(), cantidadAnterior, minimo);
        if (minimo != null
                && guardado.getCantidad().compareTo(BigDecimal.valueOf(minimo)) <= 0
                && guardado.getCantidad().compareTo(cantidadAnterior) < 0) {
            try {
                Usuario usuario = usuarioRepository.findByEmail(email)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
                String cantStr = guardado.getCantidad().stripTrailingZeros().toPlainString();
                String texto = "Stock bajo: solo " + cantStr + " ud"
                        + (guardado.getCantidad().compareTo(BigDecimal.ONE) != 0 ? "s" : "") + " de " + guardado.getNombre() + ".";
                mensajeService.crear(usuario, texto, "warning");
                log.info("[Stock] Mensaje creado para {}", guardado.getNombre());
            } catch (Exception e) {
                log.error("[Stock] Error creando mensaje: {}", e.getMessage());
            }
        }

        return new ProductoNeveraDto(guardado.getId(), guardado.getNombre(), guardado.getCantidad(), guardado.getCategoria(), guardado.getCodigoBarras(), guardado.getStockMinimo(), guardado.getPrecioUnidad());
    }

    /** Busca un producto por código de barras en la nevera del usuario; devuelve vacío si no existe. */
    public java.util.Optional<ProductoNeveraDto> buscarPorCodigoBarras(String email, String codigo) {
        Nevera nevera = obtenerOCrearNevera(email);
        return productoRepository.findByNeveraIdAndCodigoBarras(nevera.getId(), codigo)
                .map(p -> new ProductoNeveraDto(p.getId(), p.getNombre(), p.getCantidad(), p.getCategoria(), p.getCodigoBarras(), p.getStockMinimo(), p.getPrecioUnidad()));
    }

    /** Elimina un producto de la nevera verificando previamente que pertenece al usuario. */
    @Transactional
    public void eliminarProducto(String email, UUID productoId) {
        ProductoNevera producto = productoRepository.findById(productoId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Producto no encontrado"));

        verificarPropietario(producto, email);
        productoRepository.delete(producto);
    }

    private Nevera obtenerOCrearNevera(String email) {
        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario no encontrado"));

        Optional<Nevera> existente = neveraRepository.findByUsuarioId(usuario.getId());
        if (existente.isPresent()) return existente.get();

        try {
            Nevera nueva = new Nevera();
            nueva.setUsuario(usuario);
            return neveraRepository.saveAndFlush(nueva);
        } catch (DataIntegrityViolationException e) {
            return neveraRepository.findByUsuarioId(usuario.getId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Error al crear la nevera"));
        }
    }

    private void verificarPropietario(ProductoNevera producto, String email) {
        String emailPropietario = producto.getNevera().getUsuario().getEmail();
        if (!emailPropietario.equals(email)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tienes acceso a este producto");
        }
    }
}
