package utn.programacion3.agencia_de_autos.model;

import jakarta.persistence.*;
import lombok.*;
import utn.programacion3.agencia_de_autos.model.enums.EstadoTransaccion;
import utn.programacion3.agencia_de_autos.model.enums.MetodoPago;
import utn.programacion3.agencia_de_autos.service.TransaccionService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class Transaccion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String observaciones;

    @Builder.Default
    private LocalDate created_at = LocalDate.now();

    private LocalDate updated_at;

    private LocalDateTime fecha_visita;

    // Momento en que un vendedor se asignó la solicitud (límite semanal y vencimiento de visitas)
    private LocalDateTime fecha_asignacion;

    // Momento en que la transacción pasó a RESERVA (vence a los 7 días si no se seña)
    private LocalDateTime fecha_reserva;

    // Día en que se concretó la venta (listado de comisiones por vendedor)
    private LocalDate fecha_venta;

    private BigDecimal precio_final;

    // Datos del vehículo vendido: se cargan al concretar la venta
    @Column(unique = true)
    private String patente;

    private String titular_nombre;

    private String titular_apellido;

    // Hasta cuándo vale la reserva (14 días; el vendedor puede extenderla). Las señas no vencen
    private LocalDateTime fecha_vencimiento;

    // Por qué se canceló la operación (por ejemplo al volver a poner el vehículo en venta)
    @Column(length = 300)
    private String motivo_cancelacion;

    @Builder.Default
    private BigDecimal comision_calculada = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    private MetodoPago metodoPago;

    @Enumerated(EnumType.STRING)
    @Builder.Default
    private EstadoTransaccion estadoTransaccion = EstadoTransaccion.RESERVA;

    @ManyToOne(optional = false)
    @JoinColumn(name = "vehiculo_id")
    private Vehiculo vehiculo;

    @ManyToOne(optional = false)
    @JoinColumn(name = "cliente_id")
    private Usuario cliente;

    @ManyToOne
    @JoinColumn(name = "vendedor_id")
    private Usuario vendedor;

    @PrePersist
    public void onCreate(){
        if (this.observaciones == null){
            this.observaciones = "Sin observaciones";
        }
        if(this.estadoTransaccion == EstadoTransaccion.VENDIDO){
            BigDecimal comision_vendedores = new BigDecimal("0.05");
            this.comision_calculada = TransaccionService.calcularComision(this.precio_final);
        }
        if (this.estadoTransaccion == null){
            this.estadoTransaccion = EstadoTransaccion.RESERVA;
        }
    }

    @PreUpdate      // Asigna la fecha del momento en que se realiza un save en una entidad que ya tiene id (en el POST por ej)
    public void onUpdate() {
        this.updated_at = LocalDate.now();
    }
}
