package com.blyp.service;

import com.blyp.config.PlanesConfig;
import com.blyp.model.FotoDespensa;
import com.blyp.model.Usuario;
import com.blyp.repository.FotoDespensaRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

/**
 * Cupo de dictados de la despensa (antes eran fotos; la tabla y los nombres internos siguen siendo «fotos»): un número por cada 12 meses (no por año natural, para que quien
 * empieza en diciembre no lo pierda en enero). Igual que los tickets, solo cuenta la foto que se guarda
 * y el cupo es uno por casa.
 */
@Service
public class CupoFotos {

    /** {@code proxima}: día en que vuelve a haber una foto libre, solo si ahora no queda ninguna. */
    public record Uso(int usados, int limite, LocalDate proxima) {
        public boolean agotado() { return usados >= limite; }
    }

    private final FotoDespensaRepository fotos;
    private final PlanesConfig planes;

    public CupoFotos(FotoDespensaRepository fotos, PlanesConfig planes) {
        this.fotos = fotos;
        this.planes = planes;
    }

    public Uso uso(Usuario duenoCasa) {
        LocalDate hoy = LocalDate.now();
        List<FotoDespensa> ultimas = fotos.findByUsuarioIdAndFechaGreaterThanEqualOrderByFechaAsc(
                duenoCasa.getId(), hoy.minusYears(1).plusDays(1));
        int limite = planes.getLimiteDictados(duenoCasa.getRole().name());
        LocalDate proxima = null;
        if (ultimas.size() >= limite && !ultimas.isEmpty()) {
            // El dictado que libera hueco es la que hace que sobren: con 2 de límite y 2 usadas, la más antigua
            proxima = ultimas.get(ultimas.size() - limite).getFecha().plusYears(1);
        }
        return new Uso(ultimas.size(), limite, proxima);
    }

    public void comprobar(Usuario duenoCasa) {
        Uso u = uso(duenoCasa);
        if (u.agotado()) {
            String cuando = u.proxima() != null
                    ? " El " + u.proxima().getDayOfMonth() + "/" + u.proxima().getMonthValue() + "/" + u.proxima().getYear() + " vuelves a tener uno."
                    : "";
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Ya has usado los " + u.limite() + " dictados de la despensa de este año." + cuando);
        }
    }

    public void registrar(Usuario duenoCasa) {
        fotos.save(FotoDespensa.de(duenoCasa.getId(), LocalDate.now()));
    }
}
