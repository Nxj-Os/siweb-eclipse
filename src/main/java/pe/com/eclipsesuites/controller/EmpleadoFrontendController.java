package pe.com.eclipsesuites.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class EmpleadoFrontendController {
    @GetMapping("/empleado/recepcion")
    public String rack() { return "recepcion/rack"; }

    @GetMapping("/empleado/checkout")
    public String checkout() { return "recepcion/checkout"; }

    @GetMapping("/empleado/limpieza")
    public String limpieza() { return "operaciones/turnaround-limpieza"; }

    @GetMapping("/empleado/averias")
    public String averias() { return "operaciones/reporte-averias"; }

    @GetMapping("/empleado/reportes")
    public String reportes() {
        // El panel real de reportes vive en /reportes (ReportePanelController);
        // esta ruta queda como alias para no romper enlaces antiguos.
        return "redirect:/reportes";
    }
    @GetMapping("/empleado/roomservice")
    public String roomservice() {
        // Panel del empleado con las comandas reales; la carta del huésped
        // vive en /menu-suite y ya no comparte template con este dashboard.
        return "roomservice/comandas";
    }
    @GetMapping("/empleado/extension")
    public String extension() { return "roomservice/extension-tiempo"; }

}
