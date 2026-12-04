package pe.com.eclipsesuites.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import pe.com.eclipsesuites.service.IClientePerfilService;
import pe.com.eclipsesuites.dto.response.PerfilClienteResponseDTO;
import pe.com.eclipsesuites.validation.TelefonoValidation;

@Controller
@RequiredArgsConstructor
public class ClientePerfilPageController {

    private final IClientePerfilService clientePerfilService;

    @GetMapping("/cliente/perfil")
    public String perfil(Authentication authentication, Model model) {
        String correo = authentication.getName();
        PerfilClienteResponseDTO perfil = clientePerfilService.obtenerPerfil(correo);
        model.addAttribute("perfil", perfil);
        model.addAttribute("paisTelefono", TelefonoValidation.inferirRegion(perfil.telefono()));
        model.addAttribute("reservas", clientePerfilService.listarReservas(correo));
        return "cliente/perfil";
    }
}
