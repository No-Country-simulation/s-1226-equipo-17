import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { guardarSesion } from '../features/auth/sesion'
import { simularApi } from '../test/apiFalsa'
import { api, apiArchivo, ApiError } from './cliente'

// apiArchivo (CU-08): fotos, notas de voz y firma se bajan con el mismo token y los mismos errores que api().
describe('apiArchivo', () => {
  beforeEach(() => {
    localStorage.clear()
    guardarSesion({
      token: 't-1',
      expiraEn: '2999-01-01T00:00:00Z',
      usuario: { id: 'u-1', nombre: 'Luis Gómez', email: 'admin@empresa.com', rol: 'ADMIN' },
    })
  })
  afterEach(() => vi.unstubAllGlobals())

  it('manda el token y devuelve el cuerpo como blob', async () => {
    simularApi(() => ({ status: 200, cuerpo: 'foto' }))

    const blob = await apiArchivo('/api/fotos/f-1/archivo')

    expect(await blob.text()).toBe('"foto"')
    const opciones = vi.mocked(fetch).mock.calls[0][1] as RequestInit
    expect(new Headers(opciones.headers).get('Authorization')).toBe('Bearer t-1')
  })

  it('un 404 lanza el ApiError con el cuerpo del servidor, igual que api()', async () => {
    const cuerpo = { codigo: 'FOTO_NO_ENCONTRADA', mensaje: 'La foto no existe.' }
    simularApi(() => ({ status: 404, cuerpo }))

    await expect(apiArchivo('/api/fotos/f-1/archivo')).rejects.toMatchObject({ status: 404, error: cuerpo })
    await expect(api('/api/fotos/f-1/archivo')).rejects.toBeInstanceOf(ApiError)
  })

  it.each([
    [401, { codigo: 'NO_AUTENTICADO', mensaje: 'Tu sesión no es válida o venció.' }],
    [403, { codigo: 'SIN_PERMISO', mensaje: 'No tienes permiso para esta acción.' }],
  ])('un %i lanza un ApiError con el cuerpo del servidor; el pedido va a la ruta dada y sin Content-Type', async (status, cuerpo) => {
    const { pedidos } = simularApi(() => ({ status, cuerpo }))

    const error = await apiArchivo('/api/ordenes/o-1/firma/archivo').catch((e: unknown) => e)

    expect(error).toBeInstanceOf(ApiError)
    expect(error).toMatchObject({ status, error: cuerpo })
    expect(pedidos.map((p) => [p.metodo, p.url])).toEqual([['GET', '/api/ordenes/o-1/firma/archivo']])
    const opciones = vi.mocked(fetch).mock.calls[0][1] as RequestInit
    expect(new Headers(opciones.headers).has('Content-Type')).toBe(false)
  })
})
