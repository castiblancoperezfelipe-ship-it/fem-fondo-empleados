package com.rubi.fem.servicio;

import com.rubi.fem.modelo.*;
import com.rubi.fem.repositorio.DescuentoNominaRepositorio;
import com.rubi.fem.repositorio.EmpleadoRepositorio;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * RF-21: descuentos por nómina de un período = aporte al fondo + cuota de los préstamos aprobados.
 *
 * Reglas:
 *  - RN-09: solo se descuentan préstamos APROBADOS (con las dos firmas) o EN PAGO que estén marcados
 *    para descuento por nómina. Un préstamo solicitado o sin las dos firmas no se descuenta.
 *  - Un período se genera una sola vez y sus descuentos no se borran (RN-10).
 *  - Al generar, el aporte se abona al ahorro del empleado y la cuota se da por pagada.
 */
@Service
public class NominaServicio {

    /** Resultado de generar un período. */
    public record Generacion(String periodo, int empleados, int descuentos, BigDecimal total, List<String> omitidos) { }

    private final DescuentoNominaRepositorio descuentos;
    private final EmpleadoRepositorio empleados;
    private final AfiliacionServicio afiliaciones;
    private final PrestamoServicio prestamos;

    public NominaServicio(DescuentoNominaRepositorio descuentos, EmpleadoRepositorio empleados,
                          AfiliacionServicio afiliaciones, PrestamoServicio prestamos) {
        this.descuentos = descuentos;
        this.empleados = empleados;
        this.afiliaciones = afiliaciones;
        this.prestamos = prestamos;
    }

    /** Convierte "2026-12" en un período válido; si viene vacío usa el mes actual. */
    public static YearMonth periodo(String texto) {
        if (texto == null || texto.isBlank()) return YearMonth.now();
        try {
            return YearMonth.parse(texto.trim());
        } catch (DateTimeParseException e) {
            throw new ReglaNegocioException("periodo", "El período debe tener el formato AAAA-MM, por ejemplo 2026-12");
        }
    }

    @Transactional
    public Generacion generar(String textoPeriodo) {
        YearMonth periodo = periodo(textoPeriodo);
        if (periodo.isAfter(YearMonth.now()))
            throw new ReglaNegocioException("periodo", "No se puede generar la nómina de un período futuro");
        String clave = periodo.toString();
        if (descuentos.existsByPeriodo(clave))
            throw new ReglaNegocioException("periodo", "Los descuentos de " + clave
                    + " ya se generaron. Un período se genera una sola vez.");

        LocalDate hoy = LocalDate.now();
        LocalDateTime ahora = LocalDateTime.now();
        List<String> omitidos = new ArrayList<>();
        int conDescuento = 0, cantidad = 0;
        BigDecimal total = BigDecimal.ZERO;

        for (Empleado e : empleados.findAllByOrderByApellidosAsc()) {
            if (!e.isActivo()) continue;                          // un inactivo no está en la nómina
            boolean tuvo = false;

            // 1) Aporte mensual al fondo: se abona al ahorro del afiliado
            if (e.isAfiliado()) {
                BigDecimal aporte = e.getAfiliacion().getAporteMensual();
                afiliaciones.registrarAporte(e.getId(), aporte, TipoAporte.AHORRO_OBLIGATORIO, hoy);
                descuentos.save(new DescuentoNomina(clave, e, null, null, DescuentoNomina.Concepto.APORTE, aporte, ahora));
                total = total.add(aporte);
                cantidad++;
                tuvo = true;
            }

            // 2) Cuota de cada préstamo aprobado con descuento por nómina
            for (Prestamo p : e.getPrestamos()) {
                if (!p.isDescuentaNomina()) continue;
                if (!p.isVigente()) continue;                     // RN-09: solicitados, rechazados y pagados no
                if (!prestamos.firmadoPorAmbos(p.getId())) {      // RN-09: sin las dos firmas no se descuenta
                    omitidos.add("Préstamo #" + p.getId() + " de " + e.getNombreCompleto() + ": le faltan firmas");
                    continue;
                }
                Cuota q = p.getProximaCuota();
                if (q == null) continue;
                prestamos.pagarCuota(q.getId());                  // la cuota queda pagada; el préstamo pasa a "en pago"
                descuentos.save(new DescuentoNomina(clave, e, p, q.getNumero(), DescuentoNomina.Concepto.CUOTA,
                        q.getValorCuota(), ahora));
                total = total.add(q.getValorCuota());
                cantidad++;
                tuvo = true;
            }
            if (tuvo) conDescuento++;
        }
        if (cantidad == 0)
            throw new ReglaNegocioException("No hay empleados activos afiliados ni préstamos para descontar");
        return new Generacion(clave, conDescuento, cantidad, total, omitidos);
    }

    @Transactional(readOnly = true)
    public List<DescuentoNomina> delPeriodo(String periodo) {
        return descuentos.delPeriodo(periodo);
    }

    @Transactional(readOnly = true)
    public List<String> periodosGenerados() {
        return descuentos.periodosGenerados();
    }
}
