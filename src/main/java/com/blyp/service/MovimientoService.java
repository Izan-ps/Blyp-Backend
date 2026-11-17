package com.blyp.service;

import com.blyp.application.port.in.MovimientoUseCase;
import com.blyp.dto.MovimientoDto;
import com.blyp.dto.ResumenDto;
import com.blyp.model.Movimiento;
import com.blyp.model.Nevera;
import com.blyp.model.ProductoNevera;
import com.blyp.model.Usuario;
import com.blyp.repository.ItemCompraRepository;
import com.blyp.repository.MovimientoRepository;
import com.blyp.repository.ProductoNeveraRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
public class MovimientoService implements MovimientoUseCase {

    private static final int MAX_RESULTADOS = 500;

    private final Propietarios propietarios;
    private final MovimientoRepository movimientos;
    private final ProductoNeveraRepository productos;
    private final ItemCompraRepository itemsCompra;

    public MovimientoService(Propietarios propietarios,
                             MovimientoRepository movimientos,
                             ProductoNeveraRepository productos,
                             ItemCompraRepository itemsCompra) {
        this.propietarios = propietarios;
        this.movimientos = movimientos;
        this.productos = productos;
        this.itemsCompra = itemsCompra;
    }

    @Override
    @Transactional(readOnly = true)
    public List<MovimientoDto> listar(String email, int dias, Movimiento.Tipo tipo) {
        Usuario usuario = propietarios.usuario(email);
        int acotado = Math.max(1, Math.min(dias, 366));
        LocalDateTime desde = LocalDateTime.now().minusDays(acotado);
        return movimientos.buscar(usuario.getId(), desde, tipo, PageRequest.of(0, MAX_RESULTADOS)).stream()
                .map(MovimientoDto::desde)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ResumenDto resumen(String email) {
        Usuario usuario = propietarios.usuario(email);
        Nevera nevera = propietarios.despensa(usuario);
        List<ProductoNevera> todos = productos.findByNeveraIdOrderByNombreAsc(nevera.getId());

        Set<String> enLista = new HashSet<>();
        todos.stream().filter(ProductoNevera::necesitaReponer).forEach(p -> enLista.add(DespensaService.clave(p.getNombre())));
        itemsCompra.findByUsuarioIdOrderByCreadoEnAsc(usuario.getId()).forEach(i -> enLista.add(DespensaService.clave(i.getNombre())));
        int bajoMinimo = (int) todos.stream().filter(ProductoNevera::necesitaReponer).count();

        LocalDateTime semana = LocalDateTime.now().minusDays(7);
        List<ResumenDto.Consumo> top = movimientos
                .masConsumidos(usuario.getId(), LocalDateTime.now().minusDays(30), PageRequest.of(0, 5)).stream()
                .map(r -> new ResumenDto.Consumo((String) r[0], ((BigDecimal) r[1]).stripTrailingZeros()))
                .toList();

        return new ResumenDto(
                todos.size(),
                bajoMinimo,
                enLista.size(),
                movimientos.contar(usuario.getId(), Movimiento.Tipo.ENTRADA, semana),
                movimientos.contar(usuario.getId(), Movimiento.Tipo.SALIDA, semana),
                movimientos.ultimaFecha(usuario.getId(), Movimiento.Origen.COMPRA),
                top);
    }
}
