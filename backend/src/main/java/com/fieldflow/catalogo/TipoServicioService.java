package com.fieldflow.catalogo;

import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fieldflow.catalogo.dto.ClonarTipoServicioRequest;
import com.fieldflow.catalogo.dto.TipoServicioRequest;
import com.fieldflow.catalogo.dto.TipoServicioResponse;
import com.fieldflow.catalogo.dto.TipoServicioResumenResponse;
import com.fieldflow.comun.error.NegocioException;
import com.fieldflow.comun.paginacion.PaginaRequest;
import com.fieldflow.comun.paginacion.PaginaResponse;

/** CU-14: alta, edición, consulta, listado, baja lógica y clonación de tipos de servicio con su checklist. */
@Service
public class TipoServicioService {

    private static final Logger log = LoggerFactory.getLogger(TipoServicioService.class);

    private static final Sort POR_NOMBRE = Sort.by(Sort.Order.asc("nombre").ignoreCase(), Sort.Order.asc("id"));

    /** Índice único de V6 sobre (categoria_id, lower(nombre)) de los tipos de servicio activos. */
    static final String INDICE_NOMBRE_UNICO = "tipos_servicio_nombre_activo_unico";

    static final String CATEGORIA_NO_EDITABLE = "La categoría no se puede cambiar.";

    private final TipoServicioRepository tipos;
    private final CategoriaService categorias;

    public TipoServicioService(TipoServicioRepository tipos, CategoriaService categorias) {
        this.tipos = tipos;
        this.categorias = categorias;
    }

    /**
     * {@code categoriaId} null lista todas las categorías; {@code texto} busca dentro del nombre sin distinguir
     * mayúsculas. Ordenada por nombre.
     */
    @Transactional(readOnly = true)
    public PaginaResponse<TipoServicioResumenResponse> listar(UUID categoriaId, String texto, boolean activo,
            PaginaRequest pagina) {
        return PaginaResponse.de(tipos.buscar(categoriaId, activo, CategoriaService.patron(texto),
                pagina.aPageRequest(POR_NOMBRE)), TipoServicioResumenResponse::de);
    }

    @Transactional(readOnly = true)
    public TipoServicioResponse consultar(UUID id) {
        return TipoServicioResponse.de(buscarTipo(id));
    }

    /**
     * La categoría tiene que existir (404) y estar activa (409 CATEGORIA_INACTIVA). Se carga bloqueada (S3), como en su
     * baja: si se está dando de baja, el alta espera y ve el estado confirmado; si la espera vence, 409
     * CATEGORIA_OCUPADA.
     */
    @Transactional
    public TipoServicioResponse crear(TipoServicioRequest pedido) {
        Categoria categoria = categorias.buscarParaModificar(pedido.categoriaId());
        verificarCategoriaActiva(categoria);
        TipoServicio tipo = new TipoServicio(categoria, pedido.nombre(), pedido.fotosAntesMinimas(),
                pedido.fotosDespuesMinimas(), pedido.aItems());
        verificarNombreLibre(pedido.nombre(), tipo);
        return TipoServicioResponse.de(guardar(tipo));
    }

    /**
     * PUT reemplaza nombre, fotos mínimas y la lista completa de ítems; la categoría y el estado no se tocan. Si el
     * pedido trae otra categoría, 400 VALIDACION en {@code categoriaId}. El nombre se verifica antes de cambiar la
     * entidad, como en {@link CategoriaService#editar}. El tipo se carga bloqueado: una edición o baja simultánea del
     * mismo tipo espera a que esta termine.
     */
    @Transactional
    public TipoServicioResponse editar(UUID id, TipoServicioRequest pedido) {
        TipoServicio tipo = buscarParaModificar(id);
        if (pedido.categoriaId() != null && !pedido.categoriaId().equals(tipo.getCategoria().getId())) {
            throw new NegocioException(HttpStatus.BAD_REQUEST, "VALIDACION", CATEGORIA_NO_EDITABLE,
                    Map.of("categoriaId", CATEGORIA_NO_EDITABLE));
        }
        verificarNombreLibre(pedido.nombre(), tipo);
        tipo.actualizar(pedido.nombre(), pedido.fotosAntesMinimas(), pedido.fotosDespuesMinimas(), pedido.aItems());
        return TipoServicioResponse.de(guardar(tipo));
    }

    /** Baja lógica; si ya estaba de baja no cambia nada. El tipo se carga bloqueado, como en {@link #editar}. */
    @Transactional
    public void darDeBaja(UUID id) {
        buscarParaModificar(id).darDeBaja();
    }

    /**
     * Un tipo nuevo, activo, en la misma categoría, con las mismas fotos mínimas y los mismos ítems. El nombre sigue las
     * reglas de crear, y por eso la categoría también tiene que estar activa (409 CATEGORIA_INACTIVA), verificada con la
     * categoría bloqueada como en {@link #crear} (S3).
     */
    @Transactional
    public TipoServicioResponse clonar(UUID id, ClonarTipoServicioRequest pedido) {
        TipoServicio original = buscarTipo(id);
        verificarCategoriaActiva(categorias.buscarParaModificar(original.getCategoria().getId()));
        TipoServicio clon = original.clonar(pedido.nombre());
        verificarNombreLibre(pedido.nombre(), clon);
        return TipoServicioResponse.de(guardar(clon));
    }

    private static void verificarCategoriaActiva(Categoria categoria) {
        if (!categoria.isActivo()) {
            throw new NegocioException(HttpStatus.CONFLICT, "CATEGORIA_INACTIVA", "La categoría está dada de baja.");
        }
    }

    /** El nombre es único entre los tipos activos de la categoría: solo cuenta si {@code tipo} está activo. */
    private void verificarNombreLibre(String nombre, TipoServicio tipo) {
        if (tipo.isActivo()
                && tipos.existeOtroActivoConNombre(tipo.getCategoria().getId(), nombre, tipo.getId())) {
            throw nombreDuplicado();
        }
    }

    /**
     * Si dos pedidos con el mismo nombre en la misma categoría llegan a la vez, ambos pasan
     * {@link #verificarNombreLibre} y la base rechaza el segundo por el índice único: se responde el mismo 409.
     */
    private TipoServicio guardar(TipoServicio tipo) {
        try {
            return tipos.saveAndFlush(tipo);
        } catch (DataIntegrityViolationException ex) {
            if (violaIndiceNombre(ex)) {
                throw nombreDuplicado();
            }
            throw ex;
        }
    }

    private static boolean violaIndiceNombre(Throwable ex) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            if (t.getMessage() != null && t.getMessage().contains(INDICE_NOMBRE_UNICO)) {
                return true;
            }
        }
        return false;
    }

    private static NegocioException nombreDuplicado() {
        return new NegocioException(HttpStatus.CONFLICT, "TIPO_SERVICIO_DUPLICADO",
                "Ya existe un tipo de servicio con ese nombre en la categoría.");
    }

    private TipoServicio buscarTipo(UUID id) {
        return tipos.findById(id).orElseThrow(TipoServicioService::tipoNoEncontrado);
    }

    /**
     * Carga el tipo bloqueado para {@link #editar} y {@link #darDeBaja}. Si otra transacción retiene el bloqueo más de
     * 5 s, responde 409 TIPO_SERVICIO_OCUPADO en lugar de 500, como CATEGORIA_OCUPADA en CU-13. El código y el mensaje
     * no están en el issue #14.
     */
    private TipoServicio buscarParaModificar(UUID id) {
        try {
            return tipos.buscarParaModificar(id).orElseThrow(TipoServicioService::tipoNoEncontrado);
        } catch (CannotAcquireLockException ex) {
            log.warn("Venció la espera del bloqueo del tipo de servicio {}", id, ex);
            throw new NegocioException(HttpStatus.CONFLICT, "TIPO_SERVICIO_OCUPADO",
                    "El tipo de servicio está siendo modificado por otra persona. Intenta nuevamente.");
        }
    }

    private static NegocioException tipoNoEncontrado() {
        return new NegocioException(HttpStatus.NOT_FOUND, "TIPO_SERVICIO_NO_ENCONTRADO",
                "El tipo de servicio no existe.");
    }
}
