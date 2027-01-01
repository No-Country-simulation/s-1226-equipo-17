import type { OrdenDetalle, OrdenResumen } from './ordenesApi'

// Datos de prueba de las pantallas de OT (CU-06, CU-08): los ejemplos de respuesta del issue #8.

export const FINALIZADA: OrdenDetalle = {
  id: 'e8c3',
  numero: 1042,
  estado: 'FINALIZADA',
  fechaProgramada: '2026-03-16',
  instrucciones: 'Llevar filtro de aire de repuesto.',
  creadaEn: '2026-03-14T15:30:00Z',
  iniciadaEn: '2026-03-16T13:05:00Z',
  finalizadaEn: '2026-03-16T14:20:00Z',
  fotosAntesMinimas: 1,
  fotosDespuesMinimas: 1,
  version: 3,
  confirmacionEquipo: 'QR',
  cliente: { id: '3f2b', nombre: 'Frigorífico Sur' },
  sede: {
    id: 'a1d0',
    nombre: 'Planta Quilmes',
    direccion: 'Av. Calchaquí 1200, Quilmes',
    contactoNombre: 'Marcos Díaz',
    contactoTelefono: '+54 11 4444-1111',
  },
  equipo: {
    id: 'b52e',
    codigo: 'COMP-014',
    nombre: 'Compresor de tornillo',
    marca: 'Atlas',
    modelo: 'GA-30',
    numeroSerie: 'AI123456',
    categoria: { id: 'c001', nombre: 'Maquinaria pesada' },
    atributos: [{ atributoId: 'aa01', nombre: 'Horómetro', tipoDato: 'NUMERO', unidad: 'h', valor: 4520.5 }],
  },
  tipoServicio: { id: 'd4a1', nombre: 'Mantenimiento de compresor' },
  tecnico: { id: '7c9e', nombre: 'Ana Pérez' },
  creadaPor: { id: '11aa', nombre: 'Luis Gómez' },
  checklist: [
    {
      id: 'f001', posicion: 1, texto: '¿El filtro de aire está limpio?', tipoRespuesta: 'SI_NO', opciones: null, unidad: null,
      obligatorio: true, valorSiNo: true, valorOpcion: null, valorNumero: null, valorTexto: null, respondidoEn: '2026-03-16T13:20:00Z',
    },
    {
      id: 'f002', posicion: 2, texto: 'Presión de descarga', tipoRespuesta: 'NUMERO', opciones: null, unidad: 'psi',
      obligatorio: true, valorSiNo: null, valorOpcion: null, valorNumero: 45.0, valorTexto: null, respondidoEn: '2026-03-16T13:22:00Z',
    },
    {
      id: 'f003', posicion: 3, texto: 'Número de serie del filtro instalado', tipoRespuesta: 'TEXTO', opciones: null, unidad: null,
      obligatorio: false, valorSiNo: null, valorOpcion: null, valorNumero: null, valorTexto: 'FA-2231', respondidoEn: '2026-03-16T13:24:00Z',
    },
  ],
  fotos: [
    { id: '9a77', momento: 'ANTES', url: '/api/fotos/9a77/archivo', capturadaEn: '2026-03-16T13:08:00Z', subidaEn: '2026-03-16T14:25:00Z' },
  ],
  notasVoz: [
    { id: '3b10', itemId: 'f001', duracionSegundos: 32, url: '/api/notas-voz/3b10/archivo', grabadaEn: '2026-03-16T13:30:00Z', subidaEn: '2026-03-16T14:25:00Z' },
  ],
  observaciones: 'Requiere repuesto\nRodamiento con ruido.',
  conformidad: { nombre: 'Marcos Díaz', motivoAusencia: null, conformidadEn: '2026-03-16T14:18:00Z', firmaUrl: '/api/ordenes/e8c3/firma/archivo' },
  eventos: [
    { estadoAnterior: null, estadoNuevo: 'ASIGNADA', usuario: { id: '11aa', nombre: 'Luis Gómez' }, ocurridoEn: '2026-03-14T15:30:00Z' },
    { estadoAnterior: 'ASIGNADA', estadoNuevo: 'EN_EJECUCION', usuario: { id: '7c9e', nombre: 'Ana Pérez' }, ocurridoEn: '2026-03-16T13:05:00Z' },
    { estadoAnterior: 'EN_EJECUCION', estadoNuevo: 'FINALIZADA', usuario: { id: '7c9e', nombre: 'Ana Pérez' }, ocurridoEn: '2026-03-16T14:20:00Z' },
  ],
  historialEquipo: [
    { id: 'c771', numero: 998, tipoServicio: 'Mantenimiento de compresor', finalizadaEn: '2025-12-10T16:00:00Z', observaciones: 'Cambio de filtro de aceite.' },
  ],
}

/** Una OT asignada sin ejecutar, como la devuelve hoy el backend (CU-08 S2): sin respuestas ni evidencia. */
export const ASIGNADA: OrdenDetalle = {
  ...FINALIZADA,
  id: 'o-1',
  estado: 'ASIGNADA',
  iniciadaEn: null,
  finalizadaEn: null,
  version: 0,
  confirmacionEquipo: null,
  checklist: FINALIZADA.checklist.map((i) => ({
    ...i, valorSiNo: null, valorOpcion: null, valorNumero: null, valorTexto: null, respondidoEn: null,
  })),
  fotos: [],
  notasVoz: [],
  observaciones: null,
  conformidad: null,
  eventos: [FINALIZADA.eventos[0]],
  historialEquipo: [],
}

export const resumen = (id: string, numero: number, cambios: Partial<OrdenResumen> = {}): OrdenResumen => ({
  id,
  numero,
  estado: 'ASIGNADA',
  fechaProgramada: '2026-03-16',
  cliente: { id: '3f2b', nombre: 'Frigorífico Sur' },
  sede: { id: 'a1d0', nombre: 'Planta Quilmes' },
  equipo: { id: 'b52e', codigo: 'COMP-014', nombre: 'Compresor de tornillo' },
  tipoServicio: { id: 'd4a1', nombre: 'Mantenimiento de compresor' },
  tecnico: { id: '7c9e', nombre: 'Ana Pérez' },
  ...cambios,
})
