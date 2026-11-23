package com.blyp.service;

import com.blyp.model.Usuario;
import com.blyp.repository.*;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Borra todos los datos de un usuario en orden (hijos antes que padres) para respetar las claves ajenas. */
@Component
public class BorradoDatos {

    private final MovimientoRepository movimientos;
    private final ItemCompraRepository itemsCompra;
    private final ItemTicketRepository itemsTicket;
    private final TicketRepository tickets;
    private final ProductoNeveraRepository productos;
    private final NeveraRepository neveras;
    private final CodigoProductoRepository codigos;
    private final FotoDespensaRepository fotos;

    public BorradoDatos(MovimientoRepository movimientos, ItemCompraRepository itemsCompra,
                        ItemTicketRepository itemsTicket, TicketRepository tickets,
                        ProductoNeveraRepository productos, NeveraRepository neveras,
                        CodigoProductoRepository codigos, FotoDespensaRepository fotos) {
        this.codigos = codigos;
        this.fotos = fotos;
        this.movimientos = movimientos;
        this.itemsCompra = itemsCompra;
        this.itemsTicket = itemsTicket;
        this.tickets = tickets;
        this.productos = productos;
        this.neveras = neveras;
    }

    @Transactional
    public void borrarTodo(Usuario usuario) {
        movimientos.borrarDeUsuario(usuario.getId());
        itemsCompra.borrarDeUsuario(usuario.getId());
        itemsTicket.borrarDeUsuario(usuario.getId());
        tickets.deleteAll(tickets.findByUsuarioId(usuario.getId()));
        fotos.borrarDeUsuario(usuario.getId());
        neveras.findByUsuarioId(usuario.getId()).ifPresent(n -> {
            codigos.borrarDeNevera(n.getId());
            productos.borrarDeNevera(n.getId());
            neveras.delete(n);
        });
    }
}
