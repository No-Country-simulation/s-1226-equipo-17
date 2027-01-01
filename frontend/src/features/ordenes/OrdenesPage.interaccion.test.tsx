// @vitest-environment jsdom
import { QueryClientProvider } from '@tanstack/react-query'
import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { crearQueryClient } from '../../app/queryClient'
import { rutas } from '../../app/router'
import { paginar, parametros, simularApi, type Pedido } from '../../test/apiFalsa'
import { guardarSesion } from '../auth/sesion'
import type { OrdenResumen } from './ordenesApi'
import { ASIGNADA, resumen } from './ordenesDePrueba'

// Criterios de aceptación de la pantalla del listado de CU-08 (issue #8).

const TECNICOS = [
  { id: '7c9e', nombre: 'Ana Pérez', email: 'ana@empresa.com', activo: true },
  { id: 'tc-2', nombre: 'Bruno Díaz', email: 'bruno@empresa.com', activo: true },
]

const ORDENES: OrdenResumen[] = [
  resumen('o-1', 1042),
  resumen('o-2', 1041, {
    estado: 'PENDIENTE',
    fechaProgramada: '2026-03-15',
    cliente: { id: 'c-2', nombre: 'Hotel Norte' },
    sede: { id: 's-3', nombre: 'Hotel Centro' },
    equipo: { id: 'e-3', codigo: 'AC-900', nombre: 'Split recepción' },
    tecnico: null,
  }),
]

/** `GET /api/ordenes` devuelve lo que diga `alListar` (por defecto, ORDENES paginadas). */
function servidor(alListar: (p: URLSearchParams) => OrdenResumen[] = () => ORDENES) {
  return simularApi(({ metodo, url }) => {
    const p = parametros(url)
    if (metodo === 'GET' && url.startsWith('/api/ordenes?')) {
      return { status: 200, cuerpo: paginar(alListar(p), Number(p.get('pagina')), Number(p.get('tamano'))) }
    }
    if (metodo === 'GET' && url.startsWith('/api/tecnicos?')) return { status: 200, cuerpo: paginar(TECNICOS, 0, 100) }
    if (metodo === 'GET' && url === '/api/ordenes/o-1') return { status: 200, cuerpo: ASIGNADA }
    return { status: 404, cuerpo: { codigo: 'NO_ENCONTRADO', mensaje: 'No existe.' } }
  })
}

const renderizarEn = (ruta: string) => {
  const router = createMemoryRouter(rutas, { initialEntries: [ruta] })
  render(
    <QueryClientProvider client={crearQueryClient()}>
      <RouterProvider router={router} />
    </QueryClientProvider>,
  )
  return router
}

const listados = (pedidos: Pedido[]) => pedidos.filter((p) => p.url.startsWith('/api/ordenes?')).map((p) => parametros(p.url))
const ultimoListado = (pedidos: Pedido[]) => listados(pedidos).at(-1)!
const filtros = () => screen.getByRole('search', { name: 'Filtros' })

describe('Listado de OT (CU-08, pantalla)', () => {
  beforeEach(() => {
    localStorage.clear()
    guardarSesion({
      token: 't',
      expiraEn: '2999-01-01T00:00:00Z',
      usuario: { id: 'u-1', nombre: 'Luis Gómez', email: 'admin@empresa.com', rol: 'ADMIN' },
    })
  })
  afterEach(() => vi.unstubAllGlobals())

  it('muestra número, cliente, sede, equipo, técnico, fecha y estado con texto en cada fila, y el botón "Nueva OT"', async () => {
    const { pedidos } = servidor()
    renderizarEn('/admin/ordenes')

    const tabla = await screen.findByRole('table')
    const encabezados = within(tabla).getAllByRole('columnheader').map((c) => c.textContent)
    expect(encabezados).toEqual(['Número', 'Cliente', 'Sede', 'Equipo', 'Técnico', 'Fecha', 'Estado'])
    const filas = within(tabla).getAllByRole('row').slice(1)
    expect(filas.map((f) => within(f).getAllByRole('cell').map((c) => c.textContent))).toEqual([
      ['1042', 'Frigorífico Sur', 'Planta Quilmes', 'COMP-014 · Compresor de tornillo', 'Ana Pérez', '16/03/2026', 'Asignada'],
      ['1041', 'Hotel Norte', 'Hotel Centro', 'AC-900 · Split recepción', 'Sin asignar', '15/03/2026', 'Pendiente'],
    ])
    expect(screen.getByRole('link', { name: 'Nueva OT' })).toHaveAttribute('href', '/admin/ordenes/nueva')
    // Sin filtros, solo viaja la página.
    const p = ultimoListado(pedidos)
    expect([...p.keys()].sort()).toEqual(['pagina', 'tamano'])
    expect(p.get('pagina')).toBe('0')
    expect(p.get('tamano')).toBe('20')
  })

  it('el filtro de estado FINALIZADA se envía y la tabla muestra lo que responde el servidor', async () => {
    const { pedidos } = servidor((p) => (p.get('estado') ? ORDENES.map((o) => ({ ...o, estado: 'FINALIZADA' as const })).slice(0, 1) : ORDENES))
    const usuario = userEvent.setup()
    renderizarEn('/admin/ordenes')
    await screen.findByRole('table')

    await usuario.selectOptions(within(filtros()).getByLabelText('Estado'), 'Finalizada')
    await usuario.click(within(filtros()).getByRole('button', { name: 'Filtrar' }))

    await waitFor(() => expect(ultimoListado(pedidos).get('estado')).toBe('FINALIZADA'))
    await waitFor(() => expect(screen.getAllByRole('row')).toHaveLength(2))
    expect(within(screen.getAllByRole('row')[1]).getByText('Finalizada')).toBeInTheDocument()
  })

  it('varios filtros a la vez viajan juntos: estado, técnico, desde y hasta', async () => {
    const { pedidos } = servidor()
    const usuario = userEvent.setup()
    renderizarEn('/admin/ordenes')
    await screen.findByRole('table')
    await within(within(filtros()).getByLabelText('Técnico')).findByRole('option', { name: 'Ana Pérez' })

    await usuario.selectOptions(within(filtros()).getByLabelText('Estado'), 'Asignada')
    await usuario.selectOptions(within(filtros()).getByLabelText('Técnico'), 'Ana Pérez')
    await usuario.type(within(filtros()).getByLabelText('Desde'), '2026-03-01')
    await usuario.type(within(filtros()).getByLabelText('Hasta'), '2026-03-31')
    await usuario.click(within(filtros()).getByRole('button', { name: 'Filtrar' }))

    await waitFor(() => expect(ultimoListado(pedidos).get('estado')).toBe('ASIGNADA'))
    const p = ultimoListado(pedidos)
    expect(p.get('tecnicoId')).toBe('7c9e')
    expect(p.get('desde')).toBe('2026-03-01')
    expect(p.get('hasta')).toBe('2026-03-31')
    expect(p.get('pagina')).toBe('0')
  })

  it('sin coincidencias muestra "No hay OT que coincidan con los filtros." y no muestra la tabla', async () => {
    servidor(() => [])
    renderizarEn('/admin/ordenes')

    expect(await screen.findByText('No hay OT que coincidan con los filtros.')).toBeInTheDocument()
    expect(screen.queryByRole('table')).not.toBeInTheDocument()
  })

  it('"hasta" anterior a "desde" muestra el mensaje del issue bajo "Hasta" y no consulta', async () => {
    const { pedidos } = servidor()
    const usuario = userEvent.setup()
    renderizarEn('/admin/ordenes')
    await screen.findByRole('table')
    const antes = listados(pedidos).length

    await usuario.type(within(filtros()).getByLabelText('Desde'), '2026-03-20')
    await usuario.type(within(filtros()).getByLabelText('Hasta'), '2026-03-10')
    await usuario.click(within(filtros()).getByRole('button', { name: 'Filtrar' }))

    expect(await within(filtros()).findByText("La fecha 'hasta' no puede ser anterior a 'desde'.")).toBeInTheDocument()
    expect(within(filtros()).getByLabelText('Hasta')).toHaveAttribute('aria-invalid', 'true')
    expect(listados(pedidos)).toHaveLength(antes)
  })

  it('un 400 del listado muestra el mensaje del campo que viene en `campos`', async () => {
    simularApi(({ url }) => {
      if (url.startsWith('/api/tecnicos?')) return { status: 200, cuerpo: paginar(TECNICOS, 0, 100) }
      const cuerpo = { codigo: 'VALIDACION', mensaje: 'Hay campos con errores.', campos: { estado: 'El estado no es válido.' } }
      return { status: 400, cuerpo }
    })
    renderizarEn('/admin/ordenes')

    expect(await screen.findByRole('alert')).toHaveTextContent('El estado no es válido.')
    expect(screen.queryByRole('table')).not.toBeInTheDocument()
  })

  it('un clic en la fila abre el detalle de esa OT', async () => {
    servidor()
    const usuario = userEvent.setup()
    const router = renderizarEn('/admin/ordenes')

    // Cualquier celda de la fila, no solo el número.
    await usuario.click(await screen.findByText('Frigorífico Sur', { selector: 'td' }))
    await waitFor(() => expect(router.state.location.pathname).toBe('/admin/ordenes/o-1'))
    expect(await screen.findByRole('heading', { name: 'OT 1042', level: 1 })).toBeInTheDocument()
  })

  it('pagina de a 20: "Siguiente" pide la página 1', async () => {
    const muchas = Array.from({ length: 25 }, (_, i) => resumen(`o-${i + 1}`, 2000 - i))
    const { pedidos } = servidor(() => muchas)
    const usuario = userEvent.setup()
    renderizarEn('/admin/ordenes')
    await screen.findByRole('table')

    const paginacion = screen.getByRole('navigation', { name: 'Paginación' })
    expect(within(paginacion).getByText('Página 1 de 2')).toBeInTheDocument()
    await usuario.click(within(paginacion).getByRole('button', { name: 'Siguiente' }))

    await waitFor(() => expect(ultimoListado(pedidos).get('pagina')).toBe('1'))
    expect(await within(paginacion).findByText('Página 2 de 2')).toBeInTheDocument()
  })
})
