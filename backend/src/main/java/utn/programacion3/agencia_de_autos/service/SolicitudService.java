package utn.programacion3.agencia_de_autos.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import utn.programacion3.agencia_de_autos.dto.request.SolicitudVehiculoRequestDTO;
import utn.programacion3.agencia_de_autos.dto.request.SolicitudVisitaRequestDTO;
import utn.programacion3.agencia_de_autos.dto.response.SolicitudResponseDTO;
import utn.programacion3.agencia_de_autos.exception.NegocioException;
import utn.programacion3.agencia_de_autos.exception.ResourceNotFoundException;
import utn.programacion3.agencia_de_autos.model.Solicitud;
import utn.programacion3.agencia_de_autos.model.Transaccion;
import utn.programacion3.agencia_de_autos.model.Usuario;
import utn.programacion3.agencia_de_autos.model.Vehiculo;
import utn.programacion3.agencia_de_autos.model.enums.EstadoSolicitud;
import utn.programacion3.agencia_de_autos.model.enums.MetodoPago;
import utn.programacion3.agencia_de_autos.model.enums.TipoPago;
import utn.programacion3.agencia_de_autos.model.enums.TipoSolicitud;
import utn.programacion3.agencia_de_autos.repository.SolicitudRepository;
import utn.programacion3.agencia_de_autos.repository.TransaccionRepository;
import utn.programacion3.agencia_de_autos.model.enums.EstadoTransaccion;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SolicitudService {

    // Reglas de las visitas
    public static final int MAXIMO_ACEPTADAS_POR_SEMANA = 3;
    public static final int DIAS_MAXIMOS_HASTA_LA_VISITA = 14;
    public static final int HORAS_MINIMAS_ENTRE_VISITAS = 2;
    public static final LocalTime HORA_DE_APERTURA = LocalTime.of(9, 0);
    public static final LocalTime HORA_DE_CIERRE = LocalTime.of(18, 0);

    private final SolicitudRepository solicitudRepository;
    private final TransaccionRepository transaccionRepository;
    private final TransaccionService transaccionService;
    private final UsuarioService usuarioService;
    private final VehiculoServiceImpl vehiculoService;
    private final EmailService emailService;

    // C1: el cliente pide ir a la agencia
    @Transactional
    public SolicitudResponseDTO solicitarVisita(SolicitudVisitaRequestDTO dto, String emailCliente) {

        Usuario cliente = usuarioService.buscarEntityPorEmail(emailCliente);
        validarFechaHora(dto.getFechaHora());

        if (solicitudRepository.existsByClienteEmailAndTipoAndEstado(
                emailCliente, TipoSolicitud.VISITA, EstadoSolicitud.PENDIENTE))
            throw new NegocioException("Ya tenés una solicitud de visita pendiente. Esperá la respuesta de un vendedor");

        Solicitud solicitud = solicitudRepository.save(Solicitud.builder()
                .tipo(TipoSolicitud.VISITA)
                .nombre(dto.getNombre().trim())
                .apellido(dto.getApellido().trim())
                .contacto(dto.getContacto().trim())
                .fechaHora(dto.getFechaHora())
                .cliente(cliente)
                .build());

        emailService.enviarSolicitudRecibida(cliente.getEmail(), solicitud.getNombre());
        return aRespuesta(solicitud);
    }

    // C2: el cliente pide un vehículo y paga (simulado) la reserva o la seña
    @Transactional
    public SolicitudResponseDTO solicitarVehiculo(SolicitudVehiculoRequestDTO dto, String emailCliente) {

        if (dto.getTipoPago() != TipoPago.RESERVA && dto.getTipoPago() != TipoPago.SENIA)
            throw new NegocioException("Solo se puede pagar una reserva o una seña");

        if (dto.getMetodoPago() == MetodoPago.EFECTIVO)
            throw new NegocioException("Desde la página solo se puede pagar con transferencia o tarjeta");

        Usuario cliente = usuarioService.buscarEntityPorEmail(emailCliente);
        Vehiculo vehiculo = vehiculoService.obtenerVehiculoEntityPorId(dto.getVehiculoId());
        validarFechaHora(dto.getFechaHora());

        if (transaccionRepository.existsByVehiculoIdAndClienteEmailAndEstadoTransaccionNot(
                vehiculo.getId(), emailCliente, EstadoTransaccion.CANCELADO))
            throw new NegocioException("Ya tenés una operación en curso con este vehículo");

        // Crea la reserva/seña (y registra el pago simulado); falla si el vehículo ya no está disponible
        Transaccion operacion = transaccionService.crearOperacionDeCliente(
                cliente, vehiculo, dto.getTipoPago(), dto.getMetodoPago(), "Solicitud de vehículo hecha desde la página");

        Solicitud solicitud = solicitudRepository.save(Solicitud.builder()
                .tipo(TipoSolicitud.VEHICULO)
                .nombre(dto.getNombre().trim())
                .apellido(dto.getApellido().trim())
                .contacto(dto.getContacto().trim())
                .fechaHora(dto.getFechaHora())
                .cliente(cliente)
                .vehiculo(vehiculo)
                .transaccion(operacion)
                .tipoPago(dto.getTipoPago())
                .metodoPago(dto.getMetodoPago())
                .monto(transaccionService.montoParaSolicitud(vehiculo, dto.getTipoPago()))
                .build());

        emailService.enviarSolicitudDeVehiculoRecibida(
                cliente.getEmail(),
                solicitud.getNombre(),
                describirVehiculo(vehiculo),
                (dto.getTipoPago() == TipoPago.SENIA ? "Seña" : "Reserva") + " de $" + solicitud.getMonto().toPlainString()
                        + " (" + describirMetodoPago(dto.getMetodoPago()) + ")");
        return aRespuesta(solicitud);
    }

    // El vendedor acepta la solicitud: valida su agenda, queda asignado y se avisa al cliente por mail
    @Transactional
    public SolicitudResponseDTO aceptar(Long id, String emailVendedor) {

        Solicitud solicitud = buscarEntityPorId(id);
        Usuario vendedor = usuarioService.buscarEntityPorEmail(emailVendedor);

        if (solicitud.getEstado() != EstadoSolicitud.PENDIENTE)
            throw new NegocioException("La solicitud ya no está pendiente");

        if (!solicitud.getFechaHora().isAfter(LocalDateTime.now()))
            throw new NegocioException("La fecha de la solicitud ya pasó");

        validarLimiteSemanal(vendedor.getId());
        validarSinChoqueDeHorario(vendedor.getId(), solicitud.getId(), solicitud.getFechaHora());

        solicitud.setVendedor(vendedor);
        solicitud.setEstado(EstadoSolicitud.ACEPTADA);
        solicitud.setFechaAceptacion(LocalDateTime.now());
        Solicitud solicitudGuardada = solicitudRepository.save(solicitud);

        if (solicitudGuardada.getTransaccion() != null)
            transaccionService.asignarVendedor(solicitudGuardada.getTransaccion(), vendedor);

        emailService.enviarSolicitudAceptada(
                solicitudGuardada.getCliente().getEmail(),
                solicitudGuardada.getNombre(),
                vendedor.getNombre() + " " + vendedor.getApellido(),
                vendedor.getEmail(),
                solicitudGuardada.getFechaHora());

        return aRespuesta(solicitudGuardada);
    }

    // El cliente da de baja su solicitud (aceptada o no). Si pagó una reserva o seña, también se cancela
    @Transactional
    public SolicitudResponseDTO cancelar(Long id, String emailCliente) {

        Solicitud solicitud = buscarEntityPorId(id);

        if (!solicitud.getCliente().getEmail().equalsIgnoreCase(emailCliente))
            throw new NegocioException("La solicitud no pertenece a tu cuenta");

        if (solicitud.getEstado() == EstadoSolicitud.CANCELADA)
            throw new NegocioException("La solicitud ya estaba cancelada");

        if (solicitud.getTransaccion() != null
                && EstadoTransaccion.QUE_APARTAN_UNIDAD.contains(solicitud.getTransaccion().getEstadoTransaccion()))
            transaccionService.darDeBajaPorCliente(solicitud.getTransaccion().getId(), emailCliente);

        solicitud.setEstado(EstadoSolicitud.CANCELADA);
        return aRespuesta(solicitudRepository.save(solicitud));
    }

    @Transactional(readOnly = true)
    public List<SolicitudResponseDTO> listar(EstadoSolicitud estado) {
        List<Solicitud> solicitudes = estado == null
                ? solicitudRepository.findAllByOrderByFechaHoraAsc()
                : solicitudRepository.findByEstadoOrderByFechaHoraAsc(estado);
        return solicitudes.stream().map(this::aRespuesta).toList();
    }

    @Transactional(readOnly = true)
    public List<SolicitudResponseDTO> listarPorCliente(String emailCliente) {
        return solicitudRepository.findByClienteEmailOrderByIdDesc(emailCliente).stream()
                .map(this::aRespuesta)
                .toList();
    }

    private Solicitud buscarEntityPorId(Long id) {
        return solicitudRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("La solicitud no existe"));
    }

    // Futura, dentro de los próximos 14 días y en horario de atención (9:00 a 18:00)
    private void validarFechaHora(LocalDateTime fechaHora) {
        if (!fechaHora.isAfter(LocalDateTime.now()))
            throw new NegocioException("La fecha de la visita tiene que ser futura");

        if (fechaHora.isAfter(LocalDateTime.now().plusDays(DIAS_MAXIMOS_HASTA_LA_VISITA)))
            throw new NegocioException("La visita no puede pedirse con más de "
                    + DIAS_MAXIMOS_HASTA_LA_VISITA + " días de anticipación");

        LocalTime hora = fechaHora.toLocalTime();
        if (hora.isBefore(HORA_DE_APERTURA) || hora.isAfter(HORA_DE_CIERRE))
            throw new NegocioException("La visita tiene que ser entre las 9:00 y las 18:00");
    }

    // Un vendedor acepta como máximo 3 solicitudes por semana (de lunes a domingo)
    private void validarLimiteSemanal(Long vendedorId) {
        LocalDateTime inicioDeSemana = LocalDate.now()
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                .atStartOfDay();
        long aceptadasEstaSemana = solicitudRepository
                .countByVendedorIdAndEstadoAndFechaAceptacionGreaterThanEqual(
                        vendedorId, EstadoSolicitud.ACEPTADA, inicioDeSemana);
        if (aceptadasEstaSemana >= MAXIMO_ACEPTADAS_POR_SEMANA)
            throw new NegocioException("Ya aceptaste " + MAXIMO_ACEPTADAS_POR_SEMANA
                    + " solicitudes esta semana. Probá de nuevo la semana próxima");
    }

    // Un vendedor no puede tener dos visitas con menos de 2 horas de diferencia (ni a la misma hora)
    private void validarSinChoqueDeHorario(Long vendedorId, Long solicitudId, LocalDateTime fechaHora) {
        List<Solicitud> visitasCercanas = solicitudRepository.buscarVisitasEntre(
                vendedorId,
                EstadoSolicitud.ACEPTADA,
                solicitudId,
                fechaHora.minusHours(HORAS_MINIMAS_ENTRE_VISITAS),
                fechaHora.plusHours(HORAS_MINIMAS_ENTRE_VISITAS));

        // La misma hora también queda dentro del rango, así que cubre el caso de dos visitas simultáneas
        if (!visitasCercanas.isEmpty()) {
            LocalDateTime visitaEnConflicto = visitasCercanas.get(0).getFechaHora();
            throw new NegocioException("Ya tenés una visita el "
                    + visitaEnConflicto.format(DateTimeFormatter.ofPattern("dd/MM 'a las' HH:mm"))
                    + ". Entre dos visitas tiene que haber al menos " + HORAS_MINIMAS_ENTRE_VISITAS + " horas de diferencia.");
        }
    }

    private String describirMetodoPago(MetodoPago metodoPago) {
        return switch (metodoPago) {
            case TRANSFERENCIA -> "transferencia";
            case TARJETA_CREDITO -> "tarjeta de crédito";
            case TARJETA_DEBITO -> "tarjeta de débito";
            case EFECTIVO -> "efectivo";
        };
    }

    private String describirVehiculo(Vehiculo vehiculo) {
        return vehiculo.getModelo().getMarca().getNombre() + " "
                + vehiculo.getModelo().getNombre() + " " + vehiculo.getAnio();
    }

    private SolicitudResponseDTO aRespuesta(Solicitud solicitud) {
        Vehiculo vehiculo = solicitud.getVehiculo();
        Usuario vendedor = solicitud.getVendedor();
        return SolicitudResponseDTO.builder()
                .id(solicitud.getId())
                .tipo(solicitud.getTipo())
                .estado(solicitud.getEstado())
                .nombre(solicitud.getNombre())
                .apellido(solicitud.getApellido())
                .contacto(solicitud.getContacto())
                .clienteEmail(solicitud.getCliente().getEmail())
                .fechaHora(solicitud.getFechaHora())
                .fechaCreacion(solicitud.getFechaCreacion())
                .fechaAceptacion(solicitud.getFechaAceptacion())
                .vehiculoId(vehiculo != null ? vehiculo.getId() : null)
                .vehiculoDescripcion(vehiculo != null ? describirVehiculo(vehiculo) : null)
                .transaccionId(solicitud.getTransaccion() != null ? solicitud.getTransaccion().getId() : null)
                .tipoPago(solicitud.getTipoPago())
                .metodoPago(solicitud.getMetodoPago())
                .monto(solicitud.getMonto())
                .vendedorNombre(vendedor != null ? vendedor.getNombre() + " " + vendedor.getApellido() : null)
                .vendedorEmail(vendedor != null ? vendedor.getEmail() : null)
                .build();
    }
}
