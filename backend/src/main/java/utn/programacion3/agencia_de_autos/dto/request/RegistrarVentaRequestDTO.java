package utn.programacion3.agencia_de_autos.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RegistrarVentaRequestDTO extends RegistrarPagosRequestDTO {

    @Schema(description = "Patente del vehículo que se entrega (AAA123 o AB123CD)", example = "AB123CD")
    @NotBlank(message = "La patente es obligatoria")
    private String patente;

    @Schema(description = "Nombre del titular del vehículo", example = "Martín")
    @NotBlank(message = "El nombre del titular es obligatorio")
    private String titularNombre;

    @Schema(description = "Apellido del titular del vehículo", example = "Pérez")
    @NotBlank(message = "El apellido del titular es obligatorio")
    private String titularApellido;
}
