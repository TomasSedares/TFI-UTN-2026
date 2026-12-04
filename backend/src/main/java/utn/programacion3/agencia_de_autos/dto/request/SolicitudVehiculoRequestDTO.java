package utn.programacion3.agencia_de_autos.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import utn.programacion3.agencia_de_autos.model.enums.MetodoPago;
import utn.programacion3.agencia_de_autos.model.enums.TipoPago;

@Getter
public class SolicitudVehiculoRequestDTO extends SolicitudVisitaRequestDTO {

    @Schema(description = "Identificador del vehículo que se quiere", example = "7", minimum = "1")
    @NotNull(message = "El vehiculoId no puede estar vacío")
    private Long vehiculoId;

    @Schema(description = "Qué se paga ahora: RESERVA (monto fijo) o SENIA (10% del valor del vehículo)",
            example = "RESERVA", allowableValues = {"RESERVA", "SENIA"})
    @NotNull(message = "El tipo de pago no puede estar vacío")
    private TipoPago tipoPago;

    @Schema(description = "Cómo paga el cliente desde la página (el efectivo no se permite)",
            example = "TRANSFERENCIA", allowableValues = {"TRANSFERENCIA", "TARJETA_CREDITO", "TARJETA_DEBITO"})
    @NotNull(message = "El método de pago no puede estar vacío")
    private MetodoPago metodoPago;
}
