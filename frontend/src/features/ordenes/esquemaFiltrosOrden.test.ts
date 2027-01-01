import { describe, expect, it } from 'vitest'
import { esquemaFiltrosOrden, FILTROS_VACIOS } from './esquemaFiltrosOrden'

// Reglas de los filtros del listado de OT (tabla de parámetros del issue #8).
const errores = (cambios: Partial<typeof FILTROS_VACIOS>) => {
  const r = esquemaFiltrosOrden.safeParse({ ...FILTROS_VACIOS, ...cambios })
  return r.success ? [] : r.error.issues.map((i) => [i.path.join('.'), i.message])
}

describe('esquemaFiltrosOrden (CU-08)', () => {
  it('sin filtros, o con desde igual a hasta, es válido', () => {
    expect(errores({})).toEqual([])
    expect(errores({ estado: 'FINALIZADA', tecnicoId: 't-1', desde: '2026-03-16', hasta: '2026-03-16' })).toEqual([])
  })

  it("'hasta' anterior a 'desde' da el mensaje del issue en 'hasta'", () => {
    expect(errores({ desde: '2026-03-20', hasta: '2026-03-19' })).toEqual([['hasta', "La fecha 'hasta' no puede ser anterior a 'desde'."]])
  })

  it('una fecha que no existe da el mensaje de su campo', () => {
    expect(errores({ desde: '2026-02-30' })).toEqual([['desde', "La fecha 'desde' no es válida."]])
    expect(errores({ hasta: '16/03/2026' })).toEqual([['hasta', "La fecha 'hasta' no es válida."]])
  })
})
