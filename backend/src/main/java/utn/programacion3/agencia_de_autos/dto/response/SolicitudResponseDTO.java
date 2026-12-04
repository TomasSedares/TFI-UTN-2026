package utn.programacion3.agencia_de_autos.dto.response;

import lombok.Builder;
import lombok.Getter;
import utn.programacion3.agencia_de_autos.model.enums.EstadoSolicitud;
import utn.programacion3.agencia_de_autos.model.enums.MetodoPago;
import utn.programacion3.agencia_de_autos.model.enums.TipoPago;
import utn.programacion3.agencia_de_autos.model.enums.TipoSolicitud;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Builder
public class SolicitudResponseDTO {

    private Long id;
    private TipoSolicitud tipo;
    private EstadoSolicitud estado;

    private String nombre;
    private String apellido;
    private String contacto;
    private String clienteEmail;

    private LocalDateTime fechaHora;
    private LocalDateTime fechaCreacion;
    private LocalDateTime fechaAceptacion;

    private Long vehiculoId;
    private String vehiculoDescripcion;
    private Long transaccionId;
    private TipoPago tipoPago;
    private BigDecimal monto;
    private MetodoPago metodoPago;

    private String vendedorNombre;
    private String vendedorEmail;
}
