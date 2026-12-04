package utn.programacion3.agencia_de_autos.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
public class SolicitudVisitaRequestDTO {

    @Schema(description = "Nombre de quien visita", example = "Juan")
    @NotBlank(message = "El nombre no puede estar vacío")
    private String nombre;

    @Schema(description = "Apellido de quien visita", example = "Pérez")
    @NotBlank(message = "El apellido no puede estar vacío")
    private String apellido;

    @Schema(description = "Mail o teléfono de contacto", example = "351 555 1234")
    @NotBlank(message = "El contacto no puede estar vacío")
    private String contacto;

    @Schema(description = "Día y hora de la visita (entre las 9:00 y las 18:00)", example = "2026-12-10T10:30:00")
    @NotNull(message = "La fecha y hora no pueden estar vacías")
    @Future(message = "La fecha de la visita debe ser futura")
    private LocalDateTime fechaHora;
}
