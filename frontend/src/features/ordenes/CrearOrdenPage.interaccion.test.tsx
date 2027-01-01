// @vitest-environment jsdom
import { QueryClientProvider } from '@tanstack/react-query'
import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { crearQueryClient } from '../../app/queryClient'
import { rutas } from '../../app/router'
import { paginar, parametros, simularApi, type Pedido, type RespuestaFalsa } from '../../test/apiFalsa'
import { guardarSesion } from '../auth/sesion'
import { ASIGNADA } from './ordenesDePrueba'

// Criterios de aceptación de la pantalla de CU-06 (issue #6). "Hoy" es el 15/03/2026 en Buenos Aires.
const AHORA = new Date('2026-03-15T15:00:00Z')
const HOY = '2026-03-15'
const AYER = '2026-03-14'

const CLIENTES = [
  { id: 'c-1', nombre: 'Frigorífico Sur', email: null, telefono: null, activo: true },
  { id: 'c-2', nombre: 'Hotel Norte', email: null, telefono: null, activo: true },
]
const sede = (id: string, clienteId: string, nombre: string) => ({
  id,
  clienteId,
  nombre,
  direccion: 'Calle 1',
  contactoNombre: null,
  contactoTelefono: null,
  activo: true,
})
const SEDES = [sede('s-1', 'c-1', 'Planta Quilmes'), sede('s-2', 'c-1', 'Depósito Avellaneda'), sede('s-3', 'c-2', 'Hotel Centro')]
const MAQUINARIA = { id: 'cat-maq', nombre: 'Maquinaria pesada' }
const CLIMA = { id: 'cat-clima', nombre: 'Climatización' }
const equipo = (id: string, sedeId: string, codigo: string, nombre: string, categoria: typeof MAQUINARIA) => ({
  id,
  sedeId,
  codigo,
  nombre,
  marca: null,
  modelo: null,
  numeroSerie: null,
  categoria,
  atributos: [],
  activo: true,
})
const EQUIPOS = [
  equipo('e-1', 's-1', 'COMP-014', 'Compresor de tornillo', MAQUINARIA),
  equipo('e-2', 's-1', 'AC-001', 'Split oficina', CLIMA),
  equipo('e-3', 's-3', 'AC-900', 'Split recepción', CLIMA),
]
const tipo = (id: string, nombre: string, categoria: typeof MAQUINARIA, cantidadItems: number) => ({
  id,
  nombre,
  categoria,
  fotosAntesMinimas: 1,
  fotosDespuesMinimas: 2,
  cantidadItems,
  activo: true,
})
const TIPOS = [
  tipo('t-1', 'Mantenimiento de compresor', MAQUINARIA, 3),
  tipo('t-2', 'Reparación correctiva', MAQUINARIA, 1),
  tipo('t-3', 'Limpieza de split', CLIMA, 2),
]
const TECNICOS = [
  { id: 'tc-1', nombre: 'Ana Pérez', email: 'ana@empresa.com', activo: true },
  { id: 'tc-2', nombre: 'Bruno Díaz', email: 'bruno@empresa.com', activo: true },
]

const creada = (cuerpo: Record<string, unknown>) => ({
  id: 'o-1',
  numero: 1042,
  estado: cuerpo.tecnicoId ? 'ASIGNADA' : 'PENDIENTE',
  fechaProgramada: cuerpo.fechaProgramada,
  version: 0,
})

/** Servidor simulado con los datos que consulta el formulario y `POST /api/ordenes` (por defecto, 201). */
function servidor(alCrear?: (pedido: Pedido) => RespuestaFalsa | Promise<RespuestaFalsa>) {
  return simularApi((pedido) => {
    const { metodo, url } = pedido
    const p = parametros(url)
    const pagina = (lista: unknown[]) => ({ status: 200, cuerpo: paginar(lista, Number(p.get('pagina')), Number(p.get('tamano'))) })
    if (metodo === 'GET' && url.startsWith('/api/clientes?')) return pagina(CLIENTES)
    const sedes = /^\/api\/clientes\/([^/?]+)\/sedes\?/.exec(url)
    if (metodo === 'GET' && sedes) return pagina(SEDES.filter((s) => s.clienteId === sedes[1]))
    const equipos = /^\/api\/sedes\/([^/?]+)\/equipos\?/.exec(url)
    if (metodo === 'GET' && equipos) return pagina(EQUIPOS.filter((e) => e.sedeId === equipos[1]))
    if (metodo === 'GET' && url.startsWith('/api/tipos-servicio?')) {
      return pagina(TIPOS.filter((t) => !p.get('categoriaId') || t.categoria.id === p.get('categoriaId')))
    }
    if (metodo === 'GET' && url.startsWith('/api/tecnicos?')) return pagina(TECNICOS)
    // El listado de Órdenes y el detalle de la OT creada (CU-08).
    if (metodo === 'GET' && url.startsWith('/api/ordenes?')) return pagina([])
    if (metodo === 'GET' && url === '/api/ordenes/o-1') return { status: 200, cuerpo: ASIGNADA }
    if (metodo === 'POST' && url === '/api/ordenes') {
      return alCrear ? alCrear(pedido) : { status: 201, cuerpo: creada(pedido.cuerpo as Record<string, unknown>) }
    }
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

const seccion = (nombre: string) => screen.getByRole('region', { name: nombre })
const seccion1 = () => seccion('1. Dónde')
const seccion2 = () => seccion('2. Qué hay que hacer')
const seccion3 = () => seccion('3. Quién va')
const posts = (pedidos: Pedido[]) => pedidos.filter((p) => p.metodo === 'POST')

type Usuario = ReturnType<typeof userEvent.setup>

async function elegir(usuario: Usuario, region: HTMLElement, etiqueta: string, opcion: string) {
  const select = within(region).getByLabelText(etiqueta)
  await within(select).findByRole('option', { name: opcion })
  await usuario.selectOptions(select, opcion)
}

/** Sección 1 completa con el compresor de Planta Quilmes (Frigorífico Sur) y "Continuar". */
async function completarDonde(usuario: Usuario, codigoEquipo = 'COMP-014 · Compresor de tornillo') {
  await elegir(usuario, seccion1(), 'Cliente', 'Frigorífico Sur')
  await elegir(usuario, seccion1(), 'Sede', 'Planta Quilmes')
  await elegir(usuario, seccion1(), 'Equipo', codigoEquipo)
  await usuario.click(within(seccion1()).getByRole('button', { name: 'Continuar' }))
}

async function escribirFecha(usuario: Usuario, fecha: string) {
  const campo = within(seccion2()).getByLabelText('Fecha programada')
  await usuario.clear(campo)
  if (fecha) await usuario.type(campo, fecha)
}

/** Sección 2 completa con el mantenimiento de compresor para hoy y "Continuar". */
async function completarQue(usuario: Usuario, { fecha = HOY, instrucciones = '' } = {}) {
  await elegir(usuario, seccion2(), 'Tipo de servicio', 'Mantenimiento de compresor (3 ítems; fotos mínimas: 1 antes, 2 después)')
  await escribirFecha(usuario, fecha)
  if (instrucciones) await usuario.type(within(seccion2()).getByLabelText('Instrucciones'), instrucciones)
  await usuario.click(within(seccion2()).getByRole('button', { name: 'Continuar' }))
}

describe('Crear OT (CU-06, pantalla)', () => {
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] })
    vi.setSystemTime(AHORA)
    localStorage.clear()
    guardarSesion({
      token: 't',
      expiraEn: '2999-01-01T00:00:00Z',
      usuario: { id: 'u-1', nombre: 'Luis Gómez', email: 'admin@empresa.com', rol: 'ADMIN' },
    })
  })
  afterEach(() => {
    vi.useRealTimers()
    vi.unstubAllGlobals()
    vi.restoreAllMocks()
  })

  it('"Nueva OT" en Órdenes abre el formulario de una pantalla con las tres secciones numeradas', async () => {
    servidor()
    const usuario = userEvent.setup()
    const router = renderizarEn('/admin/ordenes')

    await usuario.click(await screen.findByRole('link', { name: 'Nueva OT' }))

    expect(router.state.location.pathname).toBe('/admin/ordenes/nueva')
    expect(await screen.findByRole('heading', { name: 'Nueva OT', level: 1 })).toBeInTheDocument()
    expect(seccion1()).toBeInTheDocument()
    expect(seccion2()).toBeInTheDocument()
    expect(seccion3()).toBeInTheDocument()
    // Una sección queda deshabilitada hasta completar la anterior.
    expect(within(seccion2()).getByLabelText('Tipo de servicio')).toBeDisabled()
    expect(within(seccion3()).getByRole('button', { name: 'Dejar sin asignar' })).toBeDisabled()
    expect(within(seccion3()).getByRole('button', { name: 'Elegir técnico' })).toBeDisabled()
  })

  it('sin equipo elegido, "Continuar" no avanza, no se envía nada y muestra "Elige un equipo."', async () => {
    const { pedidos } = servidor()
    const usuario = userEvent.setup()
    renderizarEn('/admin/ordenes/nueva')

    await elegir(usuario, seccion1(), 'Cliente', 'Frigorífico Sur')
    await usuario.click(within(seccion1()).getByRole('button', { name: 'Continuar' }))

    expect(within(seccion1()).getByText('Elige un equipo.')).toBeInTheDocument()
    expect(within(seccion1()).getByLabelText('Equipo')).toHaveAttribute('aria-invalid', 'true')
    expect(within(seccion2()).getByLabelText('Tipo de servicio')).toBeDisabled()
    expect(posts(pedidos)).toHaveLength(0)
  })

  it('al elegir un cliente solo se ven sus sedes, y al elegir una sede solo sus equipos', async () => {
    const { pedidos } = servidor()
    const usuario = userEvent.setup()
    renderizarEn('/admin/ordenes/nueva')

    // Antes de elegir el cliente, la sede no se puede elegir; antes de la sede, el equipo tampoco.
    expect(within(seccion1()).getByLabelText('Sede')).toBeDisabled()
    expect(within(seccion1()).getByLabelText('Equipo')).toBeDisabled()

    await elegir(usuario, seccion1(), 'Cliente', 'Frigorífico Sur')
    const sedes = within(within(seccion1()).getByLabelText('Sede')).getAllByRole('option').map((o) => o.textContent)
    expect(sedes).toEqual(['Elige una sede', 'Planta Quilmes', 'Depósito Avellaneda'])
    expect(pedidos.some((p) => p.url.startsWith('/api/clientes/c-1/sedes?') && parametros(p.url).get('activo') === 'true')).toBe(true)

    await elegir(usuario, seccion1(), 'Sede', 'Planta Quilmes')
    const equipos = within(within(seccion1()).getByLabelText('Equipo')).getAllByRole('option').map((o) => o.textContent)
    expect(equipos).toEqual(['Elige un equipo', 'COMP-014 · Compresor de tornillo', 'AC-001 · Split oficina'])
    expect(pedidos.some((p) => p.url.startsWith('/api/sedes/s-1/equipos?') && parametros(p.url).get('activo') === 'true')).toBe(true)
  })

  it('al cambiar el cliente después de elegir equipo, la sede, el equipo y el tipo de servicio quedan vacíos', async () => {
    servidor()
    const usuario = userEvent.setup()
    renderizarEn('/admin/ordenes/nueva')
    await completarDonde(usuario)
    await completarQue(usuario)

    await usuario.click(within(seccion1()).getByRole('button', { name: 'Cambiar' }))
    await elegir(usuario, seccion1(), 'Cliente', 'Hotel Norte')

    expect(within(seccion1()).getByLabelText('Sede')).toHaveValue('')
    expect(within(seccion1()).getByLabelText('Equipo')).toHaveValue('')
    expect(within(seccion1()).getByLabelText('Equipo')).toBeDisabled()
    // La sección 2 vuelve a quedar deshabilitada, sin tipo, pero con la fecha cargada.
    expect(within(seccion2()).getByLabelText('Tipo de servicio')).toBeDisabled()
    expect(within(seccion2()).getByLabelText('Tipo de servicio')).toHaveValue('')
    expect(within(seccion2()).getByLabelText('Fecha programada')).toHaveValue(HOY)
  })

  it('al cambiar la sede se borran el equipo y el tipo de servicio', async () => {
    servidor()
    const usuario = userEvent.setup()
    renderizarEn('/admin/ordenes/nueva')
    await completarDonde(usuario)
    await completarQue(usuario)

    await usuario.click(within(seccion1()).getByRole('button', { name: 'Cambiar' }))
    await elegir(usuario, seccion1(), 'Sede', 'Depósito Avellaneda')

    expect(within(seccion1()).getByLabelText('Equipo')).toHaveValue('')
    expect(within(seccion2()).getByLabelText('Tipo de servicio')).toHaveValue('')
  })

  it('el tipo de servicio solo ofrece los de la categoría del equipo, y se borra al cambiar de equipo', async () => {
    const { pedidos } = servidor()
    const usuario = userEvent.setup()
    renderizarEn('/admin/ordenes/nueva')
    await completarDonde(usuario)

    const select = within(seccion2()).getByLabelText('Tipo de servicio')
    await within(select).findByRole('option', { name: /Mantenimiento de compresor/ })
    expect(within(select).getAllByRole('option').map((o) => o.textContent)).toEqual([
      'Elige un tipo de servicio',
      'Mantenimiento de compresor (3 ítems; fotos mínimas: 1 antes, 2 después)',
      'Reparación correctiva (1 ítem; fotos mínimas: 1 antes, 2 después)',
    ])
    const pedidoTipos = pedidos.find((p) => p.url.startsWith('/api/tipos-servicio?'))!
    expect(parametros(pedidoTipos.url).get('categoriaId')).toBe('cat-maq')
    expect(parametros(pedidoTipos.url).get('activo')).toBe('true')

    await completarQue(usuario)
    await usuario.click(within(seccion1()).getByRole('button', { name: 'Cambiar' }))
    await elegir(usuario, seccion1(), 'Equipo', 'AC-001 · Split oficina')

    const otro = within(seccion2()).getByLabelText('Tipo de servicio')
    expect(otro).toHaveValue('')
    await within(otro).findByRole('option', { name: /Limpieza de split/ })
    expect(within(otro).queryByRole('option', { name: /Mantenimiento de compresor/ })).not.toBeInTheDocument()
  })

  it('la sección 2 pide tipo y fecha con los mensajes del issue, y no acepta una fecha de ayer', async () => {
    const { pedidos } = servidor()
    const usuario = userEvent.setup()
    renderizarEn('/admin/ordenes/nueva')
    await completarDonde(usuario)

    await usuario.click(within(seccion2()).getByRole('button', { name: 'Continuar' }))
    expect(within(seccion2()).getByText('Elige un tipo de servicio.')).toBeInTheDocument()
    expect(within(seccion2()).getByText('La fecha es obligatoria.')).toBeInTheDocument()

    await escribirFecha(usuario, AYER)
    await usuario.click(within(seccion2()).getByRole('button', { name: 'Continuar' }))
    expect(within(seccion2()).getByText('La fecha no puede ser anterior a hoy.')).toBeInTheDocument()
    expect(within(seccion3()).getByRole('button', { name: 'Dejar sin asignar' })).toBeDisabled()
    expect(posts(pedidos)).toHaveLength(0)
  })

  it('instrucciones de 2001 caracteres no dejan continuar; 2000 sí', async () => {
    const { pedidos } = servidor()
    const usuario = userEvent.setup()
    renderizarEn('/admin/ordenes/nueva')
    await completarDonde(usuario)
    await elegir(usuario, seccion2(), 'Tipo de servicio', 'Mantenimiento de compresor (3 ítems; fotos mínimas: 1 antes, 2 después)')
    await escribirFecha(usuario, HOY)
    const instrucciones = within(seccion2()).getByLabelText('Instrucciones')
    await usuario.click(instrucciones)
    await usuario.paste('a'.repeat(2001))

    await usuario.click(within(seccion2()).getByRole('button', { name: 'Continuar' }))
    expect(within(seccion2()).getByText('Las instrucciones no pueden superar 2000 caracteres.')).toBeInTheDocument()

    await usuario.type(instrucciones, '{Backspace}')
    await usuario.click(within(seccion2()).getByRole('button', { name: 'Continuar' }))
    expect(within(seccion3()).getByRole('button', { name: 'Dejar sin asignar' })).toBeEnabled()
    expect(posts(pedidos)).toHaveLength(0)
  })

  it('una sección completa se resume en una línea con "Cambiar"; al cambiarla no se pierde lo de las demás', async () => {
    servidor()
    const usuario = userEvent.setup()
    renderizarEn('/admin/ordenes/nueva')
    await completarDonde(usuario)
    await completarQue(usuario, { instrucciones: 'Llevar filtro.' })

    expect(within(seccion1()).getByText('Frigorífico Sur · Planta Quilmes · COMP-014 · Compresor de tornillo')).toBeInTheDocument()
    expect(within(seccion1()).queryByLabelText('Cliente')).not.toBeInTheDocument()
    expect(within(seccion2()).getByText(`Mantenimiento de compresor · ${HOY} · Con instrucciones`)).toBeInTheDocument()

    // Cambiar la fecha (sección 2) no toca la sección 1 ni las instrucciones.
    await usuario.click(within(seccion2()).getByRole('button', { name: 'Cambiar' }))
    expect(within(seccion2()).getByLabelText('Instrucciones')).toHaveValue('Llevar filtro.')
    await escribirFecha(usuario, '2026-03-20')
    await usuario.click(within(seccion2()).getByRole('button', { name: 'Continuar' }))
    expect(within(seccion2()).getByText('Mantenimiento de compresor · 2026-03-20 · Con instrucciones')).toBeInTheDocument()
    expect(within(seccion1()).getByText('Frigorífico Sur · Planta Quilmes · COMP-014 · Compresor de tornillo')).toBeInTheDocument()
  })

  it('"Dejar sin asignar" crea la OT sin tecnicoId, muestra "OT {numero} creada." y abre su detalle', async () => {
    const { pedidos } = servidor()
    const usuario = userEvent.setup()
    const router = renderizarEn('/admin/ordenes/nueva')
    await completarDonde(usuario)
    await completarQue(usuario, { instrucciones: 'Llevar filtro.' })

    await usuario.click(within(seccion3()).getByRole('button', { name: 'Dejar sin asignar' }))

    expect(await screen.findByRole('status')).toHaveTextContent('OT 1042 creada.')
    expect(router.state.location.pathname).toBe('/admin/ordenes/o-1')
    expect(await screen.findByRole('heading', { name: 'OT 1042', level: 1 })).toBeInTheDocument()
    expect(posts(pedidos)).toHaveLength(1)
    expect(posts(pedidos)[0].cuerpo).toEqual({
      equipoId: 'e-1',
      tipoServicioId: 't-1',
      fechaProgramada: HOY,
      instrucciones: 'Llevar filtro.',
    })
  })

  it('"Elegir técnico" abre la lista de técnicos activos y al elegir uno crea la OT con ese técnico', async () => {
    const { pedidos } = servidor()
    const usuario = userEvent.setup()
    renderizarEn('/admin/ordenes/nueva')
    await completarDonde(usuario)
    await completarQue(usuario)

    await usuario.click(within(seccion3()).getByRole('button', { name: 'Elegir técnico' }))
    const lista = await within(seccion3()).findByRole('list', { name: 'Técnicos activos' })
    await within(lista).findByRole('button', { name: /Ana Pérez/ })
    const pedidoTecnicos = pedidos.find((p) => p.url.startsWith('/api/tecnicos?'))!
    expect(parametros(pedidoTecnicos.url).get('activo')).toBe('true')

    await usuario.click(within(lista).getByRole('button', { name: /Ana Pérez/ }))

    expect(await screen.findByRole('status')).toHaveTextContent('OT 1042 creada.')
    expect(posts(pedidos)).toHaveLength(1)
    expect(posts(pedidos)[0].cuerpo).toMatchObject({ equipoId: 'e-1', tecnicoId: 'tc-1' })
  })

  it('pulsar "Dejar sin asignar" dos veces seguidas crea una sola OT: los botones quedan deshabilitados mientras espera', async () => {
    let responder!: (r: RespuestaFalsa) => void
    const { pedidos } = servidor((pedido) => new Promise((resolver) => {
      responder = () => resolver({ status: 201, cuerpo: creada(pedido.cuerpo as Record<string, unknown>) })
    }))
    const usuario = userEvent.setup()
    renderizarEn('/admin/ordenes/nueva')
    await completarDonde(usuario)
    await completarQue(usuario)

    const boton = within(seccion3()).getByRole('button', { name: 'Dejar sin asignar' })
    await usuario.dblClick(boton)
    await usuario.click(boton)

    await waitFor(() => expect(posts(pedidos)).toHaveLength(1))
    expect(within(seccion3()).getByRole('button', { name: 'Dejar sin asignar' })).toBeDisabled()
    expect(within(seccion3()).getByRole('button', { name: 'Elegir técnico' })).toBeDisabled()
    responder({ status: 201 })

    expect(await screen.findByRole('status')).toHaveTextContent('OT 1042 creada.')
    expect(posts(pedidos)).toHaveLength(1)
  })

  it('un 409 del tipo de servicio muestra su mensaje sobre la sección 2 y no sale del formulario', async () => {
    const mensaje = 'El tipo de servicio no corresponde a la categoría del equipo.'
    servidor(() => ({ status: 409, cuerpo: { codigo: 'TIPO_SERVICIO_NO_APLICA', mensaje } }))
    const usuario = userEvent.setup()
    const router = renderizarEn('/admin/ordenes/nueva')
    await completarDonde(usuario)
    await completarQue(usuario)

    await usuario.click(within(seccion3()).getByRole('button', { name: 'Dejar sin asignar' }))

    expect(await within(seccion2()).findByRole('alert')).toHaveTextContent(mensaje)
    expect(router.state.location.pathname).toBe('/admin/ordenes/nueva')
    // La sección afectada se abre para corregirla y los botones vuelven a estar habilitados.
    expect(within(seccion2()).getByLabelText('Tipo de servicio')).toBeEnabled()
    expect(within(seccion3()).getByRole('button', { name: 'Dejar sin asignar' })).toBeEnabled()
  })

  it('un 409 del técnico muestra su mensaje sobre la sección 3, y un 404 del equipo sobre la sección 1', async () => {
    let respuesta: RespuestaFalsa = { status: 409, cuerpo: { codigo: 'TECNICO_INACTIVO', mensaje: 'El técnico no está disponible.' } }
    servidor(() => respuesta)
    const usuario = userEvent.setup()
    renderizarEn('/admin/ordenes/nueva')
    await completarDonde(usuario)
    await completarQue(usuario)

    await usuario.click(within(seccion3()).getByRole('button', { name: 'Elegir técnico' }))
    await usuario.click(await within(seccion3()).findByRole('button', { name: /Ana Pérez/ }))
    expect(await within(seccion3()).findByRole('alert')).toHaveTextContent('El técnico no está disponible.')

    respuesta = { status: 404, cuerpo: { codigo: 'EQUIPO_NO_ENCONTRADO', mensaje: 'El equipo no existe.' } }
    await usuario.click(within(seccion3()).getByRole('button', { name: 'Dejar sin asignar' }))
    expect(await within(seccion1()).findByRole('alert')).toHaveTextContent('El equipo no existe.')
    expect(within(seccion3()).queryByRole('alert')).not.toBeInTheDocument()
  })

  it('un error de campo del servidor lleva a la sección de ese campo y lo marca', async () => {
    const mensaje = 'La fecha no puede ser anterior a hoy.'
    servidor(() => ({ status: 400, cuerpo: { codigo: 'VALIDACION', mensaje: 'Hay campos con errores.', campos: { fechaProgramada: mensaje } } }))
    const usuario = userEvent.setup()
    renderizarEn('/admin/ordenes/nueva')
    await completarDonde(usuario)
    await completarQue(usuario)

    await usuario.click(within(seccion3()).getByRole('button', { name: 'Dejar sin asignar' }))

    const fecha = await within(seccion2()).findByLabelText('Fecha programada')
    expect(within(seccion2()).getByText(mensaje)).toBeInTheDocument()
    expect(fecha).toHaveAttribute('aria-invalid', 'true')
  })

  it('salir antes de confirmar pide confirmación: si se cancela, sigue en el formulario; si se acepta, descarta todo', async () => {
    const { pedidos } = servidor()
    const confirmar = vi.spyOn(window, 'confirm').mockReturnValueOnce(false).mockReturnValueOnce(true)
    const usuario = userEvent.setup()
    const router = renderizarEn('/admin/ordenes/nueva')
    await elegir(usuario, seccion1(), 'Cliente', 'Frigorífico Sur')

    await usuario.click(screen.getByRole('button', { name: 'Cancelar' }))
    expect(confirmar).toHaveBeenCalledWith('¿Salir sin crear la OT? Se descarta todo lo cargado.')
    expect(router.state.location.pathname).toBe('/admin/ordenes/nueva')
    expect(within(seccion1()).getByLabelText('Cliente')).toHaveValue('c-1')

    // También al irse por el menú.
    await usuario.click(screen.getByRole('link', { name: 'Clientes' }))
    await waitFor(() => expect(router.state.location.pathname).toBe('/admin/clientes'))
    expect(confirmar).toHaveBeenCalledTimes(2)
    expect(posts(pedidos)).toHaveLength(0)
  })

  it('sin nada cargado, "Cancelar" vuelve al listado sin preguntar', async () => {
    servidor()
    const confirmar = vi.spyOn(window, 'confirm')
    const usuario = userEvent.setup()
    const router = renderizarEn('/admin/ordenes/nueva')

    await usuario.click(screen.getByRole('button', { name: 'Cancelar' }))

    await waitFor(() => expect(router.state.location.pathname).toBe('/admin/ordenes'))
    expect(confirmar).not.toHaveBeenCalled()
  })
})
