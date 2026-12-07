package com.rubi.fem.controlador;

import com.rubi.fem.modelo.EstadoPrestamo;
import com.rubi.fem.repositorio.AporteRepositorio;
import com.rubi.fem.repositorio.ConsultasHibernate;
import com.rubi.fem.repositorio.PrestamoRepositorio;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class InicioControlador {

    private final ConsultasHibernate consultas;
    private final AporteRepositorio aportes;
    private final PrestamoRepositorio prestamos;

    public InicioControlador(ConsultasHibernate consultas, AporteRepositorio aportes,
                             PrestamoRepositorio prestamos) {
        this.consultas = consultas;
        this.aportes = aportes;
        this.prestamos = prestamos;
    }

    @GetMapping("/")
    public String inicio(Model model) {
        model.addAttribute("activo", "inicio");
        model.addAttribute("totalAhorrado", consultas.totalAhorrado());
        model.addAttribute("carteraVigente", consultas.carteraVigente());
        model.addAttribute("empleadosActivos", consultas.empleadosActivos());
        model.addAttribute("pendientes", prestamos.countByEstado(EstadoPrestamo.SOLICITADO));
        model.addAttribute("ahorroPorCargo", consultas.ahorroPorCargo());
        model.addAttribute("carteraPorTipo", consultas.carteraPorTipo());
        model.addAttribute("ultimosAportes", aportes.listarConEmpleado().stream().limit(6).toList());
        return "inicio";
    }
}
