package com.rubi.fem.controlador;

import com.rubi.fem.modelo.EstadoCredito;
import com.rubi.fem.repositorio.AporteRepositorio;
import com.rubi.fem.repositorio.ConsultasHibernate;
import com.rubi.fem.repositorio.CreditoRepositorio;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class InicioControlador {

    private final ConsultasHibernate consultas;
    private final AporteRepositorio aportes;
    private final CreditoRepositorio creditos;

    public InicioControlador(ConsultasHibernate consultas, AporteRepositorio aportes,
                             CreditoRepositorio creditos) {
        this.consultas = consultas;
        this.aportes = aportes;
        this.creditos = creditos;
    }

    @GetMapping("/")
    public String inicio(Model model) {
        model.addAttribute("activo", "inicio");
        model.addAttribute("totalAhorrado", consultas.totalAhorrado());
        model.addAttribute("carteraVigente", consultas.carteraVigente());
        model.addAttribute("asociadosActivos", consultas.asociadosActivos());
        model.addAttribute("pendientes", creditos.countByEstado(EstadoCredito.SOLICITADO));
        model.addAttribute("ahorroPorTienda", consultas.ahorroPorTienda());
        model.addAttribute("carteraPorLinea", consultas.carteraPorLinea());
        model.addAttribute("ultimosAportes", aportes.listarConAsociado().stream().limit(6).toList());
        return "inicio";
    }
}
