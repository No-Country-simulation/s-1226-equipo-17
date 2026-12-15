import Dexie, { type EntityTable } from 'dexie'

// Base local del técnico. Las pantallas del técnico leen y escriben acá, nunca directo en la API.

export type EstadoLocal = 'PENDIENTE_DE_SUBIR' | 'SINCRONIZADA' | 'CON_CONFLICTO' | 'CON_ERROR'

export interface OtLocal {
  id: string // UUID de la OT
  numero: number
  datos: unknown // OT tal como la devuelve la API (se tipa en CU-10)
  estadoLocal: EstadoLocal
  descargadaEn: string // ISO-8601
}

export type TipoAccion = 'INICIO' | 'RESPUESTAS' | 'OBSERVACIONES' | 'FOTO' | 'FINALIZACION'

export interface AccionPendiente {
  id: string // UUID generado en el celular: hace idempotente el envío
  otId: string
  tipo: TipoAccion
  payload: unknown
  creadaEn: string // ISO-8601, hora del celular
}

export class FieldFlowDb extends Dexie {
  ordenes!: EntityTable<OtLocal, 'id'>
  cola!: EntityTable<AccionPendiente, 'id'>

  constructor(nombre = 'fieldflow') {
    super(nombre)
    this.version(1).stores({
      ordenes: 'id, numero, estadoLocal',
      cola: 'id, otId, creadaEn',
    })
  }
}

export const db = new FieldFlowDb()
