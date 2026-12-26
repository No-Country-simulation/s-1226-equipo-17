package com.fieldflow.catalogo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

import com.fieldflow.catalogo.dto.ClonarTipoServicioRequest;
import com.fieldflow.catalogo.dto.ItemChecklistRequest;
import com.fieldflow.catalogo.dto.TipoServicioRequest;
import com.fieldflow.comun.error.NegocioException;

/**
 * R3-001 (CU-14): dos pedidos simultáneos con el mismo nombre en la misma categoría pasan la verificación previa y la
 * base rechaza el segundo por el índice único tipos_servicio_nombre_activo_unico (V6). Ese caso también responde 409
 * TIPO_SERVICIO_DUPLICADO, no 500. Otra violación de integridad no se traduce.
 */
class TipoServicioServiceTest {

    private static final String INDICE =
            "duplicate key value violates unique constraint \"tipos_servicio_nombre_activo_unico\"";

    private final TipoServicioRepository tipos = mock(TipoServicioRepository.class);
    private final CategoriaService categorias = mock(CategoriaService.class);
    private final TipoServicioService servicio = new TipoServicioService(tipos, categorias);

    private final Categoria bombas = new Categoria("Bombas", List.of());

    private static DataIntegrityViolationException violacion(String detalle) {
        return new DataIntegrityViolationException("could not execute statement", new SQLException(detalle));
    }

    private static TipoServicioRequest pedido(UUID categoriaId, String nombre) {
        return new TipoServicioRequest(categoriaId, nombre, 1, 1,
                List.of(new ItemChecklistRequest("¿Limpio?", "SI_NO", null, null, true)));
    }

    private static void esDuplicado(Throwable ex) {
        assertThat(ex).isInstanceOf(NegocioException.class);
        NegocioException negocio = (NegocioException) ex;
        assertThat(negocio.getStatus()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(negocio.getCodigo()).isEqualTo("TIPO_SERVICIO_DUPLICADO");
        assertThat(negocio.getMessage()).isEqualTo("Ya existe un tipo de servicio con ese nombre en la categoría.");
        assertThat(negocio.getCampos()).isEmpty();
    }

    @Test
    void crearTraduceElIndiceUnicoDeNombreA409TipoServicioDuplicado() {
        when(categorias.buscarParaModificar(bombas.getId())).thenReturn(bombas);
        when(tipos.saveAndFlush(any())).thenThrow(violacion(INDICE));

        esDuplicado(catchThrowable(() -> servicio.crear(pedido(bombas.getId(), "Inspección"))));
    }

    @Test
    void editarTraduceElIndiceUnicoDeNombreA409TipoServicioDuplicado() {
        TipoServicio existente = new TipoServicio(bombas, "Vieja", 1, 1, List.of());
        when(tipos.buscarParaModificar(existente.getId())).thenReturn(Optional.of(existente));
        when(tipos.saveAndFlush(any())).thenThrow(violacion(INDICE));

        esDuplicado(catchThrowable(() -> servicio.editar(existente.getId(), pedido(null, "Nueva"))));
    }

    @Test
    void clonarTraduceElIndiceUnicoDeNombreA409TipoServicioDuplicado() {
        TipoServicio original = new TipoServicio(bombas, "Inspección", 1, 1, List.of());
        when(tipos.findById(original.getId())).thenReturn(Optional.of(original));
        when(categorias.buscarParaModificar(bombas.getId())).thenReturn(bombas);
        when(tipos.saveAndFlush(any())).thenThrow(violacion(INDICE));

        esDuplicado(catchThrowable(() -> servicio.clonar(original.getId(),
                new ClonarTipoServicioRequest("Inspección 2"))));
    }

    @Test
    void otraViolacionDeIntegridadNoSeTraduce() {
        DataIntegrityViolationException otra = violacion("violates foreign key constraint \"otra\"");
        when(categorias.buscarParaModificar(bombas.getId())).thenReturn(bombas);
        when(tipos.saveAndFlush(any())).thenThrow(otra);

        assertThat(catchThrowable(() -> servicio.crear(pedido(bombas.getId(), "Inspección")))).isSameAs(otra);
    }
}
