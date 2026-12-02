package pe.com.eclipsesuites.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.time.LocalDateTime;

/**
 * Orden de limpieza generada por un check-out. La suite queda en estado
 * {@code LIMPIEZA} del rack hasta que la orden se finaliza.
 */
@Entity
@Table(name = "orden_limpieza")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrdenLimpieza {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_orden")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_habitacion", nullable = false)
    @ToString.Exclude
    private Habitacion habitacion;

    /** Reserva que originó la salida; puede ser nula en limpiezas manuales. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_reserva")
    @ToString.Exclude
    private ReservaEstadia reserva;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", nullable = false, length = 20)
    @Builder.Default
    private EstadoOrdenLimpieza estado = EstadoOrdenLimpieza.PENDIENTE;

    @Column(name = "fecha_creacion", nullable = false)
    private LocalDateTime fechaCreacion;

    @Column(name = "fecha_inicio")
    private LocalDateTime fechaInicio;

    @Column(name = "fecha_finalizacion")
    private LocalDateTime fechaFinalizacion;

    /** Usuario del sistema o empleado que registró la orden. */
    @Column(name = "creado_por", length = 50)
    private String creadoPor;
}
