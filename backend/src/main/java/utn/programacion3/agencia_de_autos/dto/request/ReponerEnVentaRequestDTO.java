package utn.programacion3.agencia_de_autos.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ReponerEnVentaRequestDTO {

    @Schema(description = "Motivo por el que se vuelve a poner el vehículo en venta", example = "El cliente desistió de la compra")
    @NotBlank(message = "El motivo es obligatorio")
    @Size(max = 300, message = "El motivo puede tener hasta 300 caracteres")
    private String motivo;
}
