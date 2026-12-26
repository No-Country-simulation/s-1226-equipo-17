package com.fieldflow.catalogo;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fieldflow.catalogo.dto.AtributoRequest;
import com.fieldflow.catalogo.dto.CategoriaRequest;
import com.fieldflow.catalogo.dto.CategoriaResponse;
import com.fieldflow.catalogo.dto.CategoriaResumenResponse;
import com.fieldflow.comun.error.NegocioException;
import com.fieldflow.comun.paginacion.PaginaRequest;
import com.fieldflow.comun.paginacion.PaginaResponse;

/** CU-13: alta, edición, consulta, listado y baja lógica de categorías con sus datos de equipo. */
@Service
public class CategoriaService {

    private static final Logger log = LoggerFactory.getLogger(CategoriaService.class);

    private static final Sort POR_NOMBRE = Sort.by(Sort.Order.asc("nombre").ignoreCase(), Sort.Order.asc("id"));

    /** Índice único de V4 sobre lower(nombre) de las categorías activas. */
    static final String INDICE_NOMBRE_UNICO = "categorias_nombre_activo_unico";

    private final CategoriaRepository categorias;

    public CategoriaService(CategoriaRepository categorias) {
        this.categorias = categorias;
    }

    /** {@code texto} busca dentro del nombre sin distinguir mayúsculas; vacío lista todas. */
    @Transactional(readOnly = true)
    public PaginaResponse<CategoriaResumenResponse> listar(String texto, boolean activo, PaginaRequest pagina) {
        return PaginaResponse.de(categorias.buscar(activo, patron(texto), pagina.aPageRequest(POR_NOMBRE)),
                c -> CategoriaResumenResponse.de(c, equiposActivos(c.getId())));
    }

    @Transactional(readOnly = true)
    public CategoriaResponse consultar(UUID id) {
        return CategoriaResponse.de(buscarCategoria(id));
    }

    @Transactional
    public CategoriaResponse crear(CategoriaRequest pedido) {
        Categoria categoria = new Categoria(pedido.nombre(), definiciones(pedido));
        verificarNombreLibre(pedido.nombre(), categoria);
        return CategoriaResponse.de(guardar(categoria));
    }

    /**
     * PUT reemplaza el nombre y la lista de datos ({@link Categoria#actualizar}); el estado no se toca. El nombre se
     * verifica antes de cambiar la entidad: la consulta vaciaría los cambios a la base y chocaría con el índice
     * único. Si algo falla, la transacción se deshace y no cambia nada. La categoría se carga bloqueada: una edición
     * o baja simultánea de la misma categoría espera a que esta termine.
     */
    @Transactional
    public CategoriaResponse editar(UUID id, CategoriaRequest pedido) {
        Categoria categoria = buscarParaModificar(id);
        verificarNombreLibre(pedido.nombre(), categoria);
        categoria.actualizar(pedido.nombre(), definiciones(pedido));
        return CategoriaResponse.de(guardar(categoria));
    }

    /**
     * Si dos pedidos con el mismo nombre llegan a la vez, ambos pasan {@link #verificarNombreLibre} y la base rechaza
     * el segundo por el índice único: se responde el mismo 409 que en el caso normal. Otros errores siguen igual.
     */
    private Categoria guardar(Categoria categoria) {
        try {
            return categorias.saveAndFlush(categoria);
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
        return new NegocioException(HttpStatus.CONFLICT, "CATEGORIA_DUPLICADA", "Ya existe una categoría con ese nombre.");
    }

    /**
     * Baja lógica; si ya estaba de baja no cambia nada. No se da de baja una categoría con equipos activos. La
     * categoría se carga bloqueada, como en {@link #editar}.
     */
    @Transactional
    public void darDeBaja(UUID id) {
        Categoria categoria = buscarParaModificar(id);
        if (equiposActivos(id) > 0) {
            throw new NegocioException(HttpStatus.CONFLICT, "CATEGORIA_CON_EQUIPOS",
                    "No se puede dar de baja: la categoría tiene equipos activos.");
        }
        categoria.darDeBaja();
    }

    /**
     * Equipos activos de la categoría. CU-04: todavía no existen los equipos, así que siempre es 0. Es el único
     * lugar a reemplazar por la consulta real (lo usan el listado y la baja).
     */
    long equiposActivos(UUID categoriaId) {
        return 0;
    }

    /** El nombre es único entre las categorías activas: solo cuenta si {@code categoria} está activa. */
    private void verificarNombreLibre(String nombre, Categoria categoria) {
        if (categoria.isActivo() && categorias.existeOtraActivaConNombre(nombre, categoria.getId())) {
            throw nombreDuplicado();
        }
    }

    private Categoria buscarCategoria(UUID id) {
        return categorias.findById(id).orElseThrow(CategoriaService::categoriaNoEncontrada);
    }

    /**
     * Carga la categoría bloqueada para {@link #editar} y {@link #darDeBaja}. Si otra transacción retiene el bloqueo
     * más que la espera máxima de {@link CategoriaRepository#buscarParaModificar}, Postgres cancela la consulta
     * ("lock timeout") y Spring lanza {@link CannotAcquireLockException}: se responde 409 CATEGORIA_OCUPADA en lugar
     * de 500. El mensaje no está en el issue #13. Se registra un WARN con la excepción original para que la
     * contención sostenida se vea en los logs.
     * <p>
     * CU-14 S3: {@link TipoServicioService} también la usa al crear y al clonar un tipo de servicio, para que el alta
     * y la baja de la categoría se esperen una a otra y el {@code activo} que se verifica sea el confirmado. Tiene que
     * llamarse dentro de una transacción: el bloqueo dura hasta que termina.
     */
    Categoria buscarParaModificar(UUID id) {
        try {
            return categorias.buscarParaModificar(id).orElseThrow(CategoriaService::categoriaNoEncontrada);
        } catch (CannotAcquireLockException ex) {
            log.warn("Venció la espera del bloqueo de la categoría {}", id, ex);
            throw new NegocioException(HttpStatus.CONFLICT, "CATEGORIA_OCUPADA",
                    "La categoría está siendo modificada por otra persona. Intenta nuevamente.");
        }
    }

    private static NegocioException categoriaNoEncontrada() {
        return new NegocioException(HttpStatus.NOT_FOUND, "CATEGORIA_NO_ENCONTRADA", "La categoría no existe.");
    }

    private static List<DefinicionAtributo> definiciones(CategoriaRequest pedido) {
        return pedido.atributos().stream().map(CategoriaService::definicion).toList();
    }

    private static DefinicionAtributo definicion(AtributoRequest a) {
        return new DefinicionAtributo(a.id(), a.nombre(), a.tipo(), a.unidad(), a.opciones(), a.obligatorio());
    }

    /**
     * Texto en minúsculas con % y _ escapados, para buscar "contiene" sin distinguir mayúsculas. También lo usa
     * {@link TipoServicioService#listar} (CU-14).
     */
    static String patron(String texto) {
        if (texto == null || texto.isBlank()) {
            return "%";
        }
        String escapado = texto.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + escapado + "%";
    }
}
