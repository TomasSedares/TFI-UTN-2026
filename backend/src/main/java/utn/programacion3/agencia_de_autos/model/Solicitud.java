package utn.programacion3.agencia_de_autos.model;

import jakarta.persistence.*;
import lombok.*;
import utn.programacion3.agencia_de_autos.model.enums.EstadoSolicitud;
import utn.programacion3.agencia_de_autos.model.enums.MetodoPago;
import utn.programacion3.agencia_de_autos.model.enums.TipoPago;
import utn.programacion3.agencia_de_autos.model.enums.TipoSolicitud;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// Pedido de un cliente para ir a la agencia (visita) o para quedarse con un vehículo (reserva/seña).
// Queda PENDIENTE hasta que un vendedor lo acepta.
@Entity
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class Solicitud {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoSolicitud tipo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private EstadoSolicitud estado = EstadoSolicitud.PENDIENTE;

    // Datos que completó el cliente en el formulario
    @Column(nullable = false)
    private String nombre;

    @Column(nullable = false)
    private String apellido;

    // Mail o teléfono de contacto
    @Column(nullable = false)
    private String contacto;

    // Día y hora en que quiere ir a la agencia
    @Column(nullable = false)
    private LocalDateTime fechaHora;

    @Builder.Default
    private LocalDateTime fechaCreacion = LocalDateTime.now();

    private LocalDateTime fechaAceptacion;

    // Solo en solicitudes de vehículo: qué se pagó (reserva o seña) y por cuánto
    @Enumerated(EnumType.STRING)
    private TipoPago tipoPago;

    private BigDecimal monto;

    @Enumerated(EnumType.STRING)
    private MetodoPago metodoPago;

    @ManyToOne(optional = false)
    @JoinColumn(name = "cliente_id")
    private Usuario cliente;

    @ManyToOne
    @JoinColumn(name = "vehiculo_id")
    private Vehiculo vehiculo;

    // Reserva o seña que se creó con el pago (solo solicitudes de vehículo)
    @ManyToOne
    @JoinColumn(name = "transaccion_id")
    private Transaccion transaccion;

    // Se completa cuando un vendedor acepta la solicitud
    @ManyToOne
    @JoinColumn(name = "vendedor_id")
    private Usuario vendedor;
}
