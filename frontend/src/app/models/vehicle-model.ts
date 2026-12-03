export default interface Vehicle {
  stock: number;
  anio: number;
  precioAdquisicion: number;
  precioVenta: number;
  modeloId: number;
  kilometraje: number;
  color: string;
  descripcion: string;
  estado: 'DISPONIBLE' | 'RESERVADO' | 'VENDIDO' | 'BAJA';
  tipoTransmision: 'MANUAL' | 'AUTOMATICA';
  tipoCombustible: 'NAFTA' | 'DIESEL' | 'HIBRIDO' | 'ELECTRICO';
}