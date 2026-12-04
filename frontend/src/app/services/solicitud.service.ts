import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { Observable } from 'rxjs';
import { SOLICITUDES_URL } from './api_config';
import { EstadoSolicitud, Solicitud, SolicitarVehiculoRequest, SolicitarVisitaRequest } from '../models/Solicitudes';

@Service()
export class SolicitudService {
  private readonly http = inject(HttpClient);

  solicitarVisita(datos: SolicitarVisitaRequest): Observable<Solicitud> {
    return this.http.post<Solicitud>(`${SOLICITUDES_URL}/visita`, datos);
  }

  solicitarVehiculo(datos: SolicitarVehiculoRequest): Observable<Solicitud> {
    return this.http.post<Solicitud>(`${SOLICITUDES_URL}/vehiculo`, datos);
  }

  listar(estado?: EstadoSolicitud): Observable<Solicitud[]> {
    let params = new HttpParams();
    if (estado) params = params.set('estado', estado);
    return this.http.get<Solicitud[]>(SOLICITUDES_URL, { params });
  }

  misSolicitudes(): Observable<Solicitud[]> {
    return this.http.get<Solicitud[]>(`${SOLICITUDES_URL}/mis-solicitudes`);
  }

  cancelar(id: number): Observable<Solicitud> {
    return this.http.patch<Solicitud>(`${SOLICITUDES_URL}/${id}/cancelar`, {});
  }

  aceptar(id: number): Observable<Solicitud> {
    return this.http.patch<Solicitud>(`${SOLICITUDES_URL}/${id}/aceptar`, {});
  }
}
