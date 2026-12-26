package com.fieldflow.catalogo;

import java.net.URI;
import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.fieldflow.catalogo.dto.ClonarTipoServicioRequest;
import com.fieldflow.catalogo.dto.TipoServicioRequest;
import com.fieldflow.catalogo.dto.TipoServicioResponse;
import com.fieldflow.catalogo.dto.TipoServicioResumenResponse;
import com.fieldflow.comun.paginacion.PaginaRequest;
import com.fieldflow.comun.paginacion.PaginaResponse;

import jakarta.validation.Valid;
import jakarta.validation.groups.Default;

/** CU-14. Solo ADMIN: SeguridadConfig restringe /api/** a ese rol. */
@RestController
@RequestMapping("/api/tipos-servicio")
public class TipoServicioController {

    private final TipoServicioService tipos;

    public TipoServicioController(TipoServicioService tipos) {
        this.tipos = tipos;
    }

    @GetMapping
    public PaginaResponse<TipoServicioResumenResponse> listar(@RequestParam(required = false) UUID categoriaId,
            @RequestParam(required = false) String texto, @RequestParam(defaultValue = "true") boolean activo,
            @Valid @ModelAttribute PaginaRequest pagina) {
        return tipos.listar(categoriaId, texto, activo, pagina);
    }

    @GetMapping("/{id}")
    public TipoServicioResponse consultar(@PathVariable UUID id) {
        return tipos.consultar(id);
    }

    @PostMapping
    public ResponseEntity<TipoServicioResponse> crear(
            @Validated({ Default.class, TipoServicioRequest.AlCrear.class }) @RequestBody TipoServicioRequest pedido) {
        return creado(tipos.crear(pedido));
    }

    @PutMapping("/{id}")
    public TipoServicioResponse editar(@PathVariable UUID id, @Valid @RequestBody TipoServicioRequest pedido) {
        return tipos.editar(id, pedido);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> darDeBaja(@PathVariable UUID id) {
        tipos.darDeBaja(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/clonaciones")
    public ResponseEntity<TipoServicioResponse> clonar(@PathVariable UUID id,
            @Valid @RequestBody ClonarTipoServicioRequest pedido) {
        return creado(tipos.clonar(id, pedido));
    }

    private static ResponseEntity<TipoServicioResponse> creado(TipoServicioResponse tipo) {
        return ResponseEntity.created(URI.create("/api/tipos-servicio/" + tipo.id())).body(tipo);
    }
}
