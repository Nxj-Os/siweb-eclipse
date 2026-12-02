package pe.com.eclipsesuites.controller;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Contenedor público de la página de room service (Figma C-09). La API
 * valida el check-in o el QR antes de revelar la carta y vuelve a validar
 * el acceso mientras la página permanece abierta.
 */
@Controller
public class MenuSuitePageController {

    @GetMapping("/menu-suite")
    public String menuSuite(Authentication authentication, Model model) {
        boolean logueado = authentication != null
                && authentication.isAuthenticated()
                && !"anonymousUser".equals(authentication.getPrincipal());
        model.addAttribute("logueado", logueado);
        return "roomservice/menu-suite";
    }
}
