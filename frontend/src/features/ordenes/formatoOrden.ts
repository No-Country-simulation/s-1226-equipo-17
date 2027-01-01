// Cómo se muestran las fechas de una OT (CU-08). Las fechas (AAAA-MM-DD) van como DD/MM/AAAA; las fechas con hora
// (ISO-8601 UTC) en la hora de Buenos Aires, como el "hoy" de CU-06.

const ZONA = 'America/Argentina/Buenos_Aires'

const formatoHora = new Intl.DateTimeFormat('es-AR', {
  timeZone: ZONA,
  day: '2-digit',
  month: '2-digit',
  year: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
  hourCycle: 'h23',
})

/** "2026-03-16" → "16/03/2026". */
export function formatearFecha(fecha: string): string {
  const [anio, mes, dia] = fecha.split('-')
  return `${dia}/${mes}/${anio}`
}

/** "2026-03-16T13:05:00Z" → "16/03/2026 10:05" (Buenos Aires). */
export function formatearFechaHora(instante: string): string {
  const partes = Object.fromEntries(formatoHora.formatToParts(new Date(instante)).map((p) => [p.type, p.value]))
  return `${partes.day}/${partes.month}/${partes.year} ${partes.hour}:${partes.minute}`
}
