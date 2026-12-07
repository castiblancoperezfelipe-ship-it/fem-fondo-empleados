package com.rubi.fem.config;

import com.rubi.fem.modelo.*;
import com.rubi.fem.repositorio.AsociadoRepositorio;
import com.rubi.fem.repositorio.CreditoRepositorio;
import com.rubi.fem.servicio.CreditoServicio;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Carga datos de ejemplo la primera vez (si la tabla de asociados está vacía). */
@Component
public class DatosIniciales implements CommandLineRunner {

    private final AsociadoRepositorio asociados;
    private final CreditoRepositorio creditos;

    public DatosIniciales(AsociadoRepositorio asociados, CreditoRepositorio creditos) {
        this.asociados = asociados;
        this.creditos = creditos;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (asociados.count() > 0) return;

        LocalDate hoy = LocalDate.now();
        List<Asociado> lista = List.of(
            new Asociado("1052390111", "Valentina", "Ríos Gómez", "Asesora de belleza", "Tienda Duitama Centro",
                    "valentina.rios@rubicosmeticos.co", new BigDecimal("1800000"), hoy.minusYears(3)),
            new Asociado("1052390222", "Camila", "Suárez Pinto", "Maquilladora profesional", "Tienda Sogamoso",
                    "camila.suarez@rubicosmeticos.co", new BigDecimal("2200000"), hoy.minusYears(2)),
            new Asociado("1052390333", "Laura", "Medina Rojas", "Cajera", "Tienda Duitama Centro",
                    "laura.medina@rubicosmeticos.co", new BigDecimal("1500000"), hoy.minusMonths(14)),
            new Asociado("1052390444", "Daniela", "Cárdenas Vargas", "Jefe de tienda", "Tienda Tunja",
                    "daniela.cardenas@rubicosmeticos.co", new BigDecimal("3100000"), hoy.minusYears(5)),
            new Asociado("1052390555", "Santiago", "Pérez Niño", "Auxiliar de bodega", "Bodega Principal",
                    "santiago.perez@rubicosmeticos.co", new BigDecimal("1450000"), hoy.minusMonths(10)),
            new Asociado("1052390666", "Mariana", "López Castro", "Asesora de skincare", "Tienda Tunja",
                    "mariana.lopez@rubicosmeticos.co", new BigDecimal("1900000"), hoy.minusYears(1))
        );

        // 6 meses de ahorro obligatorio (5% del salario) + algunos voluntarios
        for (Asociado a : lista) {
            BigDecimal obligatorio = a.getSalario().multiply(new BigDecimal("0.05"));
            for (int m = 5; m >= 0; m--) {
                LocalDate fecha = hoy.minusMonths(m).withDayOfMonth(5);
                if (fecha.isAfter(hoy)) fecha = hoy;          // nunca aportes con fecha futura
                Aporte ap = new Aporte(a, obligatorio, fecha, TipoAporte.AHORRO_OBLIGATORIO);
                a.getAportes().add(ap);
            }
        }
        lista.get(0).getAportes().add(new Aporte(lista.get(0), new BigDecimal("150000"),
                hoy.minusMonths(1), TipoAporte.AHORRO_VOLUNTARIO));
        lista.get(3).getAportes().add(new Aporte(lista.get(3), new BigDecimal("400000"),
                hoy.minusMonths(2), TipoAporte.AHORRO_VOLUNTARIO));

        asociados.saveAll(lista);   // cascade: guarda asociados y sus aportes

        creditos.save(credito(lista.get(0), "1000000", 12, LineaCredito.LIBRE_INVERSION,
                EstadoCredito.APROBADO, hoy.minusMonths(3), 2));
        creditos.save(credito(lista.get(1), "600000", 6, LineaCredito.PRODUCTOS_RUBI,
                EstadoCredito.APROBADO, hoy.minusMonths(2), 1));
        creditos.save(credito(lista.get(3), "2500000", 24, LineaCredito.EDUCACION,
                EstadoCredito.SOLICITADO, hoy, 0));
    }

    private Credito credito(Asociado a, String monto, int plazo, LineaCredito linea,
                            EstadoCredito estado, LocalDate fecha, int cuotasPagadas) {
        Credito c = new Credito();
        c.setAsociado(a);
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
