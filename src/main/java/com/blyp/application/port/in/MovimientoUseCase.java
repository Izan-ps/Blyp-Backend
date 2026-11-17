package com.blyp.application.port.in;

import com.blyp.dto.MovimientoDto;
import com.blyp.dto.ResumenDto;
import com.blyp.model.Movimiento;

import java.util.List;

/** Historial de entradas y salidas y resumen de actividad. */
public interface MovimientoUseCase {
    List<MovimientoDto> listar(String email, int dias, Movimiento.Tipo tipo);
    ResumenDto resumen(String email);
}
