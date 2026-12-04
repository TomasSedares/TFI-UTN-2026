import { CurrencyPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MAT_DATE_LOCALE, provideNativeDateAdapter } from '@angular/material/core';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatRadioModule } from '@angular/material/radio';
import type { ApiError } from '../../models/ApiError';
import {
  DIAS_MAXIMOS_HASTA_LA_VISITA,
  DIAS_VIGENCIA_RESERVA,
  HORA_DE_APERTURA,
  HORA_DE_CIERRE,
  MONTO_RESERVA,
  PORCENTAJE_SENIA,
  METODOS_PAGO_ONLINE,
  Solicitud,
  TipoPagoSolicitud,
} from '../../models/Solicitudes';
import { ETIQUETA_METODO_PAGO, MetodoPago } from '../../models/Transacciones';
import type { Vehiculo } from '../../models/Vehiculo';
import { SolicitudService } from '../../services/solicitud.service';
import { UsuarioService } from '../../services/usuario.service';

// Si viene un vehículo el formulario es "Solicitar vehículo" (con pago simulado);
// si no viene, es "Solicitar visita en agencia".
export interface SolicitarDialogData {
  vehiculo?: Vehiculo;
}

const MSG = {
  camposObligatorios: 'Completá nombre, apellido y contacto.',
  fechaIncompleta: 'Elegí el día y la hora de la visita.',
  fechaPasada: 'La visita tiene que ser en una fecha y hora futura.',
  fechaLejana: `La visita no puede pedirse con más de ${DIAS_MAXIMOS_HASTA_LA_VISITA} días de anticipación.`,
  fueraDeHorario: `La visita tiene que ser entre las ${HORA_DE_APERTURA} y las ${HORA_DE_CIERRE}.`,
  tarjetaTitular: 'Escribí el nombre del titular de la tarjeta.',
  tarjetaNumero: 'El número de tarjeta tiene que tener entre 13 y 19 dígitos.',
  tarjetaVencimiento: 'El vencimiento tiene que ser MM/AA y no estar vencido.',
  tarjetaCodigo: 'El código de seguridad tiene que tener 3 o 4 dígitos.',
  errorEnvio: 'No se pudo enviar la solicitud. Intentá de nuevo.',
};

@Component({
  selector: 'app-solicitar-dialog',
  imports: [
    FormsModule,
    CurrencyPipe,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
    MatDatepickerModule,
    MatRadioModule,
    MatSelectModule,
    MatButton,
  ],
  providers: [{ provide: MAT_DATE_LOCALE, useValue: 'es-AR' }, provideNativeDateAdapter()],
  templateUrl: './solicitar-dialog.component.html',
})
export class SolicitarDialogComponent {
  protected readonly datos = inject<SolicitarDialogData>(MAT_DIALOG_DATA);
  private readonly dialogRef = inject<MatDialogRef<SolicitarDialogComponent, Solicitud>>(MatDialogRef);
  private readonly solicitudService = inject(SolicitudService);
  private readonly usuarioService = inject(UsuarioService);

  protected readonly vehiculo = this.datos.vehiculo ?? null;
  protected readonly horaDeApertura = HORA_DE_APERTURA;
  protected readonly horaDeCierre = HORA_DE_CIERRE;
  protected readonly diasVigenciaReserva = DIAS_VIGENCIA_RESERVA;
  protected readonly montoReserva = MONTO_RESERVA;
  protected readonly hoy = new Date();
  protected readonly maximo = new Date(Date.now() + DIAS_MAXIMOS_HASTA_LA_VISITA * 24 * 60 * 60 * 1000);

  protected readonly nombre = signal('');
  protected readonly apellido = signal('');
  protected readonly contacto = signal('');
  protected readonly dia = signal<Date | null>(null);
  protected readonly hora = signal('');

  protected readonly tipoPago = signal<TipoPagoSolicitud>('RESERVA');
  protected readonly metodosPago = METODOS_PAGO_ONLINE;
  protected readonly etiquetaMetodoPago = ETIQUETA_METODO_PAGO;
  protected readonly metodoPago = signal<MetodoPago>(MetodoPago.TRANSFERENCIA);
  protected readonly pagaConTarjeta = computed(() => this.metodoPago() !== MetodoPago.TRANSFERENCIA);
  protected readonly titularTarjeta = signal('');
  protected readonly numeroTarjeta = signal('');
  protected readonly vencimientoTarjeta = signal('');
  protected readonly codigoTarjeta = signal('');

  protected readonly error = signal('');
  protected readonly enviando = signal(false);

  protected readonly montoSenia = computed(() => Math.round((this.vehiculo?.precioVenta ?? 0) * PORCENTAJE_SENIA * 100) / 100);
  protected readonly montoAPagar = computed(() => (this.tipoPago() === 'RESERVA' ? MONTO_RESERVA : this.montoSenia()));

  constructor() {
    // Se completan los datos que ya conocemos de la cuenta; el cliente los puede cambiar
    this.usuarioService.getMe().subscribe({
      next: (usuario) => {
        if (!this.nombre()) this.nombre.set(usuario.nombre);
        if (!this.apellido()) this.apellido.set(usuario.apellido);
        if (!this.contacto()) this.contacto.set(usuario.email);
      },
    });
  }

  protected confirmar(): void {
    const mensajeDeError = this.validar();
    if (mensajeDeError) {
      this.error.set(mensajeDeError);
      return;
    }

    const fechaHora = this.armarFechaHora();
    const datosBasicos = {
      nombre: this.nombre().trim(),
      apellido: this.apellido().trim(),
      contacto: this.contacto().trim(),
      fechaHora,
    };

    this.error.set('');
    this.enviando.set(true);

    const peticion = this.vehiculo
      ? this.solicitudService.solicitarVehiculo({ ...datosBasicos, vehiculoId: this.vehiculo.id, tipoPago: this.tipoPago(), metodoPago: this.metodoPago() })
      : this.solicitudService.solicitarVisita(datosBasicos);

    peticion.subscribe({
      next: (solicitud) => {
        this.enviando.set(false);
        this.dialogRef.close(solicitud);
      },
      error: (respuesta: HttpErrorResponse) => {
        this.enviando.set(false);
        this.error.set((respuesta.error as ApiError)?.message ?? MSG.errorEnvio);
      },
    });
  }

  protected cerrar(): void {
    this.dialogRef.close();
  }

  // Devuelve el primer problema que encuentra, o '' si todo está bien
  private validar(): string {
    if (!this.nombre().trim() || !this.apellido().trim() || !this.contacto().trim()) return MSG.camposObligatorios;

    const dia = this.dia();
    const hora = this.hora();
    if (!dia || !hora) return MSG.fechaIncompleta;
    if (hora < HORA_DE_APERTURA || hora > HORA_DE_CIERRE) return MSG.fueraDeHorario;

    const fechaElegida = new Date(this.armarFechaHora());
    if (fechaElegida <= new Date()) return MSG.fechaPasada;
    if (fechaElegida > this.maximo) return MSG.fechaLejana;

    return this.vehiculo && this.pagaConTarjeta() ? this.validarTarjeta() : '';
  }

  // El pago es simulado: no se envía ningún dato de la tarjeta al servidor
  private validarTarjeta(): string {
    if (!this.titularTarjeta().trim()) return MSG.tarjetaTitular;

    const digitos = this.numeroTarjeta().replace(/\s/g, '');
    if (!/^\d{13,19}$/.test(digitos)) return MSG.tarjetaNumero;

    const coincidencia = /^(\d{2})\/(\d{2})$/.exec(this.vencimientoTarjeta().trim());
    if (!coincidencia) return MSG.tarjetaVencimiento;
    const mes = Number(coincidencia[1]);
    const anio = 2000 + Number(coincidencia[2]);
    const finDeMes = new Date(anio, mes, 0, 23, 59, 59);
    if (mes < 1 || mes > 12 || finDeMes < new Date()) return MSG.tarjetaVencimiento;

    if (!/^\d{3,4}$/.test(this.codigoTarjeta().trim())) return MSG.tarjetaCodigo;
    return '';
  }

  private armarFechaHora(): string {
    const dia = this.dia() as Date;
    const anio = dia.getFullYear();
    const mes = String(dia.getMonth() + 1).padStart(2, '0');
    const numeroDeDia = String(dia.getDate()).padStart(2, '0');
    return `${anio}-${mes}-${numeroDeDia}T${this.hora()}`;
  }
}
