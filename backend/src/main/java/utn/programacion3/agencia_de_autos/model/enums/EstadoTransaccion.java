package utn.programacion3.agencia_de_autos.model.enums;

public enum EstadoTransaccion {
    SOLICITAR, RESERVA, SENIADO, VENDIDO, CANCELADO;

    // Una reserva o una seña aparta una unidad del stock del vehículo hasta que se vende o se cancela
    public static final java.util.List<EstadoTransaccion> QUE_APARTAN_UNIDAD = java.util.List.of(RESERVA, SENIADO);
}
