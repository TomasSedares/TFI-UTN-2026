package utn.programacion3.agencia_de_autos.model;
import jakarta.persistence.*;
import lombok.*;
import utn.programacion3.agencia_de_autos.model.enums.TipoModelo;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

@Entity
@Table(name = "modelos")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Modelo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_modelo")
    private Long id;

    @Column(nullable = false)
    private String nombre;

    // Un modelo (marca + nombre + tipo) puede tener varios años cargados
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "modelo_anios", joinColumns = @JoinColumn(name = "id_modelo"))
    @Column(name = "anio", nullable = false)
    @Builder.Default
    private Set<Integer> anios = new TreeSet<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoModelo tipoModelo;

    @Column(nullable = false)
    @Builder.Default
    private Boolean activo = true;

    // Verdadero si el modelo quedó inactivo porque se desactivó su marca (así, al reactivar la marca, solo
    // vuelven los que ella apagó y no los que ya estaban inactivos por decisión propia)
    private Boolean inactivoPorMarca = false;

    // Relación: muchos modelos pertenecen a una marca
    @ManyToOne
    @JoinColumn(name = "id_marca", nullable = false)
    private Marca marca;

    // Relación: un modelo puede tener muchos vehículos
    @OneToMany(mappedBy = "modelo")
    private List<Vehiculo> vehiculos;
}