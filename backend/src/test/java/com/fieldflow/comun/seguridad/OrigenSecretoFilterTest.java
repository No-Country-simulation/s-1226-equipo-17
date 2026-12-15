package com.fieldflow.comun.seguridad;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import com.fieldflow.comun.config.FieldflowProperties.OrigenSecreto;

class OrigenSecretoFilterTest {

    private final OrigenSecretoFilter filtro =
            new OrigenSecretoFilter(new OrigenSecreto("X-Origen-Cloudflare", "secreto"));

    @Test
    void rechazaPedidoSinEncabezado() throws Exception {
        MockHttpServletResponse respuesta = ejecutar(pedido("/api/ordenes"));
        assertThat(respuesta.getStatus()).isEqualTo(403);
        assertThat(respuesta.getContentAsString()).contains("SIN_PERMISO");
    }

    @Test
    void dejaPasarPedidoConEncabezadoCorrecto() throws Exception {
        MockHttpServletRequest pedido = pedido("/api/ordenes");
        pedido.addHeader("X-Origen-Cloudflare", "secreto");
        assertThat(ejecutar(pedido).getStatus()).isEqualTo(200);
    }

    @Test
    void dejaLibreElHealthCheck() throws Exception {
        assertThat(ejecutar(pedido("/actuator/health")).getStatus()).isEqualTo(200);
    }

    @Test
    void noFiltraSiNoHaySecretoConfigurado() throws Exception {
        OrigenSecretoFilter inactivo = new OrigenSecretoFilter(new OrigenSecreto("X-Origen-Cloudflare", ""));
        MockHttpServletResponse respuesta = new MockHttpServletResponse();
        inactivo.doFilter(pedido("/api/ordenes"), respuesta, new MockFilterChain());
        assertThat(respuesta.getStatus()).isEqualTo(200);
    }

    private MockHttpServletRequest pedido(String uri) {
        MockHttpServletRequest pedido = new MockHttpServletRequest("GET", uri);
        pedido.setRequestURI(uri);
        return pedido;
    }

    private MockHttpServletResponse ejecutar(MockHttpServletRequest pedido) throws Exception {
        MockHttpServletResponse respuesta = new MockHttpServletResponse();
        filtro.doFilter(pedido, respuesta, new MockFilterChain());
        return respuesta;
    }
}
