package utn.programacion3.agencia_de_autos.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ExtenderReservaRequestDTO {

    @Schema(description = "Días que se extiende la reserva (de 1 a 14)", example = "7", minimum = "1", maximum = "14")
    @NotNull(message = "Indicá cuántos días se extiende la reserva")
    @Min(value = 1, message = "La extensión es de al menos 1 día")
    @Max(value = 14, message = "La extensión es de hasta 14 días")
    private Integer dias;

    @Schema(description = "Motivo de la extensión", example = "El cliente está gestionando el crédito")
    @NotBlank(message = "El motivo es obligatorio")
    @Size(max = 300, message = "El motivo puede tener hasta 300 caracteres")
    private String motivo;
}
