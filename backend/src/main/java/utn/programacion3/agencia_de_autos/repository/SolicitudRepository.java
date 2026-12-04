package utn.programacion3.agencia_de_autos.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import utn.programacion3.agencia_de_autos.model.Solicitud;
import utn.programacion3.agencia_de_autos.model.enums.EstadoSolicitud;
import utn.programacion3.agencia_de_autos.model.enums.TipoSolicitud;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface SolicitudRepository extends JpaRepository<Solicitud, Long> {

    List<Solicitud> findByClienteEmailOrderByIdDesc(String emailCliente);

    List<Solicitud> findAllByOrderByFechaHoraAsc();

    List<Solicitud> findByTransaccionId(Long transaccionId);

    List<Solicitud> findByEstadoOrderByFechaHoraAsc(EstadoSolicitud estado);

    boolean existsByClienteEmailAndTipoAndEstado(String emailCliente, TipoSolicitud tipo, EstadoSolicitud estado);

    // Solicitudes que el vendedor aceptó desde "desde" (para el límite semanal)
    long countByVendedorIdAndEstadoAndFechaAceptacionGreaterThanEqual(
            Long vendedorId, EstadoSolicitud estado, LocalDateTime desde);

    // Visitas ya aceptadas por el vendedor que caen estrictamente entre "desde" y "hasta"
    @Query("SELECT s FROM Solicitud s WHERE s.vendedor.id = :vendedorId AND s.estado = :estado " +
            "AND s.id <> :solicitudId AND s.fechaHora > :desde AND s.fechaHora < :hasta " +
            "ORDER BY s.fechaHora")
    List<Solicitud> buscarVisitasEntre(
            @Param("vendedorId") Long vendedorId,
            @Param("estado") EstadoSolicitud estado,
            @Param("solicitudId") Long solicitudId,
            @Param("desde") LocalDateTime desde,
            @Param("hasta") LocalDateTime hasta);
}
