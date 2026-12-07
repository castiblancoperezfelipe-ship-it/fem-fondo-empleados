package com.rubi.fem.controlador;

import com.rubi.fem.servicio.ReglaNegocioException;
import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** Muestra una página amable cuando algo no existe o la dirección está mal escrita. */
@ControllerAdvice
public class ManejoErrores {

    /** Quita espacios al inicio y al final de todo texto que llega de un formulario ("  " pasa a null). */
    @InitBinder
    public void limpiarTextos(WebDataBinder binder) {
        binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String noEncontrado(IllegalArgumentException e, Model model) {
        model.addAttribute("titulo", "No encontramos eso");
        model.addAttribute("mensaje", e.getMessage());
        return "error-negocio";
    }

    @ExceptionHandler(ReglaNegocioException.class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_ENTITY)
    public String reglaNegocio(ReglaNegocioException e, Model model) {
        model.addAttribute("titulo", "No se pudo completar");
        model.addAttribute("mensaje", e.getMessage());
        return "error-negocio";
    }

    /** Por ejemplo /prestamos/abc o ?estado=XYZ */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public String direccionInvalida(MethodArgumentTypeMismatchException e, Model model) {
        model.addAttribute("titulo", "Dirección no válida");
        model.addAttribute("mensaje", "El valor «" + e.getValue() + "» no es válido para " + e.getName() + ".");
        return "error-negocio";
    }
}
