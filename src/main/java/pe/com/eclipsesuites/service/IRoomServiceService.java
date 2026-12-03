package pe.com.eclipsesuites.service;

import pe.com.eclipsesuites.dto.request.CrearPedidoRequestDTO;
import pe.com.eclipsesuites.dto.response.CartaResponseDTO;
import pe.com.eclipsesuites.dto.response.PedidoResponseDTO;

/**
 * Carta de room service para la suite durante una estadía con check-in
 * vigente, con precio congelado y seguimiento de estado.
 */
public interface IRoomServiceService {

    /**
     * Carta disponible para la habitación del check-in activo del cliente
     * o para una suite identificada con su QR vigente.
     */
    CartaResponseDTO obtenerCarta(String token, String busqueda, Integer idCategoria);

    /**
     * Carta con la suite propia del huésped precargada. El cliente debe
     * tener una reserva {@code CHECKED_IN} que no haya llegado a check-out.
     */
    CartaResponseDTO obtenerCarta(String token, String busqueda, Integer idCategoria,
                                  String correoCliente);

    void validarAcceso(String token, String correoCliente);

    /**
     * Registra la comanda: congela precios, descuenta stock y genera
     * el código de pedido que verá el huésped.
     *
     * @throws pe.com.eclipsesuites.service.impl.StockInsuficienteException
     *         si algún producto no alcanza.
     */
    PedidoResponseDTO crearPedido(CrearPedidoRequestDTO request);

    PedidoResponseDTO crearPedido(CrearPedidoRequestDTO request, String correoCliente);

    /**
     * Estado actual de una comanda del huésped (con avance automático
     * por tiempo). Con token de check-in solo la suite dueña puede
     * leerla; sin token se consulta por código.
     */
    PedidoResponseDTO obtenerPedido(String token, String codigoPedido);

    /**
     * Listado completo de comandas para el panel del empleado (room
     * service y administración), con el estado efectivo por tiempo.
     */
    java.util.List<PedidoResponseDTO> listarPedidos();

    /**
     * Fuerza el estado de una comanda desde el sistema de empleado
     * autenticado. Solo permite avances, nunca retrocesos.
     */
    PedidoResponseDTO actualizarEstadoPedido(String codigoPedido, String estado);
}
