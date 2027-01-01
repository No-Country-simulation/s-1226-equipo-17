import { zodResolver } from '@hookform/resolvers/zod'
import { useMutation, useQuery } from '@tanstack/react-query'
import { useEffect, useId, useRef, useState, type ReactNode } from 'react'
import { useForm, useWatch, type FieldErrors } from 'react-hook-form'
import { useBlocker, useNavigate } from 'react-router'
import { mensajeDeError } from '../../api/errores'
import { listarTiposServicio, type TipoServicioResumen } from '../catalogo/tiposServicioApi'
import { MensajeError } from '../catalogo/MensajeError'
import { listarClientes } from '../clientes/clientesApi'
import { listarSedes } from '../clientes/sedesApi'
import { claveClientes } from '../clientes/useClientes'
import { claveSedes } from '../clientes/useSedes'
import { listarEquipos } from '../equipos/equiposApi'
import { listarTecnicos } from '../tecnicos/tecnicosApi'
import { SECCION_DE_CAMPO, separarErroresOrden, type Seccion } from './erroresOrden'
import { aCrearOrdenRequest, esquemaOrden, FORMULARIO_VACIO, hoyEnBuenosAires, type DatosOrdenFormulario } from './esquemaOrden'
import { crearOrden } from './ordenesApi'
import type { EstadoDetalleOrden } from './OrdenDetallePage'
import { CONFIRMACION_SALIR, mensajeOrdenCreada } from './textosOrden'

// Las listas del formulario piden la página más grande que acepta la API (CLAUDE.md: `tamano` entre 1 y 100).
const LISTA = { activo: true, pagina: 0, tamano: 100 } as const
const LISTA_CON_TEXTO = { ...LISTA, texto: '' } as const

const campo = { display: 'grid', gap: 4 } as const
const fila = { display: 'flex', flexWrap: 'wrap', alignItems: 'flex-start', gap: 'var(--espacio)' } as const
const suave = { margin: 0, color: 'var(--color-suave)' } as const
const sinMarco = { border: 0, padding: 0, margin: 0, minWidth: 0, display: 'grid', gap: 'var(--espacio)' } as const

const idError = (id: string) => `${id}-error`
const accesible = (id: string, mensaje?: string) => ({
  id,
  'aria-invalid': !!mensaje,
  'aria-errormessage': mensaje ? idError(id) : undefined,
})

const opcionTipo = (t: TipoServicioResumen) =>
  `${t.nombre} (${t.cantidadItems} ${t.cantidadItems === 1 ? 'ítem' : 'ítems'}; fotos mínimas: ${t.fotosAntesMinimas} antes, ${t.fotosDespuesMinimas} después)`

/** La primera sección con un error del formulario. */
function primeraSeccion(errores: FieldErrors<DatosOrdenFormulario>): Seccion | null {
  const secciones = Object.keys(errores).map((c) => SECCION_DE_CAMPO[c as keyof DatosOrdenFormulario] ?? 1)
  return secciones.length ? (Math.min(...secciones) as Seccion) : null
}

interface PropsSeccion {
  numero: Seccion
  titulo: string
  habilitada: boolean
  /** Resumen de una línea cuando la sección está completa y no se está cambiando. */
  resumen: string | null
  onCambiar: () => void
  cambiarDeshabilitado: boolean
  /** Mensaje del servidor sobre esta sección (404, 409, técnico). */
  aviso?: string
  children: ReactNode
}

/** Una sección numerada del formulario: deshabilitada hasta completar la anterior; completa, se resume con "Cambiar". */
function SeccionOrden({ numero, titulo, habilitada, resumen, onCambiar, cambiarDeshabilitado, aviso, children }: PropsSeccion) {
  const idTitulo = `seccion-orden-${numero}`
  return (
    <section
      aria-labelledby={idTitulo}
      style={{ border: '2px solid var(--color-borde)', padding: 'var(--espacio)', display: 'grid', gap: 12, opacity: habilitada ? 1 : 0.7 }}
    >
      <h2 id={idTitulo} style={{ margin: 0, fontSize: '1.2em' }}>
        {numero}. {titulo}
      </h2>
      {aviso && (
        <p role="alert" className="error-general">
          {aviso}
        </p>
      )}
      {resumen !== null ? (
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 'var(--espacio)' }}>
          <p style={{ margin: 0 }}>{resumen}</p>
          <button type="button" onClick={onCambiar} disabled={cambiarDeshabilitado}>
            Cambiar
          </button>
        </div>
      ) : (
        <>
          {!habilitada && <p style={suave}>Completa la sección anterior.</p>}
          <fieldset disabled={!habilitada} style={sinMarco}>
            {children}
          </fieldset>
        </>
      )}
    </section>
  )
}

/**
 * Crear OT (CU-06): un formulario de una pantalla con tres secciones numeradas (dónde, qué hay que hacer, quién va).
 * Los botones de la sección 3 validan todo el formulario y crean la OT; al recibir 201 abre su detalle (CU-08) con
 * "OT {numero} creada.". Salir antes de crearla pide confirmación.
 */
export function CrearOrdenPage() {
  const navigate = useNavigate()
  const prefijo = useId()
  const id = (nombre: string) => `${prefijo}-${nombre}`
  const [hoy] = useState(() => hoyEnBuenosAires())

  const {
    control,
    register,
    setValue,
    trigger,
    handleSubmit,
    setError,
    formState: { errors, isDirty },
  } = useForm<DatosOrdenFormulario>({ resolver: zodResolver(esquemaOrden(hoy)), defaultValues: FORMULARIO_VACIO })
  const [clienteId, sedeId, equipoId, tipoServicioId, fechaProgramada, instrucciones] = useWatch({
    control,
    name: ['clienteId', 'sedeId', 'equipoId', 'tipoServicioId', 'fechaProgramada', 'instrucciones'],
  })

  // "Continuar" pasado en cada sección; una sección está completa si además conserva lo obligatorio.
  const [confirmadas, setConfirmadas] = useState({ 1: false, 2: false })
  // Sección completa que se está cambiando ("Cambiar").
  const [cambiando, setCambiando] = useState<Seccion | null>(null)
  const [avisos, setAvisos] = useState<Partial<Record<Seccion, string>>>({})
  const [errorGeneral, setErrorGeneral] = useState<string | null>(null)
  const [eligiendoTecnico, setEligiendoTecnico] = useState(false)
  const [esperando, setEsperando] = useState(false)
  // Un segundo clic llega antes de que se vuelva a dibujar el botón deshabilitado: la ref lo frena igual.
  const enviando = useRef(false)
  const creada = useRef(false)

  // Datos que consulta el formulario (tabla del issue #6). Las claves siguen las de cada funcionalidad.
  const clientes = useQuery({ queryKey: claveClientes(LISTA_CON_TEXTO), queryFn: () => listarClientes(LISTA_CON_TEXTO) })
  const sedes = useQuery({
    queryKey: claveSedes(clienteId, LISTA),
    queryFn: () => listarSedes(clienteId, LISTA),
    enabled: clienteId !== '',
  })
  const equipos = useQuery({
    queryKey: ['equipos', sedeId, 'lista', LISTA],
    queryFn: () => listarEquipos(sedeId, LISTA),
    enabled: sedeId !== '',
  })
  const equipo = equipos.data?.contenido.find((e) => e.id === equipoId)
  const filtroTipos = { ...LISTA_CON_TEXTO, categoriaId: equipo?.categoria.id ?? '' }
  const tipos = useQuery({
    queryKey: ['tipos-servicio', 'lista', filtroTipos],
    queryFn: () => listarTiposServicio(filtroTipos),
    enabled: filtroTipos.categoriaId !== '',
  })
  const tecnicos = useQuery({
    queryKey: ['tecnicos', LISTA_CON_TEXTO],
    queryFn: () => listarTecnicos(LISTA_CON_TEXTO),
    enabled: eligiendoTecnico,
  })
  const errorDatos = [clientes, sedes, equipos, tipos, tecnicos].find((q) => q.isError)?.error

  const cliente = clientes.data?.contenido.find((c) => c.id === clienteId)
  const sede = sedes.data?.contenido.find((s) => s.id === sedeId)
  const tipo = tipos.data?.contenido.find((t) => t.id === tipoServicioId)

  const completa1 = confirmadas[1] && equipoId !== ''
  const completa2 = completa1 && confirmadas[2] && tipoServicioId !== ''

  // Salir antes de crear la OT descarta todo, previa confirmación (también al irse por el menú o cerrar la pestaña).
  const blocker = useBlocker(
    ({ currentLocation, nextLocation }) => isDirty && !creada.current && currentLocation.pathname !== nextLocation.pathname,
  )
  useEffect(() => {
    if (blocker.state !== 'blocked') return
    if (window.confirm(CONFIRMACION_SALIR)) blocker.proceed()
    else blocker.reset()
  }, [blocker])
  useEffect(() => {
    if (!isDirty) return
    const avisar = (e: BeforeUnloadEvent) => e.preventDefault()
    window.addEventListener('beforeunload', avisar)
    return () => window.removeEventListener('beforeunload', avisar)
  }, [isDirty])

  const crear = useMutation({ mutationFn: crearOrden })

  // Borrados en cascada de la sección 1 (issue #6).
  const vaciar = (...campos: (keyof DatosOrdenFormulario)[]) => campos.forEach((c) => setValue(c, ''))
  const registroCliente = register('clienteId', { onChange: () => vaciar('sedeId', 'equipoId', 'tipoServicioId') })
  const registroSede = register('sedeId', { onChange: () => vaciar('equipoId', 'tipoServicioId') })
  const registroEquipo = register('equipoId', { onChange: () => vaciar('tipoServicioId') })

  async function continuar(seccion: 1 | 2) {
    const campos = seccion === 1 ? (['equipoId'] as const) : (['tipoServicioId', 'fechaProgramada', 'instrucciones'] as const)
    if (!(await trigger([...campos]))) return
    setConfirmadas((c) => ({ ...c, [seccion]: true }))
    setCambiando(null)
  }

  const abrirConErrores = (errores: FieldErrors<DatosOrdenFormulario>) => {
    const seccion = primeraSeccion(errores)
    if (seccion) setCambiando(seccion)
  }

  async function elegirTecnico() {
    if (eligiendoTecnico) return setEligiendoTecnico(false)
    // Antes de crear la OT se valida todo el formulario.
    await handleSubmit(() => setEligiendoTecnico(true), abrirConErrores)()
  }

  async function crearCon(tecnicoId?: string) {
    if (enviando.current) return
    enviando.current = true
    setEsperando(true)
    setAvisos({})
    setErrorGeneral(null)
    try {
      await handleSubmit(async (valores) => {
        try {
          const orden = await crear.mutateAsync(aCrearOrdenRequest(valores, tecnicoId))
          creada.current = true
          const estado: EstadoDetalleOrden = { aviso: mensajeOrdenCreada(orden.numero) }
          navigate(`/admin/ordenes/${encodeURIComponent(orden.id)}`, { state: estado })
        } catch (e) {
          const separados = separarErroresOrden(e)
          for (const [nombre, mensaje] of separados.campos) setError(nombre, { message: mensaje })
          setAvisos(separados.avisos)
          setErrorGeneral(separados.general)
          if (separados.seccion !== null && separados.seccion !== 3) setCambiando(separados.seccion)
        }
      }, abrirConErrores)()
    } finally {
      enviando.current = false
      setEsperando(false)
    }
  }

  const select = (
    nombre: 'clienteId' | 'sedeId' | 'equipoId' | 'tipoServicioId',
    etiqueta: string,
    registro: ReturnType<typeof register>,
    vacio: string,
    opciones: { id: string; texto: string }[],
    deshabilitado: boolean,
  ) => (
    <div style={campo}>
      <label htmlFor={id(nombre)}>{etiqueta}</label>
      <select disabled={deshabilitado} {...accesible(id(nombre), errors[nombre]?.message)} {...registro}>
        <option value="">{vacio}</option>
        {opciones.map((o) => (
          <option key={o.id} value={o.id}>
            {o.texto}
          </option>
        ))}
      </select>
      <MensajeError id={idError(id(nombre))} mensaje={errors[nombre]?.message} />
    </div>
  )

  const resumen1 =
    completa1 && cambiando !== 1 && equipo ? `${cliente?.nombre ?? ''} · ${sede?.nombre ?? ''} · ${equipo.codigo} · ${equipo.nombre}` : null
  const resumen2 =
    completa2 && cambiando !== 2 && tipo
      ? `${tipo.nombre} · ${fechaProgramada} · ${instrucciones.trim() ? 'Con instrucciones' : 'Sin instrucciones'}`
      : null

  return (
    <main style={{ padding: 'var(--espacio)', display: 'grid', gap: 'var(--espacio)', maxWidth: 960 }}>
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 'var(--espacio)' }}>
        <h1 style={{ margin: 0 }}>Nueva OT</h1>
        <button type="button" onClick={() => navigate('/admin/ordenes')} disabled={esperando}>
          Cancelar
        </button>
      </div>
      <p style={suave}>El número de la OT se muestra al crearla.</p>

      {errorGeneral && (
        <p role="alert" className="error-general">
          {errorGeneral}
        </p>
      )}
      {errorDatos && (
        <p role="alert" className="error-general">
          {mensajeDeError(errorDatos)}
        </p>
      )}

      <SeccionOrden
        numero={1}
        titulo="Dónde"
        habilitada
        resumen={resumen1}
        onCambiar={() => setCambiando(1)}
        cambiarDeshabilitado={esperando}
        aviso={avisos[1]}
      >
        <div style={fila}>
          {select(
            'clienteId',
            'Cliente',
            registroCliente,
            'Elige un cliente',
            (clientes.data?.contenido ?? []).map((c) => ({ id: c.id, texto: c.nombre })),
            false,
          )}
          {select(
            'sedeId',
            'Sede',
            registroSede,
            'Elige una sede',
            (sedes.data?.contenido ?? []).map((s) => ({ id: s.id, texto: s.nombre })),
            clienteId === '',
          )}
          {select(
            'equipoId',
            'Equipo',
            registroEquipo,
            'Elige un equipo',
            (equipos.data?.contenido ?? []).map((e) => ({ id: e.id, texto: `${e.codigo} · ${e.nombre}` })),
            sedeId === '',
          )}
        </div>
        <div>
          <button type="button" onClick={() => continuar(1)}>
            Continuar
          </button>
        </div>
      </SeccionOrden>

      <SeccionOrden
        numero={2}
        titulo="Qué hay que hacer"
        habilitada={completa1}
        resumen={resumen2}
        onCambiar={() => setCambiando(2)}
        cambiarDeshabilitado={esperando}
        aviso={avisos[2]}
      >
        <div style={fila}>
          {select(
            'tipoServicioId',
            'Tipo de servicio',
            register('tipoServicioId'),
            'Elige un tipo de servicio',
            (tipos.data?.contenido ?? []).map((t) => ({ id: t.id, texto: opcionTipo(t) })),
            false,
          )}
          <div style={campo}>
            <label htmlFor={id('fechaProgramada')}>Fecha programada</label>
            <input
              type="date"
              min={hoy}
              {...accesible(id('fechaProgramada'), errors.fechaProgramada?.message)}
              {...register('fechaProgramada')}
            />
            <MensajeError id={idError(id('fechaProgramada'))} mensaje={errors.fechaProgramada?.message} />
          </div>
        </div>
        <div style={campo}>
          <label htmlFor={id('instrucciones')}>Instrucciones</label>
          <textarea
            rows={4}
            aria-describedby={id('instrucciones-ayuda')}
            {...accesible(id('instrucciones'), errors.instrucciones?.message)}
            {...register('instrucciones')}
          />
          <span id={id('instrucciones-ayuda')} style={suave}>
            Opcional. Qué reportó el cliente o qué hay que llevar. {instrucciones.length} de 2000 caracteres.
          </span>
          <MensajeError id={idError(id('instrucciones'))} mensaje={errors.instrucciones?.message} />
        </div>
        <div>
          <button type="button" onClick={() => continuar(2)}>
            Continuar
          </button>
        </div>
      </SeccionOrden>

      <SeccionOrden
        numero={3}
        titulo="Quién va"
        habilitada={completa2}
        resumen={null}
        onCambiar={() => {}}
        cambiarDeshabilitado
        aviso={avisos[3]}
      >
        <p style={suave}>El técnico es opcional. Sin técnico, la OT queda pendiente de asignar.</p>
        <div style={{ display: 'flex', flexWrap: 'wrap', gap: 'var(--espacio)' }}>
          <button type="button" onClick={() => crearCon()} disabled={esperando}>
            Dejar sin asignar
          </button>
          <button type="button" onClick={elegirTecnico} disabled={esperando} aria-expanded={eligiendoTecnico}>
            Elegir técnico
          </button>
        </div>
        {esperando && <p style={{ margin: 0 }}>Creando la OT…</p>}
        {eligiendoTecnico && tecnicos.isPending && <p style={{ margin: 0 }}>Cargando técnicos…</p>}
        {eligiendoTecnico && tecnicos.data && (
          <>
            {tecnicos.data.contenido.length === 0 && <p style={{ margin: 0 }}>No hay técnicos activos.</p>}
            <ul aria-label="Técnicos activos" style={{ listStyle: 'none', margin: 0, padding: 0, display: 'grid', gap: 8 }}>
              {tecnicos.data.contenido.map((t) => (
                <li key={t.id}>
                  <button type="button" onClick={() => crearCon(t.id)} disabled={esperando} style={{ width: '100%', textAlign: 'left' }}>
                    {t.nombre} ({t.email})
                  </button>
                </li>
              ))}
            </ul>
          </>
        )}
      </SeccionOrden>
    </main>
  )
}
