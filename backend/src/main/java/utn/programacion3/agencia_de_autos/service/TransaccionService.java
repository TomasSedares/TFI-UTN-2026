package utn.programacion3.agencia_de_autos.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import utn.programacion3.agencia_de_autos.dto.request.AsignarVisitaRequestDTO;
import utn.programacion3.agencia_de_autos.dto.request.EditarTransaccionRequestDTO;
import utn.programacion3.agencia_de_autos.dto.request.PagoRequestDTO;
import utn.programacion3.agencia_de_autos.dto.request.ExtenderReservaRequestDTO;
import utn.programacion3.agencia_de_autos.dto.request.RegistrarPagosRequestDTO;
import utn.programacion3.agencia_de_autos.dto.request.ReponerEnVentaRequestDTO;
import utn.programacion3.agencia_de_autos.dto.request.RegistrarVentaRequestDTO;
import utn.programacion3.agencia_de_autos.dto.request.SolicitudTransaccionRequestDTO;
import utn.programacion3.agencia_de_autos.dto.request.TransaccionFilterDTO;
import utn.programacion3.agencia_de_autos.dto.request.TransaccionRequestDTO;
import utn.programacion3.agencia_de_autos.dto.response.PagoResponseDTO;
import utn.programacion3.agencia_de_autos.dto.response.TransaccionBalanceResponseDTO;
import utn.programacion3.agencia_de_autos.dto.response.VentaComisionResponseDTO;
import utn.programacion3.agencia_de_autos.dto.response.TransaccionComisionResponseDTO;
import utn.programacion3.agencia_de_autos.dto.response.TransaccionResponseDTO;
import utn.programacion3.agencia_de_autos.exception.NegocioException;
import utn.programacion3.agencia_de_autos.exception.ResourceNotFoundException;
import utn.programacion3.agencia_de_autos.exception.TransaccionNoModificableException;
import utn.programacion3.agencia_de_autos.exception.VehiculoNoDisponibleException;
import utn.programacion3.agencia_de_autos.mapper.SolicitudTransaccionMapper;
import utn.programacion3.agencia_de_autos.mapper.TransaccionMapper;
import utn.programacion3.agencia_de_autos.model.BalanceProyeccion;
import utn.programacion3.agencia_de_autos.model.PagoTransaccion;
import utn.programacion3.agencia_de_autos.model.Transaccion;
import utn.programacion3.agencia_de_autos.model.Usuario;
import utn.programacion3.agencia_de_autos.model.Vehiculo;
import utn.programacion3.agencia_de_autos.model.enums.EstadoTransaccion;
import utn.programacion3.agencia_de_autos.model.enums.EstadoVehiculo;
import utn.programacion3.agencia_de_autos.model.enums.Rol;
import utn.programacion3.agencia_de_autos.model.enums.TipoPago;
import utn.programacion3.agencia_de_autos.repository.PagoTransaccionRepository;
import utn.programacion3.agencia_de_autos.repository.TransaccionRepository;
import utn.programacion3.agencia_de_autos.repository.TransaccionSpecification;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TransaccionService {

    private final TransaccionRepository transaccionRepository;
    private final TransaccionMapper transaccionMapper;
    private final SolicitudTransaccionMapper solicitudTransaccionMapper;
    private final UsuarioService usuarioService;
    private final VehiculoServiceImpl vehiculoService;
    private final AuditoriaTransaccionService auditoriaTransaccionService;
    private final PagoTransaccionRepository pagoTransaccionRepository;
    private final EmailService emailService;

    // Reglas de negocio de visitas y reservas
    public static final int MAXIMO_VISITAS_POR_SEMANA = 3;
    public static final int DIAS_PARA_CONCRETAR = 7;

    // Una reserva vale 14 días y se puede extender de a 1 a 14 días, todas las veces que haga falta
    public static final int DIAS_VIGENCIA_RESERVA = 14;
    public static final int DIAS_MAXIMOS_HASTA_LA_VISITA = 14;

    // Separación mínima entre dos visitas del mismo vendedor (vendedores distintos pueden coincidir)
    public static final int HORAS_MINIMAS_ENTRE_VISITAS = 2;

    public static final BigDecimal comision_vendedores = new BigDecimal("0.05");   // 5%

    public static BigDecimal calcularComision(BigDecimal precio_final){
        return precio_final.multiply(TransaccionService.comision_vendedores);
    }


    @Transactional(readOnly = true)
    public Page<TransaccionResponseDTO> listarConFiltros(TransaccionFilterDTO filtros, Pageable pageable) {
        return transaccionRepository.findAll(TransaccionSpecification.conFiltros(filtros), pageable)
                .map(this::aRespuesta);
    }

    // Mapea la transacción y le agrega los pagos registrados y el total pagado
    private TransaccionResponseDTO aRespuesta(Transaccion transaccion) {
        TransaccionResponseDTO respuesta = transaccionMapper.toResponseDTO(transaccion);
        List<PagoTransaccion> pagosRegistrados = pagoTransaccionRepository
                .findByTransaccionIdOrderByIdAsc(transaccion.getId());

        respuesta.setPagos(pagosRegistrados.stream()
                .map(pago -> PagoResponseDTO.builder()
                        .id(pago.getId())
                        .metodoPago(pago.getMetodoPago())
                        .monto(pago.getMonto())
                        .tipo(pago.getTipo())
                        .fecha(pago.getFecha())
                        .build())
                .toList());
        respuesta.setTotal_pagado(pagosRegistrados.stream()
                .map(PagoTransaccion::getMonto)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        return respuesta;
    }


    @Transactional
    public TransaccionResponseDTO crear(TransaccionRequestDTO dto) {

        Usuario cliente = usuarioService.buscarEntityPorId(dto.getCliente_id());
        Usuario vendedor = usuarioService.buscarEntityPorId(dto.getVendedor_id());
        Vehiculo vehiculo = vehiculoService.obtenerVehiculoEntityPorId(dto.getVehiculo_id());

        if (vehiculo.getEstado() != EstadoVehiculo.DISPONIBLE)
            throw new VehiculoNoDisponibleException("El vehiculo requerido no está disponoble");

        Transaccion transaccion = transaccionMapper.toEntity(dto);
        transaccion.setCliente(cliente);
        transaccion.setVehiculo(vehiculo);
        transaccion.setVendedor(vendedor);
        // El precio de la transacción siempre es el precio de venta del vehículo
        transaccion.setPrecio_final(vehiculo.getPrecioVenta());
        iniciarReserva(transaccion);

        Transaccion transaccionGuardada = transaccionRepository.save(transaccion);
        Vehiculo vehiculoActualizado = actualizarDisponibilidadDelVehiculo(transaccionGuardada, EstadoTransaccion.RESERVA);
        auditoriaTransaccionService.registrarCreacion(transaccionGuardada);
        // Las solicitudes pendientes solo se cancelan si la reserva dejó al vehículo sin unidades libres
        if (vehiculoActualizado.getEstado() == EstadoVehiculo.RESERVADO)
            cancelarOtrasSolicitudes(transaccionGuardada);

        return aRespuesta(transaccionGuardada);
    }

    @Transactional
    public TransaccionResponseDTO solicitar(SolicitudTransaccionRequestDTO dto, String emailCliente) {

        Usuario cliente = usuarioService.buscarEntityPorEmail(emailCliente);
        Vehiculo vehiculo = vehiculoService.obtenerVehiculoEntityPorId(dto.getVehiculo_id());

        if (vehiculo.getEstado() != EstadoVehiculo.DISPONIBLE)
            throw new VehiculoNoDisponibleException("El vehiculo requerido no está disponible");

        if (transaccionRepository.existsByClienteEmailAndEstadoTransaccion(emailCliente, EstadoTransaccion.SOLICITAR))
            throw new NegocioException("Ya tenés una visita pendiente");

        Transaccion solicitud = solicitudTransaccionMapper.toEntity(dto);
        solicitud.setCliente(cliente);
        solicitud.setVehiculo(vehiculo);

        Transaccion solicitudGuardada = transaccionRepository.save(solicitud);
        auditoriaTransaccionService.registrarCreacion(solicitudGuardada);

        return aRespuesta(solicitudGuardada);
    }

    @Transactional
    public TransaccionResponseDTO asignar(Long id, AsignarVisitaRequestDTO dto, String emailVendedor) {

        Transaccion transaccion = buscarEntityPorId(id);
        Transaccion snapshotAnterior = crearSnapshot(transaccion);
        Usuario vendedor = usuarioService.buscarEntityPorEmail(emailVendedor);

        if (transaccion.getEstadoTransaccion() != EstadoTransaccion.SOLICITAR)
            throw new TransaccionNoModificableException("Solo se pueden asignar transacciones en estado SOLICITAR");

        if (transaccion.getVendedor() != null && !transaccion.getVendedor().getId().equals(vendedor.getId()))
            throw new NegocioException("La solicitud ya está asignada a otro vendedor");

        if (dto.getFechaVisita() != null
                && dto.getFechaVisita().isAfter(LocalDateTime.now().plusDays(DIAS_MAXIMOS_HASTA_LA_VISITA)))
            throw new NegocioException("La visita no puede agendarse con más de "
                    + DIAS_MAXIMOS_HASTA_LA_VISITA + " días de anticipación");

        if (dto.getFechaVisita() != null)
            validarSinChoqueDeHorario(vendedor.getId(), transaccion.getId(), dto.getFechaVisita());

        // Si ya tenía fecha de visita, el aviso al cliente es una reprogramación
        boolean esReprogramacion = transaccion.getFecha_visita() != null;

        // Solo la primera asignación cuenta para el límite semanal; reprogramar no suma
        if (transaccion.getVendedor() == null) {
            LocalDateTime inicioDeSemana = LocalDate.now()
                    .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    .atStartOfDay();
            long asignacionesDeLaSemana = transaccionRepository
                    .contarAsignacionesDesde(vendedor.getId(), inicioDeSemana);
            if (asignacionesDeLaSemana >= MAXIMO_VISITAS_POR_SEMANA)
                throw new NegocioException("Ya tenés " + MAXIMO_VISITAS_POR_SEMANA
                        + " solicitudes asignadas esta semana. Probá de nuevo la semana próxima");
            transaccion.setFecha_asignacion(LocalDateTime.now());
        }

        transaccion.setVendedor(vendedor);
        if (dto.getFechaVisita() != null)
            transaccion.setFecha_visita(dto.getFechaVisita());

        auditoriaTransaccionService.registrarCambio(snapshotAnterior, transaccion);

        Transaccion transaccionGuardada = transaccionRepository.save(transaccion);
        avisarVisitaAlCliente(transaccionGuardada, esReprogramacion);
        return aRespuesta(transaccionGuardada);
    }

    // Un vendedor no puede tener dos visitas pendientes con menos de 2 horas de diferencia (sí varias en el mismo día)
    private void validarSinChoqueDeHorario(Long vendedorId, Long transaccionId, LocalDateTime fechaVisita) {
        List<Transaccion> visitasCercanas = transaccionRepository.buscarVisitasEntre(
                vendedorId,
                EstadoTransaccion.SOLICITAR,
                transaccionId,
                fechaVisita.minusHours(HORAS_MINIMAS_ENTRE_VISITAS),
                fechaVisita.plusHours(HORAS_MINIMAS_ENTRE_VISITAS));

        if (!visitasCercanas.isEmpty()) {
            LocalDateTime visitaEnConflicto = visitasCercanas.get(0).getFecha_visita();
            throw new NegocioException("El vendedor ya tiene una visita el "
                    + visitaEnConflicto.format(DateTimeFormatter.ofPattern("dd/MM 'a las' HH:mm"))
                    + ". Entre dos visitas tiene que haber al menos " + HORAS_MINIMAS_ENTRE_VISITAS + " horas de diferencia.");
        }
    }

    // Arma los datos como texto simple (el envío corre en otro hilo) y manda el correo al cliente
    private void avisarVisitaAlCliente(Transaccion transaccion, boolean esReprogramacion) {
        if (transaccion.getFecha_visita() == null || transaccion.getCliente() == null) return;

        Vehiculo vehiculo = transaccion.getVehiculo();
        String descripcionVehiculo = vehiculo.getModelo().getMarca().getNombre() + " "
                + vehiculo.getModelo().getNombre() + " " + vehiculo.getAnio();
        Usuario cliente = transaccion.getCliente();
        Usuario vendedor = transaccion.getVendedor();

        emailService.enviarConfirmacionDeVisita(
                cliente.getEmail(),
                cliente.getNombre(),
                vendedor.getNombre() + " " + vendedor.getApellido(),
                descripcionVehiculo,
                transaccion.getFecha_visita(),
                esReprogramacion);
    }

    @Transactional
    public TransaccionResponseDTO actualizar(Long id, TransaccionRequestDTO dto) {

        Transaccion transaccion = buscarEntityPorId(id);
        Transaccion snapshotAnterior = crearSnapshot(transaccion);

        Usuario cliente = usuarioService.buscarEntityPorId(dto.getCliente_id());
        Usuario vendedor = usuarioService.buscarEntityPorId(dto.getVendedor_id());
        Vehiculo vehiculo = vehiculoService.obtenerVehiculoEntityPorId(dto.getVehiculo_id());

        transaccionMapper.updateEntityFromDto(
                dto,
                transaccion
        );
        transaccion.setCliente(cliente);
        transaccion.setVendedor(vendedor);
        transaccion.setVehiculo(vehiculo);

        EstadoTransaccion nuevoEstado = dto.getEstadoTransaccion();
        transaccion.setPrecio_final(vehiculo.getPrecioVenta());

        if ((nuevoEstado == EstadoTransaccion.SENIADO || nuevoEstado == EstadoTransaccion.VENDIDO)
                && nuevoEstado != snapshotAnterior.getEstadoTransaccion())
            throw new NegocioException("La seña y la venta se registran con sus pagos (métodos y montos)");

        if (nuevoEstado != snapshotAnterior.getEstadoTransaccion()) {
            if (snapshotAnterior.getEstadoTransaccion() == EstadoTransaccion.CANCELADO)
                throw new TransaccionNoModificableException("No se puede cambiar el estado de una Transaccion en CANCELADO");
            if (nuevoEstado == EstadoTransaccion.SOLICITAR)
                throw new TransaccionNoModificableException("No se puede volver una Transaccion al estado SOLICITAR");

            if (snapshotAnterior.getEstadoTransaccion() == EstadoTransaccion.SOLICITAR
                    && nuevoEstado != EstadoTransaccion.CANCELADO
                    && vehiculo.getEstado() != EstadoVehiculo.DISPONIBLE)
                throw new VehiculoNoDisponibleException("El vehiculo requerido ya no está disponible");

            asignacionCambioDeEstado(transaccion, nuevoEstado);
        }

        auditoriaTransaccionService.registrarCambio(snapshotAnterior, transaccion);

        return aRespuesta(transaccionRepository.save(transaccion));
    }


    // Edición de una visita (fecha, observaciones) o de una reserva/seña (observaciones, método de pago)
    @Transactional
    public TransaccionResponseDTO editar(Long id, EditarTransaccionRequestDTO dto, String emailActor) {

        Transaccion transaccion = buscarEntityPorId(id);
        Transaccion snapshotAnterior = crearSnapshot(transaccion);
        Usuario actor = usuarioService.buscarEntityPorEmail(emailActor);
        EstadoTransaccion estadoActual = transaccion.getEstadoTransaccion();

        if (estadoActual == EstadoTransaccion.CANCELADO || estadoActual == EstadoTransaccion.VENDIDO)
            throw new TransaccionNoModificableException("No se puede editar una transacción " + estadoActual);

        boolean esAdministrador = actor.getRolUsuario() == Rol.ADMINISTRADOR;
        boolean esVendedorDeLaTransaccion = transaccion.getVendedor() != null
                && transaccion.getVendedor().getId().equals(actor.getId());
        if (!esAdministrador && !esVendedorDeLaTransaccion)
            throw new NegocioException("Solo el vendedor asignado o un administrador pueden editar esta transacción");

        if (estadoActual == EstadoTransaccion.SOLICITAR) {
            if (dto.getFechaVisita() != null) {
                if (transaccion.getVendedor() == null)
                    throw new NegocioException("Para agendar la visita primero tiene que estar asignada a un vendedor");
                if (dto.getFechaVisita().isAfter(LocalDateTime.now().plusDays(DIAS_MAXIMOS_HASTA_LA_VISITA)))
                    throw new NegocioException("La visita no puede agendarse con más de "
                            + DIAS_MAXIMOS_HASTA_LA_VISITA + " días de anticipación");
                validarSinChoqueDeHorario(transaccion.getVendedor().getId(), transaccion.getId(), dto.getFechaVisita());
                transaccion.setFecha_visita(dto.getFechaVisita());
            }
        } else if (dto.getMetodoPago() != null) {
            transaccion.setMetodoPago(dto.getMetodoPago());
        }

        if (dto.getObservaciones() != null)
            transaccion.setObservaciones(dto.getObservaciones().trim());

        if (snapshotAnterior.getMetodoPago() != transaccion.getMetodoPago())
            auditoriaTransaccionService.registrarCambio(snapshotAnterior, transaccion);

        return aRespuesta(transaccionRepository.save(transaccion));
    }

    @Transactional(readOnly = true)
    public List<TransaccionResponseDTO> listarPorCliente(String emailCliente) {
        return transaccionRepository.findByClienteEmailOrderByIdDesc(emailCliente).stream()
                .map(this::aRespuesta)
                .toList();
    }

    @Transactional(readOnly = true)
    public TransaccionResponseDTO buscarPorId(Long id) {
        Transaccion transaccion = transaccionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Transaccion no encontrado con el ID: " + id));
        return aRespuesta(transaccion);
    }

    @Transactional(readOnly = true)
    public Transaccion buscarEntityPorId(Long id) {
        return transaccionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Transaccion no encontrado con el ID: " + id));
    }

    // Cambios de estado simples (cancelar). Señar y vender pasan por sus propios métodos con pagos
    @Transactional
    public TransaccionResponseDTO cambiarEstado(Long id, EstadoTransaccion estadoTransaccion) {

        if (estadoTransaccion == EstadoTransaccion.SENIADO || estadoTransaccion == EstadoTransaccion.VENDIDO)
            throw new NegocioException("La seña y la venta se registran con sus pagos (métodos y montos)");

        Transaccion transaccion = buscarEntityPorId(id);
        Transaccion snapshotAnterior = crearSnapshot(transaccion);

        if (transaccion.getEstadoTransaccion() == EstadoTransaccion.CANCELADO) {
            throw new TransaccionNoModificableException(transaccion.getId().toString());
        }

        asignacionCambioDeEstado(transaccion, estadoTransaccion);

        auditoriaTransaccionService.registrarCambio(snapshotAnterior, transaccion);

        return aRespuesta(transaccionRepository.save(transaccion));
    }

    // Registra una seña: uno o varios pagos cuya suma no puede superar lo que falta abonar del vehículo
    @Transactional
    public TransaccionResponseDTO registrarSenia(Long id, RegistrarPagosRequestDTO dto) {

        Transaccion transaccion = buscarEntityPorId(id);
        validarQuePuedeRecibirPagos(transaccion, "señar");

        BigDecimal precioVehiculo = transaccion.getVehiculo().getPrecioVenta();
        BigDecimal montoNuevo = sumarMontos(dto);
        BigDecimal faltaAbonar = precioVehiculo.subtract(pagoTransaccionRepository.sumarMontosPorTransaccion(id));

        if (montoNuevo.compareTo(faltaAbonar) > 0)
            throw new NegocioException("Los pagos suman $" + montoNuevo.toPlainString()
                    + " y solo faltan abonar $" + faltaAbonar.toPlainString() + " del vehículo");

        Transaccion snapshotAnterior = crearSnapshot(transaccion);
        guardarPagos(transaccion, dto, TipoPago.SENIA);

        transaccion.setPrecio_final(precioVehiculo);
        transaccion.setMetodoPago(dto.getPagos().get(0).getMetodoPago());
        transaccion.setEstadoTransaccion(EstadoTransaccion.SENIADO);

        auditoriaTransaccionService.registrarCambio(snapshotAnterior, transaccion, "Seña: " + describirPagos(dto));

        return aRespuesta(transaccionRepository.save(transaccion));
    }

    // Concreta la venta: los pagos nuevos más lo ya señado tienen que cubrir exactamente el precio del vehículo
    @Transactional
    public TransaccionResponseDTO registrarVenta(Long id, RegistrarVentaRequestDTO dto) {

        Transaccion transaccion = buscarEntityPorId(id);
        validarQuePuedeRecibirPagos(transaccion, "vender");

        String patenteNormalizada = normalizarPatente(dto.getPatente());
        if (!PATRON_PATENTE.matcher(patenteNormalizada).matches())
            throw new NegocioException("La patente no tiene un formato válido (AAA123 o AB123CD).");
        if (transaccionRepository.existsByPatente(patenteNormalizada))
            throw new NegocioException("Ya hay una venta registrada con la patente " + patenteNormalizada + ".");

        BigDecimal precioVehiculo = transaccion.getVehiculo().getPrecioVenta();
        BigDecimal montoNuevo = sumarMontos(dto);
        BigDecimal faltaAbonar = precioVehiculo.subtract(pagoTransaccionRepository.sumarMontosPorTransaccion(id));

        if (montoNuevo.compareTo(faltaAbonar) != 0)
            throw new NegocioException("Para concretar la venta hay que abonar exactamente $"
                    + faltaAbonar.toPlainString() + " y los pagos suman $" + montoNuevo.toPlainString());

        Transaccion snapshotAnterior = crearSnapshot(transaccion);
        guardarPagos(transaccion, dto, TipoPago.VENTA);

        transaccion.setPrecio_final(precioVehiculo);
        transaccion.setMetodoPago(dto.getPagos().get(0).getMetodoPago());
        transaccion.setPatente(patenteNormalizada);
        transaccion.setTitular_nombre(dto.getTitularNombre().trim());
        transaccion.setTitular_apellido(dto.getTitularApellido().trim());
        transaccion.setFecha_venta(LocalDate.now());
        asignacionCambioDeEstado(transaccion, EstadoTransaccion.VENDIDO);

        auditoriaTransaccionService.registrarCambio(snapshotAnterior, transaccion,
                "Venta: " + describirPagos(dto) + " · Patente " + patenteNormalizada
                        + " · Titular " + transaccion.getTitular_nombre() + " " + transaccion.getTitular_apellido());

        return aRespuesta(transaccionRepository.save(transaccion));
    }

    private void iniciarReserva(Transaccion transaccion) {
        LocalDateTime ahora = LocalDateTime.now();
        transaccion.setFecha_reserva(ahora);
        transaccion.setFecha_vencimiento(ahora.plusDays(DIAS_VIGENCIA_RESERVA));
    }

    // El vendedor extiende una reserva vigente explicando el motivo; queda registrado en el historial
    @Transactional
    public TransaccionResponseDTO extenderReserva(Long id, ExtenderReservaRequestDTO dto) {

        Transaccion transaccion = buscarEntityPorId(id);

        if (transaccion.getEstadoTransaccion() != EstadoTransaccion.RESERVA)
            throw new TransaccionNoModificableException("Solo se puede extender una reserva (las señas no vencen)");

        LocalDateTime ahora = LocalDateTime.now();
        LocalDateTime vencimientoActual = transaccion.getFecha_vencimiento() != null
                ? transaccion.getFecha_vencimiento()
                : (transaccion.getFecha_reserva() != null
                        ? transaccion.getFecha_reserva().plusDays(DIAS_VIGENCIA_RESERVA) : ahora);
        LocalDateTime nuevoVencimiento = (vencimientoActual.isAfter(ahora) ? vencimientoActual : ahora)
                .plusDays(dto.getDias());

        Transaccion snapshotAnterior = crearSnapshot(transaccion);
        transaccion.setFecha_vencimiento(nuevoVencimiento);

        auditoriaTransaccionService.registrarCambio(snapshotAnterior, transaccion,
                "Reserva extendida " + dto.getDias() + (dto.getDias() == 1 ? " día" : " días") + " (vence el "
                        + nuevoVencimiento.toLocalDate().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                        + "). Motivo: " + dto.getMotivo().trim());

        return aRespuesta(transaccionRepository.save(transaccion));
    }

    // Cancela una reserva o seña vigente y libera la unidad: el vehículo vuelve a estar a la venta.
    // La seña abonada NO se reintegra (queda registrada en el historial).
    @Transactional
    public TransaccionResponseDTO reponerEnVenta(Long id, ReponerEnVentaRequestDTO dto) {

        Transaccion transaccion = buscarEntityPorId(id);

        if (!EstadoTransaccion.QUE_APARTAN_UNIDAD.contains(transaccion.getEstadoTransaccion()))
            throw new TransaccionNoModificableException(
                    "Solo se puede volver a poner en venta un vehículo con una reserva o seña vigente");

        BigDecimal montoAbonado = pagoTransaccionRepository.sumarMontosPorTransaccion(id);
        EstadoTransaccion estadoAnterior = transaccion.getEstadoTransaccion();

        Transaccion snapshotAnterior = crearSnapshot(transaccion);
        transaccion.setMotivo_cancelacion(dto.getMotivo().trim());
        asignacionCambioDeEstado(transaccion, EstadoTransaccion.CANCELADO);

        String detalle = "Vehículo vuelto a poner en venta (" + (estadoAnterior == EstadoTransaccion.SENIADO ? "seña" : "reserva")
                + " cancelada). Motivo: " + dto.getMotivo().trim();
        if (montoAbonado != null && montoAbonado.signum() > 0)
            detalle += " · Seña de $" + montoAbonado.toPlainString() + " no reintegrada";

        auditoriaTransaccionService.registrarCambio(snapshotAnterior, transaccion, detalle);

        return aRespuesta(transaccionRepository.save(transaccion));
    }

    // Patentes argentinas: formato viejo (AAA123) y Mercosur (AB123CD). No existe una API pública
    // para consultar patentes, así que se valida el formato y que no se repita entre las ventas de la agencia.
    private static final java.util.regex.Pattern PATRON_PATENTE =
            java.util.regex.Pattern.compile("^[A-Z]{3}[0-9]{3}$|^[A-Z]{2}[0-9]{3}[A-Z]{2}$");

    // Ej: "Efectivo $5000000 + Transferencia $17500000"
    private String describirPagos(RegistrarPagosRequestDTO dto) {
        return dto.getPagos().stream()
                .map(pago -> {
                    String nombreMetodo = pago.getMetodoPago().name();
                    return nombreMetodo.charAt(0) + nombreMetodo.substring(1).toLowerCase()
                            + " $" + pago.getMonto().toPlainString();
                })
                .collect(java.util.stream.Collectors.joining(" + "));
    }

    private String normalizarPatente(String patente) {
        return patente.replaceAll("[\\s-]", "").toUpperCase();
    }

    // Recalcula el estado del vehículo según su stock y las unidades apartadas por reservas/señas vigentes.
    // Al venderse una unidad se descuenta del stock: si no queda ninguna, el vehículo sale del catálogo.
    private Vehiculo actualizarDisponibilidadDelVehiculo(Transaccion transaccion, EstadoTransaccion nuevoEstado) {

        Vehiculo vehiculo = vehiculoService.obtenerVehiculoEntityPorId(transaccion.getVehiculo().getId());

        long otrasUnidadesApartadas = transaccion.getId() == null
                ? transaccionRepository.countByVehiculoIdAndEstadoTransaccionIn(
                        vehiculo.getId(), EstadoTransaccion.QUE_APARTAN_UNIDAD)
                : transaccionRepository.countByVehiculoIdAndEstadoTransaccionInAndIdNot(
                        vehiculo.getId(), EstadoTransaccion.QUE_APARTAN_UNIDAD, transaccion.getId());

        if (nuevoEstado == EstadoTransaccion.VENDIDO)
            vehiculo.setStock(Math.max(0, vehiculo.getStock() - 1));

        long unidadesApartadas = otrasUnidadesApartadas
                + (EstadoTransaccion.QUE_APARTAN_UNIDAD.contains(nuevoEstado) ? 1 : 0);

        return vehiculoService.cambiarEstadoEntity(vehiculo.getId(), vehiculo.estadoSegunStock(unidadesApartadas));
    }

    private void validarQuePuedeRecibirPagos(Transaccion transaccion, String accion) {
        EstadoTransaccion estado = transaccion.getEstadoTransaccion();
        if (estado != EstadoTransaccion.RESERVA && estado != EstadoTransaccion.SENIADO)
            throw new TransaccionNoModificableException("Solo se puede " + accion
                    + " una transacción en estado RESERVA o SENIADO");
    }

    private BigDecimal sumarMontos(RegistrarPagosRequestDTO dto) {
        return dto.getPagos().stream()
                .map(PagoRequestDTO::getMonto)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private void guardarPagos(Transaccion transaccion, RegistrarPagosRequestDTO dto, TipoPago tipo) {
        List<PagoTransaccion> pagosNuevos = dto.getPagos().stream()
                .map(pago -> PagoTransaccion.builder()
                        .transaccion(transaccion)
                        .metodoPago(pago.getMetodoPago())
                        .monto(pago.getMonto())
                        .tipo(tipo)
                        .build())
                .toList();
        pagoTransaccionRepository.saveAll(pagosNuevos);
    }

    // Cancela las visitas asignadas (DIAS_PARA_CONCRETAR días) y las reservas cuyo vencimiento ya pasó.
    // Las transacciones señadas no vencen porque ya hay dinero de por medio.
    @Transactional
    public void cancelarVencidas() {
        LocalDateTime limite = LocalDateTime.now().minusDays(DIAS_PARA_CONCRETAR);

        List<Transaccion> vencidas = new java.util.ArrayList<>();
        vencidas.addAll(transaccionRepository.buscarAsignadasAnterioresA(EstadoTransaccion.SOLICITAR, limite));
        vencidas.addAll(transaccionRepository.buscarReservasVencidas(EstadoTransaccion.RESERVA, LocalDateTime.now()));

        for (Transaccion vencida : vencidas) {
            Transaccion snapshotAnterior = crearSnapshot(vencida);
            vencida.setMotivo_cancelacion("Venció el plazo sin concretarse");
            asignacionCambioDeEstado(vencida, EstadoTransaccion.CANCELADO);
            auditoriaTransaccionService.registrarCambio(snapshotAnterior, vencida, "Cancelada automáticamente: venció el plazo");
        }
        transaccionRepository.saveAll(vencidas);
    }

    private void asignacionCambioDeEstado(Transaccion transaccion, EstadoTransaccion nuevoEstado) {

        if (transaccion.getEstadoTransaccion() == EstadoTransaccion.VENDIDO) {
            throw new TransaccionNoModificableException("No se puede cambiar el estado de una Transaccion en VENDIDO");
        }

        if (nuevoEstado == EstadoTransaccion.VENDIDO) {
            actualizarDisponibilidadDelVehiculo(transaccion, nuevoEstado);

            // Calcula automaticamente la comision del vendedor cuando se concreta la venta
            transaccion.setComision_calculada(calcularComision(transaccion.getPrecio_final()));

        } else if (nuevoEstado == EstadoTransaccion.CANCELADO) {
            if (transaccion.getEstadoTransaccion() != EstadoTransaccion.SOLICITAR)
                actualizarDisponibilidadDelVehiculo(transaccion, nuevoEstado);

        } else {
            Vehiculo vehiculoActualizado = actualizarDisponibilidadDelVehiculo(transaccion, nuevoEstado);
            if (nuevoEstado == EstadoTransaccion.RESERVA && transaccion.getEstadoTransaccion() != EstadoTransaccion.RESERVA)
                iniciarReserva(transaccion);
            // Las otras solicitudes solo se cancelan si ya no quedan unidades libres
            if (vehiculoActualizado.getEstado() == EstadoVehiculo.RESERVADO)
                cancelarOtrasSolicitudes(transaccion);
        }

        transaccion.setEstadoTransaccion(nuevoEstado);
    }

    private void cancelarOtrasSolicitudes(Transaccion reservada) {
        List<Transaccion> solicitudes = transaccionRepository.findByVehiculoIdAndEstadoTransaccionAndIdNot(
                reservada.getVehiculo().getId(), EstadoTransaccion.SOLICITAR, reservada.getId());

        for (Transaccion solicitud : solicitudes) {
            Transaccion snapshotAnterior = crearSnapshot(solicitud);
            solicitud.setEstadoTransaccion(EstadoTransaccion.CANCELADO);
            auditoriaTransaccionService.registrarCambio(snapshotAnterior, solicitud);
        }

        transaccionRepository.saveAll(solicitudes);
    }

    @Transactional(readOnly = true)
    public TransaccionComisionResponseDTO comisionPorVendedor(TransaccionFilterDTO filtros) {

        Usuario vendedor = usuarioService.buscarEntityPorId(filtros.getVendedor_id());
        if (vendedor.getRolUsuario() != Rol.VENDEDOR)
            throw new ResourceNotFoundException("El id solicitado no pertenece a un vendedor");

        // Las comisiones se cuentan por el día en que se concretó la venta
        List<Transaccion> ventasDelPeriodo = transaccionRepository.buscarVentasDeVendedor(
                vendedor.getId(), EstadoTransaccion.VENDIDO, filtros.getFechaDesde(), filtros.getFechaHasta());

        List<VentaComisionResponseDTO> ventas = ventasDelPeriodo.stream()
                .map(venta -> VentaComisionResponseDTO.builder()
                        .transaccion_id(venta.getId())
                        .marca(venta.getVehiculo().getModelo().getMarca().getNombre())
                        .modelo(venta.getVehiculo().getModelo().getNombre())
                        .anio(venta.getVehiculo().getAnio())
                        .patente(venta.getPatente())
                        .fecha_venta(venta.getFecha_venta())
                        .precio_final(venta.getPrecio_final())
                        .comision(venta.getComision_calculada())
                        .build())
                .toList();

        BigDecimal totalComisiones = ventasDelPeriodo.stream()
                .map(Transaccion::getComision_calculada)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return TransaccionComisionResponseDTO.builder()
                .id(vendedor.getId())
                .vendedor_id(vendedor.getId())
                .nombre_completo(vendedor.getNombre() + " " + vendedor.getApellido())
                .email(vendedor.getEmail())
                .comision_total(totalComisiones)
                .ventas(ventas)
                .build();
    }


    @Transactional(readOnly = true)
    public TransaccionBalanceResponseDTO obtenerBalance(LocalDate desde, LocalDate hasta) {


        BalanceProyeccion resultado = transaccionRepository.calcularBalanceEntreFechas(desde, hasta)
                .orElse(null);


        if (resultado == null){
            return TransaccionBalanceResponseDTO.builder()
                    .precios_final_total(BigDecimal.ZERO)
                    .comisiones_total(BigDecimal.ZERO)
                    .costos_vehiculos_vendidos(BigDecimal.ZERO)
                    .ingreso_final(BigDecimal.ZERO)
                    .fecha_desde(desde)
                    .fecha_hasta(hasta)
                    .build();
        }

        BigDecimal precioTotal = resultado.getPrecioFinalTotal() != null ? resultado.getPrecioFinalTotal() : BigDecimal.ZERO;
        BigDecimal comisionesTotal = resultado.getComisionesTotal() != null ? resultado.getComisionesTotal() : BigDecimal.ZERO;
        BigDecimal costosVehiculos = resultado.getCostosVehiculos() != null ? resultado.getCostosVehiculos() : BigDecimal.ZERO;


        BigDecimal ingresoFinal = precioTotal.subtract(costosVehiculos).subtract(comisionesTotal);

        return TransaccionBalanceResponseDTO.builder()
                .precios_final_total(precioTotal)
                .comisiones_total(comisionesTotal)
                .costos_vehiculos_vendidos(costosVehiculos)
                .ingreso_final(ingresoFinal)
                .fecha_desde(desde)
                .fecha_hasta(hasta)
                .build();
    }

    private Transaccion crearSnapshot(Transaccion transaccion){
        return Transaccion.builder()
                .id(transaccion.getId())
                .estadoTransaccion(transaccion.getEstadoTransaccion())
                .precio_final(transaccion.getPrecio_final())
                .vendedor(transaccion.getVendedor())
                .cliente(transaccion.getCliente())
                .vehiculo(transaccion.getVehiculo())
                .metodoPago(transaccion.getMetodoPago())
                .build();
    }
}
