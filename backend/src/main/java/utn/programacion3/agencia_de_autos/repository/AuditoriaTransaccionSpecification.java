package utn.programacion3.agencia_de_autos.repository;

import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;
import utn.programacion3.agencia_de_autos.dto.request.AuditoriaTransaccionCambiosFilterDTO;
import utn.programacion3.agencia_de_autos.dto.request.AuditoriaTransaccionFilterDTO;
import utn.programacion3.agencia_de_autos.model.AuditoriaTransaccion;
import utn.programacion3.agencia_de_autos.model.Transaccion;

import java.util.ArrayList;
import java.util.List;

public class AuditoriaTransaccionSpecification {

    public static Specification<AuditoriaTransaccion> conFiltros(AuditoriaTransaccionFilterDTO filtros) {
        return (root, query, cb) -> {

            List<Predicate> predicates = new ArrayList<>();

            if (filtros.getTransaccionId() != null) {
                predicates.add(cb.equal(root.get("transaccion_id"), filtros.getTransaccionId()));
            }
            if (filtros.getVendedorId() != null) {
                predicates.add(cb.equal(root.get("vendedor_id"), filtros.getVendedorId()));
            }
            if (filtros.getTipoModelo() != null) {
                // La auditoría guarda solo el id de la transacción: se buscan las transacciones de ese tipo de vehículo
                Subquery<Long> idsTransaccionesDelTipo = query.subquery(Long.class);
                Root<Transaccion> transaccionRaiz = idsTransaccionesDelTipo.from(Transaccion.class);
                idsTransaccionesDelTipo.select(transaccionRaiz.get("id"))
                        .where(cb.equal(transaccionRaiz.get("vehiculo").get("modelo").get("tipoModelo"), filtros.getTipoModelo()));
                predicates.add(root.get("transaccion_id").in(idsTransaccionesDelTipo));
            }
            if (filtros.getTipoModelo() != null) {
                // La auditoría guarda solo el id de la transacción: se buscan las transacciones de ese tipo de vehículo
                Subquery<Long> transaccionesDelTipo = query.subquery(Long.class);
                Root<Transaccion> transaccion = transaccionRaiz.from(Transaccion.class);
            }
            if (filtros.getFechaDesde() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("created_at"), filtros.getFechaDesde()));
            }
            if (filtros.getFechaHasta() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("created_at"), filtros.getFechaHasta()));
            }
            if (filtros.getPrecioFinalAnterior() != null) {
                predicates.add(cb.equal(root.get("precioFinalAnterior"), filtros.getPrecioFinalAnterior()));
            }
            if (filtros.getPrecioFinalNuevo() != null) {
                predicates.add(cb.equal(root.get("precioFinalNuevo"), filtros.getPrecioFinalNuevo()));
            }
            if (filtros.getMetodoPagoAnterior() != null) {
                predicates.add(cb.equal(root.get("metodoPagoAnterior"), filtros.getMetodoPagoAnterior()));
            }
            if (filtros.getMetodoPagoNuevo() != null) {
                predicates.add(cb.equal(root.get("metodoPagoNuevo"), filtros.getMetodoPagoNuevo()));
            }
            if (filtros.getEstadoAnterior() != null) {
                predicates.add(cb.equal(root.get("estadoAnterior"), filtros.getEstadoAnterior()));
            }
            if (filtros.getEstadoNuevo() != null) {
                predicates.add(cb.equal(root.get("estadoNuevo"), filtros.getEstadoNuevo()));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    public static Specification<AuditoriaTransaccion> cambioEstado(AuditoriaTransaccionCambiosFilterDTO filtros) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            predicates.add(cb.notEqual(root.get("estadoAnterior"), root.get("estadoNuevo")));

            if (filtros.getTransaccionId() != null) {
                predicates.add(cb.equal(root.get("transaccionId"), filtros.getTransaccionId()));
            }
            if (filtros.getFechaDesde() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("created_at"), filtros.getFechaDesde()));
            }
            if (filtros.getFechaHasta() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("created_at"), filtros.getFechaHasta()));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    public static Specification<AuditoriaTransaccion> cambioPrecio(AuditoriaTransaccionCambiosFilterDTO filtros) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            predicates.add(cb.notEqual(root.get("precioFinalAnterior"), root.get("precioFinalNuevo")));

            if (filtros.getTransaccionId() != null) {
                predicates.add(cb.equal(root.get("transaccionId"), filtros.getTransaccionId()));
            }
            if (filtros.getFechaDesde() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("created_at"), filtros.getFechaDesde()));
            }
            if (filtros.getFechaHasta() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("created_at"), filtros.getFechaHasta()));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
