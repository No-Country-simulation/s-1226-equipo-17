import { db, type AccionPendiente, type FieldFlowDb, type TipoAccion } from '../db/db'

// Cola de acciones hechas sin conexión. El envío al servidor se implementa en CU-12.

export async function encolar(
  otId: string,
  tipo: TipoAccion,
  payload: unknown,
  base: FieldFlowDb = db,
): Promise<AccionPendiente> {
  const accion: AccionPendiente = {
    id: crypto.randomUUID(),
    otId,
    tipo,
    payload,
    creadaEn: new Date().toISOString(),
  }
  await base.cola.add(accion)
  return accion
}

// Acciones de una OT en el orden en que se hicieron.
export function pendientesDe(otId: string, base: FieldFlowDb = db): Promise<AccionPendiente[]> {
  return base.cola.where('otId').equals(otId).sortBy('creadaEn')
}

export function cantidadPendientes(base: FieldFlowDb = db): Promise<number> {
  return base.cola.count()
}
