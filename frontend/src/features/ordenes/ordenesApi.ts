import { api } from '../../api/cliente'
import type { PaginaResponse } from '../../api/paginacion'

export type EstadoOrden = 'PENDIENTE' | 'ASIGNADA' | 'EN_EJECUCION' | 'FINALIZADA'

/** Cuerpo de `POST /api/ordenes` (CU-06). Sin `tecnicoId`, la OT queda `PENDIENTE` ("Dejar sin asignar"). */
export interface CrearOrdenRequest {
  equipoId: string
  tipoServicioId: string
  fechaProgramada: string
  instrucciones: string | null
  tecnicoId?: string
}

/** Lo que usa Crear OT de la respuesta `201` (issue #6): con el id abre el detalle (CU-08). */
export interface OrdenCreada {
  id: string
  numero: number
  estado: EstadoOrden
  version: number
}

interface Referencia {
  id: string
  nombre: string
}

/** Una fila de `GET /api/ordenes` (issue #8). */
export interface OrdenResumen {
  id: string
  numero: number
  estado: EstadoOrden
  fechaProgramada: string
  cliente: Referencia
  sede: Referencia
  equipo: { id: string; codigo: string; nombre: string }
  tipoServicio: Referencia
  tecnico: Referencia | null
}

/** Filtros del listado (issue #8). Los vacíos no se envían. */
export interface FiltroOrdenes {
  estado?: EstadoOrden | ''
  tecnicoId?: string
  desde?: string
  hasta?: string
  pagina?: number
  tamano?: number
}

export interface AtributoEquipoOrden {
  atributoId: string
  nombre: string
  tipoDato: 'TEXTO' | 'NUMERO' | 'FECHA' | 'LISTA'
  unidad: string | null
  valor: string | number | null
}

export interface ItemChecklistOrden {
  id: string
  posicion: number
  texto: string
  tipoRespuesta: 'SI_NO' | 'OPCION' | 'NUMERO' | 'TEXTO'
  opciones: string[] | null
  unidad: string | null
  obligatorio: boolean
  valorSiNo: boolean | null
  valorOpcion: string | null
  valorNumero: number | null
  valorTexto: string | null
  respondidoEn: string | null
}

export interface FotoOrden {
  id: string
  momento: 'ANTES' | 'DESPUES'
  url: string
  capturadaEn: string
  subidaEn: string
}

export interface NotaVozOrden {
  id: string
  itemId: string | null
  duracionSegundos: number
  url: string
  grabadaEn: string
  subidaEn: string
}

export interface ConformidadOrden {
  nombre: string | null
  motivoAusencia: string | null
  conformidadEn: string
  firmaUrl: string | null
}

export interface EventoOrden {
  estadoAnterior: EstadoOrden | null
  estadoNuevo: EstadoOrden
  usuario: Referencia
  ocurridoEn: string
}

export interface HistorialEquipoOrden {
  id: string
  numero: number
  tipoServicio: string
  finalizadaEn: string
  observaciones: string | null
}

/** `GET /api/ordenes/{ordenId}` (issue #8). */
export interface OrdenDetalle {
  id: string
  numero: number
  estado: EstadoOrden
  fechaProgramada: string
  instrucciones: string | null
  creadaEn: string
  iniciadaEn: string | null
  finalizadaEn: string | null
  fotosAntesMinimas: number
  fotosDespuesMinimas: number
  version: number
  confirmacionEquipo: 'QR' | 'MANUAL' | null
  cliente: Referencia
  sede: Referencia & { direccion: string; contactoNombre: string | null; contactoTelefono: string | null }
  equipo: {
    id: string
    codigo: string
    nombre: string
    marca: string | null
    modelo: string | null
    numeroSerie: string | null
    categoria: Referencia
    atributos: AtributoEquipoOrden[]
  }
  tipoServicio: Referencia
  tecnico: Referencia | null
  creadaPor: Referencia
  checklist: ItemChecklistOrden[]
  fotos: FotoOrden[]
  notasVoz: NotaVozOrden[]
  observaciones: string | null
  conformidad: ConformidadOrden | null
  eventos: EventoOrden[]
  historialEquipo: HistorialEquipoOrden[]
}

const RUTA = '/api/ordenes'

export function crearOrden(datos: CrearOrdenRequest) {
  return api<OrdenCreada>(RUTA, { method: 'POST', body: JSON.stringify(datos) })
}

export function listarOrdenes({ pagina = 0, tamano = 20, ...filtros }: FiltroOrdenes = {}) {
  const parametros = new URLSearchParams()
  for (const [clave, valor] of Object.entries(filtros)) if (valor) parametros.set(clave, valor)
  parametros.set('pagina', String(pagina))
  parametros.set('tamano', String(tamano))
  return api<PaginaResponse<OrdenResumen>>(`${RUTA}?${parametros}`)
}

export function obtenerOrden(id: string) {
  return api<OrdenDetalle>(`${RUTA}/${encodeURIComponent(id)}`)
}
