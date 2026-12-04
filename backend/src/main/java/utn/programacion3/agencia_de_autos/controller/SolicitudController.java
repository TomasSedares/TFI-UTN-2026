package utn.programacion3.agencia_de_autos.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import utn.programacion3.agencia_de_autos.dto.request.SolicitudVehiculoRequestDTO;
import utn.programacion3.agencia_de_autos.dto.request.SolicitudVisitaRequestDTO;
import utn.programacion3.agencia_de_autos.dto.response.SolicitudResponseDTO;
import utn.programacion3.agencia_de_autos.model.enums.EstadoSolicitud;
import utn.programacion3.agencia_de_autos.service.SolicitudService;

import java.util.List;

@RestController
@RequestMapping("/solicitudes")
@RequiredArgsConstructor
@Tag(name = "Solicitudes", description = "Solicitudes de visita a la agencia y de vehículos hechas por los clientes")
public class SolicitudController {

    private final SolicitudService solicitudService;

    @Operation(summary = "Solicitar una visita a la agencia",
            description = "El cliente pide ir a la agencia un día y hora (entre las 9:00 y las 18:00). Se le manda un mail de confirmación.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Solicitud registrada"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos, fuera de horario o ya tiene una solicitud pendiente")
    })
    @PreAuthorize("hasRole('USUARIO')")
    @PostMapping("/visita")
    public ResponseEntity<SolicitudResponseDTO> solicitarVisita(
            @Valid @RequestBody SolicitudVisitaRequestDTO dto, Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED).body(solicitudService.solicitarVisita(dto, authentication.getName()));
    }

    @Operation(summary = "Solicitar un vehículo",
            description = "El cliente pide un vehículo y paga una reserva ($50.000) o una seña (10% del valor). El pago es simulado. Aparta una unidad del stock.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Solicitud y pago registrados"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos o fuera de horario"),
            @ApiResponse(responseCode = "409", description = "El vehículo no está disponible")
    })
    @PreAuthorize("hasRole('USUARIO')")
    @PostMapping("/vehiculo")
    public ResponseEntity<SolicitudResponseDTO> solicitarVehiculo(
            @Valid @RequestBody SolicitudVehiculoRequestDTO dto, Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED).body(solicitudService.solicitarVehiculo(dto, authentication.getName()));
    }

    @Operation(summary = "Listar solicitudes", description = "Para el personal de la agencia. Se puede filtrar por estado.")
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'VENDEDOR')")
    @GetMapping
    public ResponseEntity<List<SolicitudResponseDTO>> listar(@RequestParam(required = false) EstadoSolicitud estado) {
        return ResponseEntity.ok(solicitudService.listar(estado));
    }

    @Operation(summary = "Mis solicitudes", description = "Las solicitudes que hizo el cliente autenticado")
    @PreAuthorize("hasRole('USUARIO')")
    @GetMapping("/mis-solicitudes")
    public ResponseEntity<List<SolicitudResponseDTO>> misSolicitudes(Authentication authentication) {
        return ResponseEntity.ok(solicitudService.listarPorCliente(authentication.getName()));
    }

    @Operation(summary = "Dar de baja una solicitud propia",
            description = "El cliente cancela su solicitud, esté aceptada o no. Si había pagado una reserva o seña, se cancela y no se reintegra.")
    @PreAuthorize("hasRole('USUARIO')")
    @PatchMapping("/{id}/cancelar")
    public ResponseEntity<SolicitudResponseDTO> cancelar(@PathVariable Long id, Authentication authentication) {
        return ResponseEntity.ok(solicitudService.cancelar(id, authentication.getName()));
    }

    @Operation(summary = "Aceptar una solicitud",
            description = "El vendedor autenticado acepta la solicitud (máximo 3 por semana, 2 horas entre visitas). Se le avisa al cliente por mail.")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Solicitud aceptada"),
            @ApiResponse(responseCode = "400", description = "Ya aceptada, límite semanal o choque de horario"),
            @ApiResponse(responseCode = "404", description = "La solicitud no existe")
    })
    @PreAuthorize("hasRole('VENDEDOR')")
    @PatchMapping("/{id}/aceptar")
    public ResponseEntity<SolicitudResponseDTO> aceptar(@PathVariable Long id, Authentication authentication) {
        return ResponseEntity.ok(solicitudService.aceptar(id, authentication.getName()));
    }
}
