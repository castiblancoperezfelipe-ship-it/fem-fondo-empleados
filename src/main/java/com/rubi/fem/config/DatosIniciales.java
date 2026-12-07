package com.rubi.fem.config;

import com.rubi.fem.modelo.*;
import com.rubi.fem.repositorio.AporteRepositorio;
import com.rubi.fem.repositorio.CargoRepositorio;
import com.rubi.fem.repositorio.CreditoRepositorio;
import com.rubi.fem.repositorio.EmpleadoRepositorio;
import com.rubi.fem.servicio.CreditoServicio;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Datos de prueba (TAREA 2 del taller): cargos y 7 empleados.
 * Solo se cargan la primera vez, cuando la tabla de empleados está vacía.
 * Los celulares son ficticios; cambien uno por el propio para probar el envío por WhatsApp.
 */
@Component
public class DatosIniciales implements CommandLineRunner {

    private final CargoRepositorio cargos;
    private final EmpleadoRepositorio empleados;
    private final AporteRepositorio aportes;
    private final CreditoRepositorio creditos;

    public DatosIniciales(CargoRepositorio cargos, EmpleadoRepositorio empleados,
                          AporteRepositorio aportes, CreditoRepositorio creditos) {
        this.cargos = cargos;
        this.empleados = empleados;
        this.aportes = aportes;
        this.creditos = creditos;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (empleados.count() > 0) return;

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

        // 6 meses de ahorro obligatorio (5% del salario) + algunos voluntarios
        List<Aporte> movimientos = new ArrayList<>();
        for (Empleado e : lista) {
            BigDecimal obligatorio = e.getSalario().multiply(new BigDecimal("0.05"));
            for (int m = 5; m >= 0; m--) {
                LocalDate fecha = hoy.minusMonths(m).withDayOfMonth(5);
                if (fecha.isAfter(hoy)) fecha = hoy;          // nunca aportes con fecha futura
                movimientos.add(new Aporte(e, obligatorio, fecha, TipoAporte.AHORRO_OBLIGATORIO));
            }
        }
        movimientos.add(new Aporte(lista.get(0), new BigDecimal("150000"), hoy.minusMonths(1), TipoAporte.AHORRO_VOLUNTARIO));
        movimientos.add(new Aporte(lista.get(3), new BigDecimal("400000"), hoy.minusMonths(2), TipoAporte.AHORRO_VOLUNTARIO));
        aportes.saveAll(movimientos);

        creditos.save(credito(lista.get(0), "1000000", 12, LineaCredito.LIBRE_INVERSION,
                EstadoCredito.APROBADO, hoy.minusMonths(3), 2));
        creditos.save(credito(lista.get(1), "600000", 6, LineaCredito.PRODUCTOS_RUBI,
                EstadoCredito.APROBADO, hoy.minusMonths(2), 1));
        creditos.save(credito(lista.get(3), "2500000", 24, LineaCredito.EDUCACION,
                EstadoCredito.SOLICITADO, hoy, 0));
    }

    private Credito credito(Empleado e, String monto, int plazo, LineaCredito linea,
                            EstadoCredito estado, LocalDate fecha, int cuotasPagadas) {
        Credito c = new Credito();
        c.setEmpleado(e);
        c.setMonto(new BigDecimal(monto));
        c.setPlazoMeses(plazo);
        c.setLinea(linea);
        c.setTasaMensual(CreditoServicio.tasaPara(linea));
        c.setEstado(estado);
        c.setFechaSolicitud(fecha);
        CreditoServicio.generarCuotas(c);
        for (int i = 0; i < cuotasPagadas; i++) {
            Cuota q = c.getCuotas().get(i);
            q.setPagada(true);
            q.setFechaPago(q.getFechaVencimiento());
        }
        return c;
    }
}
