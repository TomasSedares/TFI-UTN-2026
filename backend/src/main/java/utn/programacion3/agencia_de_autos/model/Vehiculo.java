package utn.programacion3.agencia_de_autos.model;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import utn.programacion3.agencia_de_autos.model.enums.EstadoVehiculo;
import utn.programacion3.agencia_de_autos.model.enums.TipoCombustible;
import utn.programacion3.agencia_de_autos.model.enums.TipoTransmision;

@Entity
@Table(name = "vehiculos")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Vehiculo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_vehiculo")
    private Long id;

    // Unidades que quedan para vender (cada venta descuenta una). La patente se carga al vender, en la transacción
    @Column(nullable = false)
    @Builder.Default
    private Integer stock = 1;

    @Column(nullable = false)
    private Integer anio;

    @Column(nullable = false)
    private BigDecimal precioAdquisicion;

    @Column(nullable = false)
    private BigDecimal precioVenta;

    @Column(nullable = false)
    private Integer kilometraje;

    @Column(nullable = false)
    private String color;

    @Column(columnDefinition = "TEXT")
    private String descripcion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoVehiculo estado;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoCombustible tipoCombustible;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoTransmision tipoTransmision;

    // Vehículo vendido que se repuso en venta como uno nuevo: se oculta de la gestión pero conserva su historial
    @Column(nullable = false, columnDefinition = "boolean default false")
    @Builder.Default
    private Boolean archivado = false;

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;

    @ManyToOne
    @JoinColumn(name = "id_modelo", nullable = false)
    private Modelo modelo;

    @OneToMany(mappedBy = "vehiculo")
    private List<ImagenVehiculo> imagenes;

    // Estado que corresponde según el stock y las unidades apartadas por reservas/señas vigentes
    public EstadoVehiculo estadoSegunStock(long unidadesApartadas) {
        if (estado == EstadoVehiculo.BAJA) {
            return EstadoVehiculo.BAJA;
        }
        if (stock == null || stock <= 0) {
            return EstadoVehiculo.VENDIDO;
        }
        return unidadesApartadas >= stock ? EstadoVehiculo.RESERVADO : EstadoVehiculo.DISPONIBLE;
    }
}