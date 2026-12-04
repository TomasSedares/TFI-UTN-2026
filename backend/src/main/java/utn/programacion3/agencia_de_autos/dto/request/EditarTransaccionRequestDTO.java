package utn.programacion3.agencia_de_autos.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import utn.programacion3.agencia_de_autos.model.enums.MetodoPago;

@Getter
public class EditarTransaccionRequestDTO {

    @Schema(description = "Observaciones de la transacción", example = "El cliente prefiere la tarde")
    private String observaciones;

    @Schema(description = "Método de pago previsto (solo para reservas y señas)", example = "TRANSFERENCIA")
    private MetodoPago metodoPago;
}
