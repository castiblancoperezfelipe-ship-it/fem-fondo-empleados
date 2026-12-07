package com.rubi.fem.controlador;

import com.rubi.fem.modelo.EstadoPrestamo;
import com.rubi.fem.repositorio.ConsultasHibernate;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/** RF-23 y las consultas de la sección 6.2 del taller. */
@Controller
public class ReportesControlador {

    /** Una fila del reporte por tipo: cantidad por estado, total y monto. */
    public record FilaTipo(String tipo, Map<EstadoPrestamo, Long> cantidad, long total, BigDecimal monto) { }

    /** Empleado con sus cuotas y el porcentaje que representan de su salario. */
    public record FilaCuotas(Long id, String nombre, BigDecimal salario, BigDecimal cuotas, BigDecimal porcentaje) { }

    private final ConsultasHibernate consultas;

    public ReportesControlador(ConsultasHibernate consultas) {
        this.consultas = consultas;
    }

    @GetMapping("/reportes")
    public String reportes(Model model) {
        model.addAttribute("activo", "reportes");

        // RF-23: préstamos por tipo y estado
        Map<String, Map<EstadoPrestamo, Long>> porTipo = new TreeMap<>();
        Map<String, BigDecimal> montoPorTipo = new HashMap<>();
        Map<EstadoPrestamo, Long> totalPorEstado = new EnumMap<>(EstadoPrestamo.class);
        for (Object[] f : consultas.prestamosPorTipoYEstado()) {
            String tipo = (String) f[0];
            EstadoPrestamo estado = (EstadoPrestamo) f[1];
            long n = ((Number) f[2]).longValue();
            porTipo.computeIfAbsent(tipo, t -> new EnumMap<>(EstadoPrestamo.class)).merge(estado, n, Long::sum);
            montoPorTipo.merge(tipo, (BigDecimal) f[3], BigDecimal::add);
            totalPorEstado.merge(estado, n, Long::sum);
        }
        List<FilaTipo> filas = new ArrayList<>();
        porTipo.forEach((tipo, mapa) -> filas.add(new FilaTipo(tipo, mapa,
                mapa.values().stream().mapToLong(Long::longValue).sum(), montoPorTipo.get(tipo))));
        model.addAttribute("estados", EstadoPrestamo.values());
        model.addAttribute("porTipo", filas);
        model.addAttribute("totalPorEstado", totalPorEstado);
        model.addAttribute("totalPrestamos", totalPorEstado.values().stream().mapToLong(Long::longValue).sum());

        // 6.2 (1): cuotas y porcentaje del salario
        List<FilaCuotas> cuotas = new ArrayList<>();
        for (Object[] f : consultas.cuotasVsSalario()) {
            BigDecimal salario = (BigDecimal) f[2];
            BigDecimal suma = new BigDecimal(f[3].toString());
            BigDecimal pct = salario.signum() == 0 ? BigDecimal.ZERO
                    : suma.multiply(BigDecimal.valueOf(100)).divide(salario, 1, RoundingMode.HALF_UP);
            cuotas.add(new FilaCuotas((Long) f[0], (String) f[1], salario, suma, pct));
        }
        model.addAttribute("cuotas", cuotas);

        // 6.2 (3) y (4)
        model.addAttribute("conDosFirmas", consultas.prestamosConDosFirmas());
        model.addAttribute("pendientes", consultas.prestamosPendientesDeFirma());
        model.addAttribute("recaudado", consultas.recaudadoPorTipo());
        return "reportes/reportes";
    }
}
