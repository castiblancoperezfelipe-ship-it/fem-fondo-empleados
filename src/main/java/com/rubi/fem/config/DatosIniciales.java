package com.rubi.fem.config;

import com.rubi.fem.modelo.*;
import com.rubi.fem.repositorio.AfiliacionRepositorio;
import com.rubi.fem.repositorio.AporteRepositorio;
import com.rubi.fem.repositorio.CargoRepositorio;
import com.rubi.fem.repositorio.FirmaRepositorio;
import com.rubi.fem.repositorio.PrestamoRepositorio;
import com.rubi.fem.repositorio.EmpleadoRepositorio;
import com.rubi.fem.repositorio.TipoPrestamoRepositorio;
import com.rubi.fem.servicio.PrestamoServicio;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

/**
 * Datos de prueba (TAREA 2 del taller): tipos de préstamo, cargos, 7 empleados
 * (6 afiliados al fondo y 1 sin afiliar, para probar RN-02), aportes y préstamos.
 * Solo se cargan la primera vez, cuando la tabla de empleados está vacía.
 * Los celulares son ficticios; cambien uno por el propio para probar el envío por WhatsApp.
 */
@Component
public class DatosIniciales implements CommandLineRunner {

    private final CargoRepositorio cargos;
    private final EmpleadoRepositorio empleados;
    private final AporteRepositorio aportes;
    private final PrestamoRepositorio prestamos;
    private final TipoPrestamoRepositorio tipos;
    private final AfiliacionRepositorio afiliaciones;
    private final FirmaRepositorio firmas;

    public DatosIniciales(CargoRepositorio cargos, EmpleadoRepositorio empleados,
                          AporteRepositorio aportes, PrestamoRepositorio prestamos,
                          TipoPrestamoRepositorio tipos, AfiliacionRepositorio afiliaciones,
                          FirmaRepositorio firmas) {
        this.firmas = firmas;
        this.cargos = cargos;
        this.empleados = empleados;
        this.aportes = aportes;
        this.prestamos = prestamos;
        this.tipos = tipos;
        this.afiliaciones = afiliaciones;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (empleados.count() > 0) return;

        // Tipos de préstamo del script del taller (RF-08)
        TipoPrestamo vehiculo  = tipos.save(new TipoPrestamo("Vehiculo",  new BigDecimal("80000000"), 60, new BigDecimal("1.20")));
        TipoPrestamo libre     = tipos.save(new TipoPrestamo("Libre",     new BigDecimal("20000000"), 36, new BigDecimal("1.80")));
        TipoPrestamo educativo = tipos.save(new TipoPrestamo("Educativo", new BigDecimal("15000000"), 48, new BigDecimal("0.90")));
        TipoPrestamo libranza  = tipos.save(new TipoPrestamo("Libranza",  new BigDecimal("10000000"), 24, new BigDecimal("1.50")));

        Cargo gerente    = cargos.save(new Cargo("Gerente del fondo", new BigDecimal("9500000")));
        Cargo desarrollo = cargos.save(new Cargo("Desarrollador de software", new BigDecimal("6200000")));
        Cargo datos      = cargos.save(new Cargo("Analista de datos", new BigDecimal("5400000")));
        Cargo soporte    = cargos.save(new Cargo("Ingeniero de soporte", new BigDecimal("4100000")));
        Cargo ux         = cargos.save(new Cargo("Diseñador UX", new BigDecimal("4800000")));
        Cargo auxiliar   = cargos.save(new Cargo("Auxiliar administrativo", new BigDecimal("2300000")));

        LocalDate hoy = LocalDate.now();
        List<Empleado> lista = empleados.saveAll(List.of(
            new Empleado("1052390111", "Valentina", "Ríos Gómez", "3101110001", "valentina.rios@fem.com.co",
                    "Cra 10 # 15-20, Duitama", LocalDate.of(1994, 3, 12), desarrollo, new BigDecimal("6200000")),
            new Empleado("1052390222", "Camilo", "Suárez Pinto", "3101110002", "camilo.suarez@fem.com.co",
                    "Calle 8 # 4-31, Sogamoso", LocalDate.of(1990, 7, 25), datos, new BigDecimal("5400000")),
            new Empleado("1052390333", "Laura", "Medina Rojas", "3101110003", "laura.medina@fem.com.co",
                    "Av. Las Américas # 22-10, Duitama", LocalDate.of(1998, 11, 2), auxiliar, new BigDecimal("2300000")),
            new Empleado("1052390444", "Daniela", "Cárdenas Vargas", "3101110004", "daniela.cardenas@fem.com.co",
                    "Calle 20 # 9-45, Tunja", LocalDate.of(1985, 5, 18), gerente, new BigDecimal("9500000")),
            new Empleado("1052390555", "Santiago", "Pérez Niño", "3101110005", "santiago.perez@fem.com.co",
                    "Cra 5 # 12-08, Paipa", LocalDate.of(1996, 1, 30), soporte, new BigDecimal("4100000")),
            new Empleado("1052390666", "Mariana", "López Castro", "3101110006", "mariana.lopez@fem.com.co",
                    "Calle 14 # 11-60, Tunja", LocalDate.of(1993, 9, 9), ux, new BigDecimal("4800000")),
            new Empleado("1052390777", "Julián", "Becerra Mora", "3101110007", null,
                    null, LocalDate.of(2000, 4, 14), soporte, new BigDecimal("3900000"))
        ));

        // Los 6 primeros se afilian hace 6 meses con un aporte mensual del 5% del salario.
        // Julián (el último) queda sin afiliar.
        List<Aporte> movimientos = new ArrayList<>();
        for (Empleado e : lista.subList(0, 6)) {
            BigDecimal aporteMensual = e.getSalario().multiply(new BigDecimal("0.05")).setScale(0);
            // Los aportes de los 6 meses ANTERIORES; el del mes actual lo genera la nómina (RF-21)
            Afiliacion af = new Afiliacion(e, hoy.minusMonths(6).withDayOfMonth(1), aporteMensual);
            for (int m = 6; m >= 1; m--) {
                LocalDate fecha = hoy.minusMonths(m).withDayOfMonth(5);
                movimientos.add(new Aporte(e, aporteMensual, fecha, TipoAporte.AHORRO_OBLIGATORIO));
                af.abonar(aporteMensual);                     // el saldo es la suma de sus aportes
            }
            afiliaciones.save(af);
            e.setAfiliacion(af);
        }
        movimientos.add(new Aporte(lista.get(0), new BigDecimal("150000"), hoy.minusMonths(1), TipoAporte.AHORRO_VOLUNTARIO));
        lista.get(0).getAfiliacion().abonar(new BigDecimal("150000"));
        movimientos.add(new Aporte(lista.get(3), new BigDecimal("400000"), hoy.minusMonths(2), TipoAporte.AHORRO_VOLUNTARIO));
        lista.get(3).getAfiliacion().abonar(new BigDecimal("400000"));
        aportes.saveAll(movimientos);

        // Un préstamo en cada estado: en pago, aprobado (sin cuotas pagadas) y solicitado
        // Los aprobados ya traen sus dos firmas (RN-08): la del empleado y la de la gerente (Daniela).
        // El solicitado es de Mariana: queda listo para probar la doble firma con código.
        Empleado gerenteFondo = lista.get(3);
        for (Prestamo p : List.of(
                prestamo(lista.get(0), "1000000", 12, libre, EstadoPrestamo.EN_PAGO, hoy.minusMonths(3), 2),
                prestamo(lista.get(1), "600000", 6, libranza, EstadoPrestamo.EN_PAGO, hoy.minusMonths(2), 1),
                prestamo(lista.get(4), "8000000", 48, vehiculo, EstadoPrestamo.APROBADO, hoy.minusDays(10), 0))) {
            prestamos.save(p);
            LocalDateTime firmado = p.getFechaSolicitud().atTime(9, 30);
            firmas.save(firmaHecha(p, Firma.Firmante.EMPLEADO, p.getEmpleado(), firmado));
            firmas.save(firmaHecha(p, Firma.Firmante.GERENTE, gerenteFondo, firmado.plusHours(2)));
        }
        prestamos.save(prestamo(lista.get(5), "2500000", 24, educativo,
                EstadoPrestamo.SOLICITADO, hoy, 0));
    }

    private static final SecureRandom ALEATORIO = new SecureRandom();

    private static Firma firmaHecha(Prestamo p, Firma.Firmante quien, Empleado e, LocalDateTime cuando) {
        Firma f = new Firma(Firma.TipoDocumento.PRESTAMO, p.getId(), quien, e.getNombreCompleto(), e.getCelular(),
                String.format("%06d", ALEATORIO.nextInt(1_000_000)), cuando.minusMinutes(3));
        f.setEstado(Firma.Estado.FIRMADO);
        f.setFirmadoEl(cuando);
        return f;
    }

    private Prestamo prestamo(Empleado e, String monto, int plazo, TipoPrestamo tipo,
                            EstadoPrestamo estado, LocalDate fecha, int cuotasPagadas) {
        Prestamo c = new Prestamo();
        c.setEmpleado(e);
        c.setMonto(new BigDecimal(monto));
        c.setPlazoMeses(plazo);
        c.setTipo(tipo);
        c.setTasaMensual(tipo.getTasa());
        c.setEstado(estado);
        c.setFechaSolicitud(fecha);
        PrestamoServicio.generarCuotas(c);
        for (int i = 0; i < cuotasPagadas; i++) {
            Cuota q = c.getCuotas().get(i);
            q.setPagada(true);
            q.setFechaPago(q.getFechaVencimiento());
        }
        return c;
    }
}
