// @vitest-environment jsdom
import { QueryClientProvider } from '@tanstack/react-query'
import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { crearQueryClient } from '../../app/queryClient'
import { rutas } from '../../app/router'
import { simularApi } from '../../test/apiFalsa'
import { guardarSesion } from '../auth/sesion'
import type { OrdenDetalle } from './ordenesApi'
import { ASIGNADA, FINALIZADA } from './ordenesDePrueba'

// Criterios de aceptación de la pantalla del detalle de CU-08 (issue #8). Las horas se muestran en Buenos Aires (UTC-3).

function servidor(orden: OrdenDetalle = FINALIZADA, statusArchivos = 200) {
  return simularApi(({ metodo, url }) => {
    if (metodo === 'GET' && url === `/api/ordenes/${orden.id}`) return { status: 200, cuerpo: orden }
    // Fotos, notas de voz y firma: el cuerpo no importa, la pantalla lo muestra desde un blob.
    if (metodo === 'GET' && url.endsWith('/archivo')) {
      return statusArchivos === 200 ? { status: 200, cuerpo: 'archivo' } : { status: statusArchivos, cuerpo: { codigo: 'FOTO_NO_ENCONTRADA', mensaje: 'La foto no existe.' } }
    }
    return { status: 404, cuerpo: { codigo: 'ORDEN_NO_ENCONTRADA', mensaje: 'La OT no existe.' } }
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

const region = (nombre: string) => screen.getByRole('region', { name: nombre })
const titulo = () => screen.findByRole('heading', { name: 'OT 1042', level: 1 })

describe('Detalle de una OT (CU-08, pantalla)', () => {
  const crearUrl = URL.createObjectURL
  const revocarUrl = URL.revokeObjectURL
  beforeEach(() => {
    localStorage.clear()
    guardarSesion({
      token: 't',
      expiraEn: '2999-01-01T00:00:00Z',
      usuario: { id: 'u-1', nombre: 'Luis Gómez', email: 'admin@empresa.com', rol: 'ADMIN' },
    })
    let n = 0
    URL.createObjectURL = vi.fn(() => `blob:archivo-${++n}`)
    URL.revokeObjectURL = vi.fn()
  })
  afterEach(() => {
    URL.createObjectURL = crearUrl
    URL.revokeObjectURL = revocarUrl
    vi.unstubAllGlobals()
    vi.restoreAllMocks()
  })

  it('una OT finalizada muestra datos generales, cliente y sede, equipo con sus datos, técnico y quién la creó', async () => {
    servidor()
    renderizarEn('/admin/ordenes/e8c3')

    await titulo()
    const generales = region('Datos generales')
    expect(within(generales).getByText('Finalizada')).toBeInTheDocument()
    expect(within(generales).getByText('16/03/2026')).toBeInTheDocument()
    expect(within(generales).getByText('Mantenimiento de compresor')).toBeInTheDocument()
    expect(within(generales).getByText('Llevar filtro de aire de repuesto.')).toBeInTheDocument()
    expect(within(generales).getByText('Luis Gómez')).toBeInTheDocument()

    const clienteSede = region('Cliente y sede')
    for (const texto of ['Frigorífico Sur', 'Planta Quilmes', 'Av. Calchaquí 1200, Quilmes', 'Marcos Díaz · +54 11 4444-1111']) {
      expect(within(clienteSede).getByText(texto)).toBeInTheDocument()
    }

    const equipo = region('Equipo')
    for (const texto of ['COMP-014', 'Compresor de tornillo', 'Atlas', 'GA-30', 'AI123456', 'Maquinaria pesada', '4520.5 h']) {
      expect(within(equipo).getByText(texto)).toBeInTheDocument()
    }
    expect(within(equipo).getByText('Horómetro')).toBeInTheDocument()

    expect(within(region('Técnico')).getByText('Ana Pérez')).toBeInTheDocument()
  })

  it('un dato de la categoría con el mismo nombre que un dato fijo ("Modelo") muestra las dos filas, sin claves repetidas', async () => {
    const errorConsola = vi.spyOn(console, 'error')
    const atributo = { atributoId: 'aa02', nombre: 'Modelo', tipoDato: 'TEXTO' as const, unidad: null, valor: 'Serie 2024' }
    servidor({ ...FINALIZADA, equipo: { ...FINALIZADA.equipo, atributos: [...FINALIZADA.equipo.atributos, atributo] } })
    renderizarEn('/admin/ordenes/e8c3')
    await titulo()

    const equipo = region('Equipo')
    expect(within(equipo).getAllByText('Modelo')).toHaveLength(2)
    expect(within(equipo).getByText('GA-30')).toBeInTheDocument()
    expect(within(equipo).getByText('Serie 2024')).toBeInTheDocument()
    const avisosDeClave = errorConsola.mock.calls.filter((args) => args.some((a) => String(a).includes('same key')))
    expect(avisosDeClave).toEqual([])
  })

  it('la línea de tiempo muestra cada hecho con su hora, de más antiguo a más reciente', async () => {
    servidor()
    renderizarEn('/admin/ordenes/e8c3')
    await titulo()

    const hechos = within(region('Recorrido de la OT')).getAllByRole('listitem').map((li) => li.textContent)
    expect(hechos).toEqual([
      '14/03/2026 12:30OT creada · Luis Gómez',
      '14/03/2026 12:30Asignada · Luis Gómez',
      '16/03/2026 10:05En ejecución · Ana Pérez',
      '16/03/2026 10:20¿El filtro de aire está limpio?: Sí',
      '16/03/2026 10:22Presión de descarga: 45 psi',
      '16/03/2026 10:24Número de serie del filtro instalado: FA-2231',
      '16/03/2026 11:18Conformidad: Marcos Díaz',
      '16/03/2026 11:20Finalizada · Ana Pérez',
    ])
    expect(within(region('Recorrido de la OT')).getAllByRole('listitem')[0].querySelector('time')).toHaveAttribute(
      'dateTime',
      '2026-03-14T15:30:00Z',
    )
  })

  it('muestra checklist con respuestas, fotos que se amplían, observaciones con su nota de voz y la firma junto al nombre', async () => {
    servidor()
    const usuario = userEvent.setup()
    renderizarEn('/admin/ordenes/e8c3')
    await titulo()

    const checklist = within(region('Checklist')).getAllByRole('listitem').map((li) => li.textContent)
    expect(checklist).toEqual([
      '1. ¿El filtro de aire está limpio?Sí',
      '2. Presión de descarga45 psi',
      '3. Número de serie del filtro instalado (opcional)FA-2231',
    ])

    const antes = region('Fotos de antes')
    expect(within(region('Fotos de después')).getByText('Sin fotos.')).toBeInTheDocument()
    await usuario.click(await within(antes).findByRole('button', { name: 'Ampliar foto de antes 1' }))
    const ampliada = screen.getByRole('dialog', { name: 'Foto de antes 1' })
    expect(within(ampliada).getByRole('img')).toHaveAttribute('src', expect.stringMatching(/^blob:/))
    await usuario.click(within(ampliada).getByRole('button', { name: 'Cerrar' }))
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()

    const observaciones = region('Observaciones')
    expect(within(observaciones).getByText(/Requiere repuesto/)).toHaveTextContent('Requiere repuesto Rodamiento con ruido.')
    await waitFor(() =>
      expect(within(observaciones).getByLabelText('Nota de voz del ítem 1 (32 s)')).toHaveAttribute('src', expect.stringMatching(/^blob:/)),
    )

    const conformidad = region('Conformidad')
    expect(within(conformidad).getByText('Marcos Díaz')).toBeInTheDocument()
    expect(await within(conformidad).findByRole('img', { name: 'Firma de Marcos Díaz' })).toBeInTheDocument()
  })

  it('al salir del detalle libera cada blob que creó (foto, nota de voz y firma)', async () => {
    servidor()
    const usuario = userEvent.setup()
    renderizarEn('/admin/ordenes/e8c3')
    await titulo()
    // Los tres archivos cargados: foto, nota de voz y firma.
    await waitFor(() => expect(URL.createObjectURL).toHaveBeenCalledTimes(3))
    await within(region('Conformidad')).findByRole('img', { name: 'Firma de Marcos Díaz' })
    expect(URL.revokeObjectURL).not.toHaveBeenCalled()

    await usuario.click(screen.getByRole('link', { name: 'Volver a Órdenes' }))

    const creadas = vi.mocked(URL.createObjectURL).mock.results.map((r) => r.value as string)
    await waitFor(() => expect(URL.revokeObjectURL).toHaveBeenCalledTimes(3))
    const liberadas = vi.mocked(URL.revokeObjectURL).mock.calls.map(([url]) => url)
    expect([...liberadas].sort()).toEqual([...creadas].sort())
  })

  it('un archivo que responde 404 muestra "No se pudo cargar el archivo." y el resto del detalle se ve igual', async () => {
    servidor(FINALIZADA, 404)
    renderizarEn('/admin/ordenes/e8c3')
    await titulo()

    await waitFor(() => expect(screen.getAllByText('No se pudo cargar el archivo.')).toHaveLength(3))
    expect(within(region('Fotos de antes')).getByText('No se pudo cargar el archivo.')).toBeInTheDocument()
    expect(within(region('Observaciones')).getByText('No se pudo cargar el archivo.')).toBeInTheDocument()
    expect(within(region('Conformidad')).getByText('No se pudo cargar el archivo.')).toBeInTheDocument()
    expect(within(region('Conformidad')).getByText('Marcos Díaz')).toBeInTheDocument()
    expect(within(region('Observaciones')).getByText(/Requiere repuesto/)).toBeInTheDocument()
    expect(within(region('Checklist')).getAllByRole('listitem')).toHaveLength(3)
    expect(within(region('Recorrido de la OT')).getAllByRole('listitem')).toHaveLength(8)
    expect(URL.createObjectURL).not.toHaveBeenCalled()
  })

  it('una conformidad sin firma muestra solo el nombre', async () => {
    servidor({ ...FINALIZADA, conformidad: { ...FINALIZADA.conformidad!, firmaUrl: null } })
    renderizarEn('/admin/ordenes/e8c3')
    await titulo()

    const conformidad = region('Conformidad')
    expect(within(conformidad).getByText('Marcos Díaz')).toBeInTheDocument()
    expect(within(conformidad).queryByRole('img')).not.toBeInTheDocument()
  })

  it('una OT asignada sin ejecutar muestra los datos generales y "Todavía no hay evidencia."', async () => {
    const { pedidos } = servidor(ASIGNADA)
    renderizarEn('/admin/ordenes/o-1')

    expect(await titulo()).toBeInTheDocument()
    expect(within(region('Datos generales')).getByText('Asignada')).toBeInTheDocument()
    expect(screen.getByText('Todavía no hay evidencia.')).toBeInTheDocument()
    for (const seccion of ['Fotos de antes', 'Fotos de después', 'Observaciones', 'Conformidad']) {
      expect(screen.queryByRole('region', { name: seccion })).not.toBeInTheDocument()
    }
    // El checklist muestra qué hay que revisar, sin respuestas.
    expect(within(region('Checklist')).getAllByText('Sin respuesta')).toHaveLength(3)
    expect(within(region('Historial del equipo')).getByText('El equipo no tiene otras OT finalizadas.')).toBeInTheDocument()
    expect(pedidos.some((p) => p.url.endsWith('/archivo'))).toBe(false)
  })

  it('el historial del equipo muestra sus OT finalizadas y "Ver historial completo" lleva a la pantalla del equipo', async () => {
    servidor()
    const usuario = userEvent.setup()
    const router = renderizarEn('/admin/ordenes/e8c3')
    await titulo()

    const historial = region('Historial del equipo')
    expect(within(historial).getByRole('listitem')).toHaveTextContent(
      'OT 998 · Mantenimiento de compresor · Finalizada el 10/12/2025 13:00Cambio de filtro de aceite.',
    )
    expect(within(historial).getByRole('link', { name: 'OT 998' })).toHaveAttribute('href', '/admin/ordenes/c771')

    await usuario.click(within(historial).getByRole('link', { name: 'Ver historial completo' }))
    expect(router.state.location.pathname).toBe('/admin/equipos/b52e/historial')
  })

  it('una OT que no existe muestra "La OT no existe."', async () => {
    servidor()
    renderizarEn('/admin/ordenes/no-existe')

    expect(await screen.findByRole('alert')).toHaveTextContent('La OT no existe.')
    expect(screen.getByRole('link', { name: 'Volver a Órdenes' })).toHaveAttribute('href', '/admin/ordenes')
  })
})
