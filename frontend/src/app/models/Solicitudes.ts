export type TipoSolicitud = 'VISITA' | 'VEHICULO';
export type EstadoSolicitud = 'PENDIENTE' | 'ACEPTADA' | 'CANCELADA';
import { MetodoPago } from './Transacciones';

export type TipoPagoSolicitud = 'RESERVA' | 'SENIA';

// Formas de pago habilitadas desde la página (el efectivo se paga en la agencia)
export const METODOS_PAGO_ONLINE: MetodoPago[] = [MetodoPago.TRANSFERENCIA, MetodoPago.TARJETA_CREDITO, MetodoPago.TARJETA_DEBITO];

// Mismas reglas que el backend (el backend es el que las hace cumplir)
export const MONTO_RESERVA = 50000;
export const PORCENTAJE_SENIA = 0.1;
export const DIAS_VIGENCIA_RESERVA = 14;
export const HORA_DE_APERTURA = '09:00';
export const HORA_DE_CIERRE = '18:00';
export const DIAS_MAXIMOS_HASTA_LA_VISITA = 14;

export const ETIQUETA_TIPO_SOLICITUD: Record<TipoSolicitud, string> = {
  VISITA: 'Visita a la agencia',
  VEHICULO: 'Pedido de vehículo',
};

export const ETIQUETA_ESTADO_SOLICITUD: Record<EstadoSolicitud, string> = {
  PENDIENTE: 'Pendiente',
  ACEPTADA: 'Aceptada',
  CANCELADA: 'Cancelada',
};

export const ETIQUETA_TIPO_PAGO_SOLICITUD: Record<TipoPagoSolicitud, string> = {
  RESERVA: 'Reserva',
  SENIA: 'Seña',
};

export interface Solicitud {
  id: number;
  tipo: TipoSolicitud;
  estado: EstadoSolicitud;
  nombre: string;
  apellido: string;
  contacto: string;
  clienteEmail: string;
  fechaHora: string;
  fechaCreacion: string;
  fechaAceptacion: string | null;
  vehiculoId: number | null;
  vehiculoDescripcion: string | null;
  transaccionId: number | null;
  tipoPago: TipoPagoSolicitud | null;
  monto: number | null;
  metodoPago: MetodoPago | null;
  vendedorNombre: string | null;
  vendedorEmail: string | null;
}

export interface SolicitarVisitaRequest {
  nombre: string;
  apellido: string;
  contacto: string;
  fechaHora: string;
}

export interface SolicitarVehiculoRequest extends SolicitarVisitaRequest {
  vehiculoId: number;
  tipoPago: TipoPagoSolicitud;
  metodoPago: MetodoPago;
}
