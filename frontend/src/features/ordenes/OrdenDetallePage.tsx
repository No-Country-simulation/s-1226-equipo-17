import { useQuery } from '@tanstack/react-query'
import { useId, useState, type ReactNode } from 'react'
import { Link, useLocation, useParams } from 'react-router'
import { mensajeDeError } from '../../api/errores'
import { EtiquetaEstado } from './EtiquetaEstado'
import { formatearFecha, formatearFechaHora } from './formatoOrden'
import { hechosDeLaOrden, respuestaDe, sinEvidencia } from './lineaDeTiempo'
import { obtenerOrden, type ConformidadOrden, type FotoOrden, type NotaVozOrden, type OrdenDetalle } from './ordenesApi'
import { SIN_EVIDENCIA, SIN_HISTORIAL, SIN_TECNICO } from './textosOrden'
import { useArchivoOrden } from './useArchivoOrden'

/** Estado de navegación con el que Crear OT (CU-06) abre el detalle: el aviso "OT {numero} creada.". */
export interface EstadoDetalleOrden {
  aviso?: string
}

const suave = { margin: 0, color: 'var(--color-suave)' } as const
const lista = { listStyle: 'none', margin: 0, padding: 0, display: 'grid', gap: 8 } as const
const NO_CARGA = 'No se pudo cargar el archivo.'

/** Una sección con título (`region` accesible con ese nombre). */
function Seccion({ titulo, children }: { titulo: string; children: ReactNode }) {
  const id = useId()
  return (
    <section aria-labelledby={id} style={{ border: '2px solid var(--color-borde)', padding: 'var(--espacio)', display: 'grid', gap: 12 }}>
      <h2 id={id} style={{ margin: 0, fontSize: '1.2em' }}>
        {titulo}
      </h2>
      {children}
    </section>
  )
}

/**
 * Pares "dato: valor"; los valores vacíos se muestran como "—". La clave es la posición: un dato de la categoría puede
 * llamarse igual que un dato fijo ("Modelo") y la lista no cambia de orden.
 */
function Datos({ filas }: { filas: [string, ReactNode][] }) {
  return (
    <dl style={{ margin: 0, display: 'grid', gridTemplateColumns: 'max-content 1fr', gap: '4px var(--espacio)' }}>
      {filas.map(([dato, valor], i) => (
        <div key={i} style={{ display: 'contents' }}>
          <dt style={{ color: 'var(--color-suave)' }}>{dato}</dt>
          <dd style={{ margin: 0 }}>{valor === null || valor === '' ? '—' : valor}</dd>
        </div>
      ))}
    </dl>
  )
}

/** Una foto: se baja con el token y, al tocarla, se abre ampliada. */
function Foto({ foto, nombre }: { foto: FotoOrden; nombre: string }) {
  const { src, error } = useArchivoOrden(foto.url)
  const [ampliada, setAmpliada] = useState(false)
  if (error) return <p style={suave}>{NO_CARGA}</p>
  return (
    <>
      <button
        type="button"
        onClick={() => setAmpliada(true)}
        disabled={!src}
        aria-label={`Ampliar ${nombre.toLowerCase()}`}
        style={{ padding: 0, border: '2px solid var(--color-borde)', background: 'none' }}
      >
        {src ? <img src={src} alt="" style={{ display: 'block', width: 120, height: 120, objectFit: 'cover' }} /> : 'Cargando…'}
      </button>
      <span style={suave}>{formatearFechaHora(foto.capturadaEn)}</span>
      {ampliada && src && (
        <div
          role="dialog"
          aria-modal="true"
          aria-label={nombre}
          onKeyDown={(e) => e.key === 'Escape' && setAmpliada(false)}
          style={{ position: 'fixed', inset: 0, background: 'var(--color-fondo)', padding: 'var(--espacio)', display: 'grid', gap: 12, zIndex: 1 }}
        >
          <button type="button" onClick={() => setAmpliada(false)} autoFocus style={{ justifySelf: 'end' }}>
            Cerrar
          </button>
          <img src={src} alt={nombre} style={{ maxWidth: '100%', maxHeight: '85vh', objectFit: 'contain', margin: '0 auto' }} />
        </div>
      )}
    </>
  )
}

function Fotos({ titulo, minimo, fotos }: { titulo: string; minimo: number; fotos: FotoOrden[] }) {
  return (
    <Seccion titulo={titulo}>
      <p style={suave}>Mínimo: {minimo}</p>
      {fotos.length === 0 ? (
        <p style={{ margin: 0 }}>Sin fotos.</p>
      ) : (
        <ul style={{ ...lista, gridTemplateColumns: 'repeat(auto-fill, minmax(124px, 1fr))' }}>
          {fotos.map((foto, i) => (
            <li key={foto.id} style={{ display: 'grid', gap: 4 }}>
              <Foto foto={foto} nombre={`${titulo.replace('Fotos', 'Foto')} ${i + 1}`} />
            </li>
          ))}
        </ul>
      )}
    </Seccion>
  )
}

function NotaVoz({ nota, nombre }: { nota: NotaVozOrden; nombre: string }) {
  const { src, error } = useArchivoOrden(nota.url)
  if (error) return <p style={suave}>{NO_CARGA}</p>
  return src ? <audio controls src={src} aria-label={nombre} /> : <p style={suave}>Cargando…</p>
}

function Firma({ url, nombre }: { url: string; nombre: string }) {
  const { src, error } = useArchivoOrden(url)
  if (error) return <p style={suave}>{NO_CARGA}</p>
  return src ? <img src={src} alt={`Firma de ${nombre}`} style={{ maxWidth: 320, border: '1px solid var(--color-suave)' }} /> : null
}

function Conformidad({ conformidad }: { conformidad: ConformidadOrden | null }) {
  if (!conformidad) return <p style={{ margin: 0 }}>Sin conformidad.</p>
  const nombre = conformidad.nombre
  return (
    <>
      <Datos
        filas={[
          nombre ? ['Nombre', nombre] : ['Sin conformidad', conformidad.motivoAusencia],
          ['Fecha', formatearFechaHora(conformidad.conformidadEn)],
        ]}
      />
      {nombre && conformidad.firmaUrl && <Firma url={conformidad.firmaUrl} nombre={nombre} />}
    </>
  )
}

function Evidencia({ orden }: { orden: OrdenDetalle }) {
  const posicion = (itemId: string) => orden.checklist.find((i) => i.id === itemId)?.posicion
  return (
    <>
      <Fotos titulo="Fotos de antes" minimo={orden.fotosAntesMinimas} fotos={orden.fotos.filter((f) => f.momento === 'ANTES')} />
      <Fotos titulo="Fotos de después" minimo={orden.fotosDespuesMinimas} fotos={orden.fotos.filter((f) => f.momento === 'DESPUES')} />
      <Seccion titulo="Observaciones">
        <p style={{ margin: 0, whiteSpace: 'pre-line' }}>{orden.observaciones ?? 'Sin observaciones.'}</p>
        {orden.notasVoz.map((nota) => (
          <NotaVoz
            key={nota.id}
            nota={nota}
            nombre={`Nota de voz ${nota.itemId ? `del ítem ${posicion(nota.itemId) ?? ''}` : 'de la OT'} (${nota.duracionSegundos} s)`}
          />
        ))}
      </Seccion>
      <Seccion titulo="Conformidad">
        <Conformidad conformidad={orden.conformidad} />
      </Seccion>
    </>
  )
}

/**
 * Detalle de una OT (CU-08) en una sola pantalla: datos generales, cliente y sede, equipo, técnico, el recorrido de la OT
 * como línea de tiempo vertical (decisión L2), checklist, evidencia e historial del equipo. Sin ejecutar muestra
 * "Todavía no hay evidencia." en lugar de las secciones de evidencia.
 */
export function OrdenDetallePage() {
  const { ordenId = '' } = useParams()
  const aviso = (useLocation().state as EstadoDetalleOrden | null)?.aviso
  const consulta = useQuery({ queryKey: ['ordenes', 'detalle', ordenId], queryFn: () => obtenerOrden(ordenId) })
  const orden = consulta.data

  return (
    <main style={{ padding: 'var(--espacio)', display: 'grid', gap: 'var(--espacio)', maxWidth: 960 }}>
      <Link to="/admin/ordenes">Volver a Órdenes</Link>
      {aviso && (
        <p role="status" style={{ margin: 0, padding: '12px var(--espacio)', border: '2px solid var(--color-borde)' }}>
          {aviso}
        </p>
      )}
      {consulta.isPending && <p>Cargando la OT…</p>}
      {consulta.isError && (
        <p role="alert" className="error-general">
          {mensajeDeError(consulta.error)}
        </p>
      )}
      {orden && (
        <>
          <section aria-label="Datos generales" style={{ display: 'grid', gap: 12 }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: 'var(--espacio)' }}>
              <h1 style={{ margin: 0 }}>OT {orden.numero}</h1>
              <EtiquetaEstado estado={orden.estado} />
            </div>
            <Datos
              filas={[
                ['Fecha programada', formatearFecha(orden.fechaProgramada)],
                ['Tipo de servicio', orden.tipoServicio.nombre],
                ['Instrucciones', orden.instrucciones ? <span style={{ whiteSpace: 'pre-line' }}>{orden.instrucciones}</span> : 'Sin instrucciones.'],
                ['Creada por', orden.creadaPor.nombre],
              ]}
            />
          </section>

          <Seccion titulo="Cliente y sede">
            <Datos
              filas={[
                ['Cliente', orden.cliente.nombre],
                ['Sede', orden.sede.nombre],
                ['Dirección', orden.sede.direccion],
                ['Contacto', [orden.sede.contactoNombre, orden.sede.contactoTelefono].filter(Boolean).join(' · ')],
              ]}
            />
          </Seccion>

          <Seccion titulo="Equipo">
            <Datos
              filas={[
                ['Código', orden.equipo.codigo],
                ['Nombre', orden.equipo.nombre],
                ['Marca', orden.equipo.marca],
                ['Modelo', orden.equipo.modelo],
                ['Número de serie', orden.equipo.numeroSerie],
                ['Categoría', orden.equipo.categoria.nombre],
                ...orden.equipo.atributos.map(
                  (a): [string, string | null] => [
                    a.nombre,
                    a.valor === null ? null : [a.valor, a.unidad].filter((p) => p !== null && p !== '').join(' '),
                  ],
                ),
                ...(orden.confirmacionEquipo ? [['Confirmación del equipo', orden.confirmacionEquipo] as [string, string]] : []),
              ]}
            />
          </Seccion>

          <Seccion titulo="Técnico">
            <p style={{ margin: 0 }}>{orden.tecnico?.nombre ?? SIN_TECNICO}</p>
          </Seccion>

          <Seccion titulo="Recorrido de la OT">
            <ol style={{ ...lista, gap: 0, borderLeft: '2px solid var(--color-borde)', paddingLeft: 'var(--espacio)' }}>
              {hechosDeLaOrden(orden).map((hecho, i) => (
                <li key={i} style={{ display: 'grid', gap: 2, padding: '8px 0' }}>
                  <time dateTime={hecho.en} style={suave}>
                    {formatearFechaHora(hecho.en)}
                  </time>
                  <span>{hecho.texto}</span>
                </li>
              ))}
            </ol>
          </Seccion>

          <Seccion titulo="Checklist">
            <ol style={lista}>
              {[...orden.checklist]
                .sort((a, b) => a.posicion - b.posicion)
                .map((item) => (
                  <li key={item.id} style={{ display: 'flex', flexWrap: 'wrap', justifyContent: 'space-between', gap: 'var(--espacio)' }}>
                    <span>{`${item.posicion}. ${item.texto}${item.obligatorio ? '' : ' (opcional)'}`}</span>
                    <strong>{respuestaDe(item)}</strong>
                  </li>
                ))}
            </ol>
          </Seccion>

          {sinEvidencia(orden) ? <p style={{ margin: 0 }}>{SIN_EVIDENCIA}</p> : <Evidencia orden={orden} />}

          <Seccion titulo="Historial del equipo">
            {orden.historialEquipo.length === 0 ? (
              <p style={{ margin: 0 }}>{SIN_HISTORIAL}</p>
            ) : (
              <ul style={lista}>
                {orden.historialEquipo.map((ot) => (
                  <li key={ot.id}>
                    <div>
                      <Link to={`/admin/ordenes/${encodeURIComponent(ot.id)}`}>OT {ot.numero}</Link>
                      {` · ${ot.tipoServicio} · Finalizada el ${formatearFechaHora(ot.finalizadaEn)}`}
                    </div>
                    {ot.observaciones && <p style={suave}>{ot.observaciones}</p>}
                  </li>
                ))}
              </ul>
            )}
            <Link to={`/admin/equipos/${encodeURIComponent(orden.equipo.id)}/historial`}>Ver historial completo</Link>
          </Seccion>
        </>
      )}
    </main>
  )
}
