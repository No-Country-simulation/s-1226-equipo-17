import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { FieldFlowDb } from '../db/db'
import { cantidadPendientes, encolar, pendientesDe } from './cola'

describe('cola de sincronización', () => {
  let base: FieldFlowDb

  beforeEach(() => {
    base = new FieldFlowDb(`test-${crypto.randomUUID()}`)
  })

  afterEach(async () => {
    await base.delete()
  })

  it('cada acción tiene un id propio para que el envío sea idempotente', async () => {
    const a = await encolar('ot-1', 'INICIO', {}, base)
    const b = await encolar('ot-1', 'RESPUESTAS', {}, base)
    expect(a.id).not.toBe(b.id)
    expect(await cantidadPendientes(base)).toBe(2)
  })

  it('devuelve las acciones de una OT en el orden en que se hicieron', async () => {
    await encolar('ot-1', 'INICIO', {}, base)
    await encolar('ot-2', 'INICIO', {}, base)
    await new Promise((r) => setTimeout(r, 2))
    await encolar('ot-1', 'RESPUESTAS', {}, base)

    const acciones = await pendientesDe('ot-1', base)
    expect(acciones.map((a) => a.tipo)).toEqual(['INICIO', 'RESPUESTAS'])
  })
})
