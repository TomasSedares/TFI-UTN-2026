package utn.programacion3.agencia_de_autos.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import utn.programacion3.agencia_de_autos.dto.request.AsignarVisitaRequestDTO;
import utn.programacion3.agencia_de_autos.dto.request.EditarTransaccionRequestDTO;
import utn.programacion3.agencia_de_autos.dto.request.ExtenderReservaRequestDTO;
import utn.programacion3.agencia_de_autos.dto.request.RegistrarPagosRequestDTO;
import utn.programacion3.agencia_de_autos.dto.request.ReponerEnVentaRequestDTO;
import utn.programacion3.agencia_de_autos.dto.request.RegistrarVentaRequestDTO;
import utn.programacion3.agencia_de_autos.dto.request.SolicitudTransaccionRequestDTO;
import utn.programacion3.agencia_de_autos.dto.request.TransaccionFilterDTO;
import utn.programacion3.agencia_de_autos.dto.request.TransaccionRequestDTO;
import utn.programacion3.agencia_de_autos.dto.response.TransaccionBalanceResponseDTO;
import utn.programacion3.agencia_de_autos.dto.response.TransaccionComisionResponseDTO;
import utn.programacion3.agencia_de_autos.dto.response.TransaccionResponseDTO;
import utn.programacion3.agencia_de_autos.model.enums.EstadoTransaccion;
import utn.programacion3.agencia_de_autos.service.TransaccionService;
import utn.programacion3.agencia_de_autos.validation.Groups;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/transacciones")
@RequiredArgsConstructor
@Tag(
        name = "Transacciones",
        description = "Endpoints para la creacion y actualizacion de transacciones y calculo de rendimientos"
)
public class TransaccionController {

    private final TransaccionService transaccionService;

    @Operation(
            summary = "Listar transacciones con filtros",
            description = "Devuelve una lista paginada de las transacciones comerciales aplicando filtros acumulativos y opcionales."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Lista de transacciones obtenida con éxito"),
            @ApiResponse(responseCode = "400", description = "Parámetros de filtrado o formato de paginación incorrectos"),
            @ApiResponse(responseCode = "403", description = "Acceso denegado. Se requiere rol ADMINISTRADOR o VENDEDOR")
    })
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'VENDEDOR')")
    @GetMapping
    public ResponseEntity<Page<TransaccionResponseDTO>> listar(
            @Valid @ModelAttribute TransaccionFilterDTO filtros,
            @PageableDefault(size = 10, sort = "id") Pageable pageable
    ) {
        return ResponseEntity.ok(transaccionService.listarConFiltros(filtros, pageable));
    }

    @Operation(
            summary = "Listar mis trámites",
            description = "Devuelve las transacciones en las que el usuario autenticado figura como cliente, de la más reciente a la más antigua."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Trámites recuperados de forma exitosa"),
            @ApiResponse(responseCode = "401", description = "No autenticado"),
            @ApiResponse(responseCode = "403", description = "Acceso denegado. Se requiere rol USUARIO")
    })
    @PreAuthorize("hasRole('USUARIO')")
    @GetMapping("/mis-tramites")
    public ResponseEntity<List<TransaccionResponseDTO>> misTramites(Authentication authentication) {
        return ResponseEntity.ok(transaccionService.listarPorCliente(authentication.getName()));
    }

    @Operation(
            summary = "Buscar transacción por ID",
            description = "Recupera la información completa y el estado actual de una transacción específica mediante su ID."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Transacción localizada de forma exitosa"),
            @ApiResponse(responseCode = "404", description = "No se encontró ninguna transacción con el ID provisto"),
            @ApiResponse(responseCode = "403", description = "Acceso denegado. Se requiere rol ADMINISTRADOR o VENDEDOR")
    })
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'VENDEDOR')")
    @GetMapping("/{id}")
    public ResponseEntity<TransaccionResponseDTO> transaccionPorid(@PathVariable Long id) {
        return ResponseEntity.ok(transaccionService.buscarPorId(id));
    }

    @Operation(
            summary = "Registrar una nueva transacción",
            description = "Permite iniciar el flujo de una operación comercial en la agencia (por ejemplo, una venta o reserva)."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Transacción registrada y creada de forma exitosa"),
            @ApiResponse(responseCode = "400", description = "Cuerpo de la petición inválido o violaciones de validación (Grupo Crear)"),
            @ApiResponse(responseCode = "403", description = "Acceso denegado. Se requiere rol ADMINISTRADOR o VENDEDOR")
    })
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'VENDEDOR')")
    @PostMapping
    public ResponseEntity<TransaccionResponseDTO> crearTransaccion(@Validated(Groups.Crear.class) @RequestBody TransaccionRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(transaccionService.crear(dto));
    }

    @Operation(
            summary = "Solicitar una transacción",
            description = "Crea una transacción en estado SOLICITAR, sin vendedor ni precio. No reserva el vehículo."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Solicitud registrada de forma exitosa"),
            @ApiResponse(responseCode = "400", description = "Cuerpo de la petición inválido"),
            @ApiResponse(responseCode = "404", description = "El cliente o el vehículo no existen"),
            @ApiResponse(responseCode = "409", description = "El vehículo no está disponible")
    })
    @PreAuthorize("hasAnyRole('USUARIO', 'ADMINISTRADOR', 'VENDEDOR')")
    @PostMapping("/solicitar")
    public ResponseEntity<TransaccionResponseDTO> solicitarTransaccion(
            @Valid @RequestBody SolicitudTransaccionRequestDTO dto,
            Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED).body(transaccionService.solicitar(dto, authentication.getName()));
    }

    @Operation(
            summary = "Asignarse una solicitud y agendar la visita",
            description = "El vendedor autenticado queda asignado a una transacción en estado SOLICITAR. Si se envía fechaVisita, se agenda o reprograma la visita. No cambia el estado de la transacción ni del vehículo."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Solicitud asignada o visita agendada de forma exitosa"),
            @ApiResponse(responseCode = "400", description = "La transacción no está en SOLICITAR, ya la tiene otro vendedor o la fecha no es futura"),
            @ApiResponse(responseCode = "404", description = "La transacción especificada no existe"),
            @ApiResponse(responseCode = "403", description = "Acceso denegado. Se requiere rol VENDEDOR")
    })
    @PreAuthorize("hasRole('VENDEDOR')")
    @PatchMapping("/{id}/asignar")
    public ResponseEntity<TransaccionResponseDTO> asignarSolicitud(
            @PathVariable Long id,
            @Valid @RequestBody AsignarVisitaRequestDTO dto,
            Authentication authentication) {
        return ResponseEntity.ok(transaccionService.asignar(id, dto, authentication.getName()));
    }

    @Operation(
            summary = "Actualizar datos de una transacción",
            description = "Modifica los datos principales de una transacción existente aplicando las validaciones correspondientes al grupo de actualización."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Transacción actualizada de forma exitosa"),
            @ApiResponse(responseCode = "400", description = "Datos de entrada incorrectos o violaciones de validación (Grupo Actualizar)"),
            @ApiResponse(responseCode = "404", description = "La transacción a modificar no existe"),
            @ApiResponse(responseCode = "403", description = "Acceso denegado. Se requiere rol ADMINISTRADOR o VENDEDOR")
    })
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'VENDEDOR')")
    @PutMapping("/{id}")
    public ResponseEntity<TransaccionResponseDTO> actualizarTransaccion(@PathVariable Long id, @Validated(Groups.Actualizar.class) @RequestBody TransaccionRequestDTO dto) {
        return ResponseEntity.ok(transaccionService.actualizar(id, dto));
    }

    @Operation(
            summary = "Editar una visita o una reserva",
            description = "Permite al vendedor asignado o a un administrador modificar la fecha de una visita, las observaciones o el método de pago de una reserva."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Transacción editada correctamente"),
            @ApiResponse(responseCode = "400", description = "La transacción no se puede editar o los datos no cumplen las reglas"),
            @ApiResponse(responseCode = "404", description = "La transacción especificada no fue encontrada"),
            @ApiResponse(responseCode = "403", description = "Acceso denegado. Se requiere rol ADMINISTRADOR o VENDEDOR")
    })
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'VENDEDOR')")
    @PatchMapping("/{id}/editar")
    public ResponseEntity<TransaccionResponseDTO> editarTransaccion(
            @PathVariable Long id,
            @Valid @RequestBody EditarTransaccionRequestDTO dto,
            Authentication authentication) {
        return ResponseEntity.ok(transaccionService.editar(id, dto, authentication.getName()));
    }

    @Operation(
            summary = "Cancelar una transacción",
            description = "Cambia de forma directa el estado operativo de la transacción a CANCELADO."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Transacción cancelada correctamente"),
            @ApiResponse(responseCode = "404", description = "La transacción especificada no fue encontrada"),
            @ApiResponse(responseCode = "403", description = "Acceso denegado. Se requiere rol ADMINISTRADOR o VENDEDOR")
    })
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'VENDEDOR')")
    @PatchMapping("/{id}/cancelar")
    public ResponseEntity<TransaccionResponseDTO> cancelarTransaccionPorid(@PathVariable Long id) {
        return ResponseEntity.ok(transaccionService.cambiarEstado(id, EstadoTransaccion.CANCELADO));
    }

    @Operation(
            summary = "Extender una reserva",
            description = "Suma de 1 a 14 días al vencimiento de una reserva vigente. Requiere el motivo y se puede repetir las veces que haga falta."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Reserva extendida"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos o la transacción no es una reserva"),
            @ApiResponse(responseCode = "404", description = "La transacción especificada no existe")
    })
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'VENDEDOR')")
    @PostMapping("/{id}/extender")
    public ResponseEntity<TransaccionResponseDTO> extenderReserva(
            @PathVariable Long id,
            @Valid @RequestBody ExtenderReservaRequestDTO dto) {
        return ResponseEntity.ok(transaccionService.extenderReserva(id, dto));
    }

    @Operation(
            summary = "Volver a poner en venta un vehículo reservado o señado",
            description = "Cancela la reserva o seña vigente con un motivo y libera la unidad. La seña abonada no se reintegra. Queda en el historial."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Vehículo vuelto a poner en venta"),
            @ApiResponse(responseCode = "400", description = "Datos inválidos o la transacción no tiene reserva ni seña vigente"),
            @ApiResponse(responseCode = "404", description = "La transacción especificada no existe")
    })
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'VENDEDOR')")
    @PostMapping("/{id}/reponer")
    public ResponseEntity<TransaccionResponseDTO> reponerEnVenta(
            @PathVariable Long id,
            @Valid @RequestBody ReponerEnVentaRequestDTO dto) {
        return ResponseEntity.ok(transaccionService.reponerEnVenta(id, dto));
    }

    @Operation(
            summary = "Registrar la venta con sus pagos",
            description = "Concreta la venta. Los pagos enviados (uno o varios métodos) más lo ya señado tienen que sumar exactamente el precio de venta del vehículo."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Venta registrada exitosamente"),
            @ApiResponse(responseCode = "400", description = "Los pagos no cubren exactamente lo que falta abonar o el estado no permite vender"),
            @ApiResponse(responseCode = "404", description = "La transacción especificada no existe"),
            @ApiResponse(responseCode = "403", description = "Acceso denegado. Solo el rol VENDEDOR puede vender")
    })
    @PreAuthorize("hasRole('VENDEDOR')")
    @PostMapping("/{id}/vender")
    public ResponseEntity<TransaccionResponseDTO> venderTransaccionPorid(
            @PathVariable Long id,
            @Valid @RequestBody RegistrarVentaRequestDTO dto) {
        return ResponseEntity.ok(transaccionService.registrarVenta(id, dto));
    }

    @Operation(
            summary = "Registrar una seña con sus pagos",
            description = "Pasa la transacción a SEÑADO y registra uno o varios pagos. La suma de todo lo abonado no puede superar el precio de venta del vehículo."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Seña registrada de manera exitosa"),
            @ApiResponse(responseCode = "400", description = "Los pagos superan lo que falta abonar o el estado no permite señar"),
            @ApiResponse(responseCode = "404", description = "La transacción especificada no existe"),
            @ApiResponse(responseCode = "403", description = "Acceso denegado. Se requiere rol ADMINISTRADOR o VENDEDOR")
    })
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'VENDEDOR')")
    @PostMapping("/{id}/seniar")
    public ResponseEntity<TransaccionResponseDTO> seniarTransaccionPorid(
            @PathVariable Long id,
            @Valid @RequestBody RegistrarPagosRequestDTO dto) {
        return ResponseEntity.ok(transaccionService.registrarSenia(id, dto));
    }

    @Operation(
            summary = "Cambiar estado de forma genérica",
            description = "Permite la alteración directa y manual del estado de una transacción mediante parámetros genéricos."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Cambio de estado realizado correctamente"),
            @ApiResponse(responseCode = "400", description = "El estado enviado no coincide con los valores permitidos del Enum"),
            @ApiResponse(responseCode = "404", description = "La transacción especificada no existe"),
            @ApiResponse(responseCode = "403", description = "Acceso denegado. Se requiere rol ADMINISTRADOR o VENDEDOR")
    })
    @PreAuthorize("hasAnyRole('ADMINISTRADOR', 'VENDEDOR')")
    @PatchMapping("/{id}/estado")
    public ResponseEntity<TransaccionResponseDTO> cambiarEstadoTransaccion(@PathVariable Long id, @Valid @RequestParam EstadoTransaccion estado) {
        return ResponseEntity.ok(transaccionService.cambiarEstado(id, estado));
    }
    @Operation(
            summary = "Calcular comisiones de un vendedor",
            description = "Calcula el monto acumulado de comisiones para un vendedor específico dentro de un rango de fechas, basado en sus transacciones vendidas."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Comisiones calculadas exitosamente"),
            @ApiResponse(responseCode = "400", description = "Formatos de fecha inválidos o ID de vendedor incorrecto"),
            @ApiResponse(responseCode = "403", description = "Acceso denegado. Se requiere rol ADMINISTRADOR")
    })
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @GetMapping("/comision-vendedor/{id}")
    public ResponseEntity<TransaccionComisionResponseDTO> comisionPorVendedor(
            @PathVariable Long id,
            @RequestParam LocalDate fechaDesde,
            @RequestParam LocalDate fechaHasta
    ) {
        TransaccionFilterDTO filtros = TransaccionFilterDTO.builder()
                .fechaDesde(fechaDesde)
                .fechaHasta(fechaHasta)
                .vendedor_id(id)
                .estadoTransaccion(EstadoTransaccion.VENDIDO)
                .build();
        return ResponseEntity.ok(transaccionService.comisionPorVendedor(filtros));
    }

    @Operation(
            summary = "Consultar balance y rendimiento financiero",
            description = "Devuelve un balance general de los ingresos de la agencia (totales, señas, ventas) devengados entre dos fechas específicas."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Balance financiero obtenido exitosamente"),
            @ApiResponse(responseCode = "400", description = "Rango de fechas inválido o formato incorrecto"),
            @ApiResponse(responseCode = "403", description = "Acceso denegado. Se requiere rol ADMINISTRADOR")
    })
    @PreAuthorize("hasRole('ADMINISTRADOR')")
    @GetMapping("/rendimiento")
    public ResponseEntity<TransaccionBalanceResponseDTO> ingresosPorfecha(
            @RequestParam LocalDate fechaDesde,
            @RequestParam LocalDate fechaHasta
    ) {
        return ResponseEntity.ok(transaccionService.obtenerBalance(fechaDesde, fechaHasta));
    }
}