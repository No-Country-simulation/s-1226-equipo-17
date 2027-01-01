import { zodResolver } from '@hookform/resolvers/zod'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { useId, useState } from 'react'
import { useForm } from 'react-hook-form'
import { Link, useNavigate } from 'react-router'
import { ApiError } from '../../api/cliente'
import { mensajeDeError } from '../../api/errores'
import { paginaEnRango } from '../../shared/paginacion/paginaEnRango'
import { MensajeError } from '../catalogo/MensajeError'
import { listarTecnicos } from '../tecnicos/tecnicosApi'
import { EtiquetaEstado } from './EtiquetaEstado'
import { esquemaFiltrosOrden, FILTROS_VACIOS, type DatosFiltrosOrden } from './esquemaFiltrosOrden'
import { formatearFecha } from './formatoOrden'
import { listarOrdenes } from './ordenesApi'
import { ETIQUETA_ESTADO, SIN_RESULTADOS, SIN_TECNICO } from './textosOrden'

const TAMANO_PAGINA = 20
// Misma consulta (y clave) que la lista de técnicos de Crear OT: la página más grande que acepta la API.
const TECNICOS = { activo: true, pagina: 0, tamano: 100, texto: '' } as const

const enlaceComoBoton = {
  display: 'inline-flex',
  alignItems: 'center',
  minHeight: 'var(--toque-minimo)',
  padding: '0 var(--espacio)',
  border: '2px solid var(--color-borde)',
  color: 'var(--color-texto)',
} as const
const campo = { display: 'grid', gap: 4 } as const
const celda = { padding: '8px 8px 8px 0' } as const

/** Un 400 del listado trae el mensaje de cada filtro en `campos` (issue #8); cualquier otro error, su mensaje. */
function mensajeDelListado(e: unknown): string {
  const campos = e instanceof ApiError && e.status === 400 ? e.error.campos : undefined
  return campos && Object.keys(campos).length ? Object.values(campos).join(' ') : mensajeDeError(e)
}

/**
 * Órdenes de trabajo del admin (CU-08): listado con filtros por estado, técnico y fechas, paginado de a 20 y ordenado
 * por el servidor. Un clic en la fila abre el detalle. "Nueva OT" lleva a Crear OT (CU-06).
 */
export function OrdenesPage() {
  const navigate = useNavigate()
  const prefijo = useId()
  const id = (nombre: string) => `${prefijo}-${nombre}`
  const [filtro, setFiltro] = useState<DatosFiltrosOrden>(FILTROS_VACIOS)
  const [pagina, setPagina] = useState(0)

  const {
    register,
    handleSubmit,
    reset,
    formState: { errors },
  } = useForm<DatosFiltrosOrden>({ resolver: zodResolver(esquemaFiltrosOrden), defaultValues: FILTROS_VACIOS })

  const lista = useQuery({
    queryKey: ['ordenes', 'lista', { ...filtro, pagina, tamano: TAMANO_PAGINA }],
    queryFn: () => listarOrdenes({ ...filtro, pagina, tamano: TAMANO_PAGINA }),
    placeholderData: keepPreviousData,
  })
  const tecnicos = useQuery({ queryKey: ['tecnicos', TECNICOS], queryFn: () => listarTecnicos(TECNICOS) })
  const totalPaginas = lista.data?.totalPaginas ?? 0

  // Si la página quedó fuera de rango, vuelve a la última válida (como las otras listas).
  if (lista.data && !lista.isPlaceholderData) {
    const valida = paginaEnRango(pagina, lista.data.totalPaginas)
    if (valida !== pagina) setPagina(valida)
  }

  const aplicar = handleSubmit((valores) => {
    setFiltro(valores)
    setPagina(0)
  })

  function limpiar() {
    reset(FILTROS_VACIOS)
    setFiltro(FILTROS_VACIOS)
    setPagina(0)
  }

  const accesible = (nombre: keyof DatosFiltrosOrden) => ({
    id: id(nombre),
    'aria-invalid': !!errors[nombre],
    'aria-errormessage': errors[nombre] ? id(`${nombre}-error`) : undefined,
  })

  return (
    <main style={{ padding: 'var(--espacio)', display: 'grid', gap: 'var(--espacio)' }}>
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 'var(--espacio)' }}>
        <h1 style={{ margin: 0 }}>Órdenes de trabajo</h1>
        <Link to="/admin/ordenes/nueva" style={enlaceComoBoton}>
          Nueva OT
        </Link>
      </div>

      <form
        role="search"
        aria-label="Filtros"
        noValidate
        onSubmit={aplicar}
        style={{ display: 'flex', flexWrap: 'wrap', alignItems: 'flex-end', gap: 'var(--espacio)' }}
      >
        <div style={campo}>
          <label htmlFor={id('estado')}>Estado</label>
          <select {...accesible('estado')} {...register('estado')}>
            <option value="">Todos</option>
            {Object.entries(ETIQUETA_ESTADO).map(([valor, texto]) => (
              <option key={valor} value={valor}>
                {texto}
              </option>
            ))}
          </select>
        </div>
        <div style={campo}>
          <label htmlFor={id('tecnicoId')}>Técnico</label>
          <select {...accesible('tecnicoId')} {...register('tecnicoId')}>
            <option value="">Todos</option>
            {(tecnicos.data?.contenido ?? []).map((t) => (
              <option key={t.id} value={t.id}>
                {t.nombre}
              </option>
            ))}
          </select>
        </div>
        <div style={campo}>
          <label htmlFor={id('desde')}>Desde</label>
          <input type="date" {...accesible('desde')} {...register('desde')} />
          <MensajeError id={id('desde-error')} mensaje={errors.desde?.message} />
        </div>
        <div style={campo}>
          <label htmlFor={id('hasta')}>Hasta</label>
          <input type="date" {...accesible('hasta')} {...register('hasta')} />
          <MensajeError id={id('hasta-error')} mensaje={errors.hasta?.message} />
        </div>
        <button type="submit">Filtrar</button>
        <button type="button" onClick={limpiar}>
          Limpiar filtros
        </button>
      </form>

      {lista.isPending && <p>Cargando OT…</p>}
      {lista.isError && (
        <p role="alert" className="error-general">
          {mensajeDelListado(lista.error)}
        </p>
      )}

      {lista.data && lista.data.contenido.length === 0 && <p>{SIN_RESULTADOS}</p>}

      {lista.data && lista.data.contenido.length > 0 && (
        <table style={{ width: '100%', borderCollapse: 'collapse' }}>
          <thead>
            <tr style={{ textAlign: 'left', borderBottom: '2px solid var(--color-borde)' }}>
              <th scope="col">Número</th>
              <th scope="col">Cliente</th>
              <th scope="col">Sede</th>
              <th scope="col">Equipo</th>
              <th scope="col">Técnico</th>
              <th scope="col">Fecha</th>
              <th scope="col">Estado</th>
            </tr>
          </thead>
          <tbody>
            {lista.data.contenido.map((orden) => {
              const ruta = `/admin/ordenes/${encodeURIComponent(orden.id)}`
              return (
                <tr
                  key={orden.id}
                  // El número es el enlace (teclado); el resto de la fila abre el mismo detalle con un clic.
                  onClick={(e) => {
                    if (!(e.target as HTMLElement).closest('a')) navigate(ruta)
                  }}
                  style={{ borderBottom: '1px solid var(--color-suave)', cursor: 'pointer' }}
                >
                  <td style={celda}>
                    <Link to={ruta} style={{ display: 'inline-flex', alignItems: 'center', minHeight: 'var(--toque-minimo)' }}>
                      {orden.numero}
                    </Link>
                  </td>
                  <td style={celda}>{orden.cliente.nombre}</td>
                  <td style={celda}>{orden.sede.nombre}</td>
                  <td style={celda}>{`${orden.equipo.codigo} · ${orden.equipo.nombre}`}</td>
                  <td style={celda}>{orden.tecnico?.nombre ?? SIN_TECNICO}</td>
                  <td style={celda}>{formatearFecha(orden.fechaProgramada)}</td>
                  <td style={celda}>
                    <EtiquetaEstado estado={orden.estado} />
                  </td>
                </tr>
              )
            })}
          </tbody>
        </table>
      )}

      {totalPaginas > 1 && (
        <nav aria-label="Paginación" style={{ display: 'flex', alignItems: 'center', gap: 'var(--espacio)' }}>
          <button type="button" onClick={() => setPagina((p) => p - 1)} disabled={pagina === 0}>
            Anterior
          </button>
          <span>
            Página {pagina + 1} de {totalPaginas}
          </span>
          <button type="button" onClick={() => setPagina((p) => p + 1)} disabled={pagina + 1 >= totalPaginas}>
            Siguiente
          </button>
        </nav>
      )}
    </main>
  )
}
