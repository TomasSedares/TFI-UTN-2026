import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable, Service } from '@angular/core';
import { Observable } from 'rxjs';
import { Pagina } from '../models/Vehiculo';
import { TRANSACCIONES_URL } from './api_config';
import { ActualizarTransaccion, AsignarVisita, BalanceTransacciones, ComisionVendedor, CrearTransaccion, EditarTransaccion, ExtenderReservaRequest, FiltrosTransaccion, ReponerEnVentaRequest, PagoRequest, SolicitarTransaccion, Transaccion, VenderRequest } from '../models/Transacciones';


@Service()
export class TransaccionService {
  private readonly http = inject(HttpClient);

  listar(pagina = 0, tamanio = 10, filtros: FiltrosTransaccion = {}): Observable<Pagina<Transaccion>> {
    let params = new HttpParams().set('page', pagina).set('size', tamanio).set('sort', 'id,asc');
    if (filtros.estadoTransaccion !== undefined) params = params.set('estadoTransaccion', filtros.estadoTransaccion);
    if (filtros.tipoModelo) params = params.set('tipoModelo', filtros.tipoModelo);
    if (filtros.fechaDesde) params = params.set('fechaDesde', filtros.fechaDesde);
    if (filtros.fechaHasta) params = params.set('fechaHasta', filtros.fechaHasta);
    return this.http.get<Pagina<Transaccion>>(TRANSACCIONES_URL, { params });
  }

  misTramites(): Observable<Transaccion[]> {
    return this.http.get<Transaccion[]>(`${TRANSACCIONES_URL}/mis-tramites`);
  }

  obtenerPorId(id: number): Observable<Transaccion> {
    return this.http.get<Transaccion>(`${TRANSACCIONES_URL}/${id}`);
  }

  crear(transaccion: CrearTransaccion): Observable<Transaccion> {
    return this.http.post<Transaccion>(TRANSACCIONES_URL, transaccion);
  }

  solicitar(solicitud: SolicitarTransaccion): Observable<Transaccion> {
    return this.http.post<Transaccion>(`${TRANSACCIONES_URL}/solicitar`, solicitud);
  }

  actualizar(id: number, transaccion: ActualizarTransaccion): Observable<Transaccion> {
    return this.http.put<Transaccion>(`${TRANSACCIONES_URL}/${id}`, transaccion);
  }

  asignar(id: number, datos: AsignarVisita): Observable<Transaccion> {
    return this.http.patch<Transaccion>(`${TRANSACCIONES_URL}/${id}/asignar`, datos);
  }

  editar(id: number, datos: EditarTransaccion): Observable<Transaccion> {
    return this.http.patch<Transaccion>(`${TRANSACCIONES_URL}/${id}/editar`, datos);
  }

  senar(id: number, pagos: PagoRequest[]): Observable<Transaccion> {
    return this.http.post<Transaccion>(`${TRANSACCIONES_URL}/${id}/seniar`, { pagos });
  }

  extenderReserva(id: number, datos: ExtenderReservaRequest): Observable<Transaccion> {
    return this.http.post<Transaccion>(`${TRANSACCIONES_URL}/${id}/extender`, datos);
  }

  reponerEnVenta(id: number, datos: ReponerEnVentaRequest): Observable<Transaccion> {
    return this.http.post<Transaccion>(`${TRANSACCIONES_URL}/${id}/reponer`, datos);
  }

  vender(id: number, datosDeVenta: VenderRequest): Observable<Transaccion> {
    return this.http.post<Transaccion>(`${TRANSACCIONES_URL}/${id}/vender`, datosDeVenta);
  }

  cancelar(id: number): Observable<Transaccion> {
    return this.http.patch<Transaccion>(`${TRANSACCIONES_URL}/${id}/cancelar`, null);
  }

  obtenerBalance(fechaDesde: Date, fechaHasta: Date): Observable<BalanceTransacciones> {
    const params = new HttpParams()
      .set('fechaDesde', this.formatearFecha(fechaDesde))
      .set('fechaHasta', this.formatearFecha(fechaHasta));

    return this.http.get<BalanceTransacciones>(`${TRANSACCIONES_URL}/rendimiento`, { params });
  }

  comisionPorVendedor(vendedorId: number, fechaDesde: Date, fechaHasta: Date): Observable<ComisionVendedor> {
    const params = new HttpParams()
      .set('fechaDesde', this.formatearFecha(fechaDesde))
      .set('fechaHasta', this.formatearFecha(fechaHasta));
    return this.http.get<ComisionVendedor>(`${TRANSACCIONES_URL}/comision-vendedor/${vendedorId}`, { params });
  }

  formatearFecha(fecha: Date): string {
    const anio = fecha.getFullYear();
    const mes = String(fecha.getMonth() + 1).padStart(2, '0');
    const dia = String(fecha.getDate()).padStart(2, '0');
    return `${anio}-${mes}-${dia}`;
  }
}
