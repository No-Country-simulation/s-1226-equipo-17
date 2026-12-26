package com.fieldflow.catalogo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.fieldflow.TestcontainersConfiguration;
import com.fieldflow.auth.Rol;
import com.fieldflow.auth.Usuario;
import com.fieldflow.auth.UsuarioRepository;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Criterios de aceptación de backend de CU-14 (issue #14), marcados con {@code CA:}. Quedan fuera los que dependen de
 * las OT (CU-06): "las OT abiertas conservan su checklist anterior y las que se creen incluyen el ítem nuevo" y "si se
 * envía el id de un tipo dado de baja al crear una OT, 409 TIPO_SERVICIO_INACTIVO". De esos se prueba la parte que
 * existe: la edición reemplaza la lista y el tipo dado de baja no aparece en la lista por defecto. Cada test empieza
 * con sus propias categorías y sin otros tipos de servicio que los de ejemplo ({@link TiposServicioDeEjemplo}), que
 * están en otras categorías.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class TipoServicioIntegrationTest {

    private static final String PASSWORD = "secreto-123";
    private static final String RUTA = "/api/tipos-servicio";
    private static final Set<String> FORMA_TIPO = Set.of("id", "nombre", "categoria", "fotosAntesMinimas",
            "fotosDespuesMinimas", "activo", "items");
    private static final Set<String> FORMA_ITEM =
            Set.of("posicion", "texto", "tipoRespuesta", "opciones", "unidad", "obligatorio");
    private static final Set<String> FORMA_ELEMENTO_LISTA = Set.of("id", "nombre", "categoria",
            "fotosAntesMinimas", "fotosDespuesMinimas", "cantidadItems", "activo");
    private static final List<String> ESTADOS = List.of("Bueno", "Regular", "Malo");

    private static final String MSJ_ITEMS = "El checklist necesita entre 1 y 50 ítems.";
    private static final String MSJ_OPCIONES =
            "Una lista necesita entre 2 y 20 opciones distintas, de hasta 60 caracteres.";
    private static final String MSJ_FOTOS_ANTES = "Las fotos mínimas de antes deben estar entre 1 y 5.";
    private static final String MSJ_FOTOS_DESPUES = "Las fotos mínimas de después deben estar entre 1 y 5.";

    @Autowired
    MockMvc mvc;
    @Autowired
    UsuarioRepository usuarios;
    @Autowired
    PasswordEncoder passwordEncoder;
    @Autowired
    JdbcTemplate jdbc;

    private final ObjectMapper json = new ObjectMapper();

    private String tokenAdmin;
    private String maquinaria;
    private String climatizacion;

    @BeforeEach
    void cargarDatos() throws Exception {
        limpiar();
        usuarios.deleteAll();
        usuarios.save(new Usuario("Beto Admin", "beto@empresa.com", passwordEncoder.encode(PASSWORD), Rol.ADMIN));
        usuarios.save(new Usuario("Ana Pérez", "ana@empresa.com", passwordEncoder.encode(PASSWORD), Rol.TECNICO));
        tokenAdmin = tokenDe("beto@empresa.com");
        maquinaria = crearCategoria("Maquinaria de prueba");
        climatizacion = crearCategoria("Climatización de prueba");
    }

    @AfterEach
    void limpiar() {
        TiposServicioDeEjemplo.borrarLosDemas(jdbc);
        CategoriasDeEjemplo.borrarLasDemas(jdbc);
        TiposServicioDeEjemplo.restaurar(jdbc);
        CategoriasDeEjemplo.restaurar(jdbc);
    }

    private String tokenDe(String email) throws Exception {
        MvcResult r = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", email, "password", PASSWORD))))
                .andExpect(status().isOk()).andReturn();
        return json.readTree(r.getResponse().getContentAsString()).get("token").asString();
    }

    private String crearCategoria(String nombre) throws Exception {
        return leer(conAdmin(post("/api/categorias"), Map.of("nombre", nombre)).andExpect(status().isCreated()))
                .get("id").asString();
    }

    // --- Cuerpos ---

    private static Map<String, Object> item(String texto, String tipo, List<String> opciones, String unidad,
            Object obligatorio) {
        Map<String, Object> i = new LinkedHashMap<>();
        i.put("texto", texto);
        i.put("tipoRespuesta", tipo);
        i.put("opciones", opciones);
        i.put("unidad", unidad);
        i.put("obligatorio", obligatorio);
        return i;
    }

    private static Map<String, Object> filtro() {
        return item("¿El filtro de aire está limpio?", "SI_NO", null, null, true);
    }

    private static Map<String, Object> presion() {
        return item("Presión de aceite", "NUMERO", null, "psi", true);
    }

    private static Map<String, Object> correas() {
        return item("Estado de las correas", "OPCION", ESTADOS, null, true);
    }

    private static Map<String, Object> serie() {
        return item("Número de serie del filtro instalado", "TEXTO", null, null, false);
    }

    private static List<Map<String, Object>> itemsNumerados(int cantidad) {
        List<Map<String, Object>> items = new ArrayList<>();
        for (int i = 1; i <= cantidad; i++) {
            items.add(item("Ítem " + i, "SI_NO", null, null, true));
        }
        return items;
    }

    private static Map<String, Object> tipo(String categoriaId, String nombre, Object fotosAntes,
            Object fotosDespues, List<?> items) {
        Map<String, Object> t = new LinkedHashMap<>();
        t.put("categoriaId", categoriaId);
        t.put("nombre", nombre);
        t.put("fotosAntesMinimas", fotosAntes);
        t.put("fotosDespuesMinimas", fotosDespues);
        t.put("items", items);
        return t;
    }

    @SafeVarargs
    private static Map<String, Object> tipo(String categoriaId, String nombre, Map<String, Object>... items) {
        return tipo(categoriaId, nombre, 1, 1, Arrays.asList(items));
    }

    /** El cuerpo de editar: sin categoriaId. */
    @SafeVarargs
    private static Map<String, Object> edicion(String nombre, Map<String, Object>... items) {
        Map<String, Object> t = tipo(null, nombre, items);
        t.remove("categoriaId");
        return t;
    }

    // --- Pedidos ---

    private ResultActions conAdmin(MockHttpServletRequestBuilder pedido) throws Exception {
        return mvc.perform(pedido.header("Authorization", "Bearer " + tokenAdmin));
    }

    private ResultActions conAdmin(MockHttpServletRequestBuilder pedido, Object cuerpo) throws Exception {
        return conAdmin(pedido.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(cuerpo)));
    }

    private JsonNode leer(ResultActions r) throws Exception {
        return json.readTree(r.andReturn().getResponse().getContentAsString());
    }

    private JsonNode crear(Map<String, Object> cuerpo) throws Exception {
        return leer(conAdmin(post(RUTA), cuerpo).andExpect(status().isCreated()));
    }

    private JsonNode consultar(String id) throws Exception {
        return leer(conAdmin(get(RUTA + "/" + id)).andExpect(status().isOk()));
    }

    private JsonNode listar(String consulta) throws Exception {
        return leer(conAdmin(get(RUTA + consulta)).andExpect(status().isOk()));
    }

    private static Set<String> campos(JsonNode nodo) {
        return Set.copyOf(nodo.propertyNames());
    }

    private static List<String> textos(JsonNode tipo) {
        return tipo.get("items").valueStream().map(n -> n.get("texto").asString()).toList();
    }

    private static List<String> nombresEnLista(JsonNode pagina) {
        return pagina.get("contenido").valueStream().map(n -> n.get("nombre").asString()).toList();
    }

    /** Sin contar los tipos de servicio de ejemplo. */
    private long cantidadTipos() {
        return jdbc.queryForObject("select count(*) from tipos_servicio where id not in ("
                + TiposServicioDeEjemplo.IDS + ")", Long.class);
    }

    private void esValidacion(ResultActions r, String campo, String mensaje) throws Exception {
        r.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION"))
                .andExpect(jsonPath("$.mensaje").value(mensaje))
                .andExpect(jsonPath("$.campos['" + campo + "']").value(mensaje));
        assertThat(campos(leer(r).get("campos"))).isEqualTo(Set.of(campo));
    }

    /** Crear con ese cuerpo da 400 en un único campo y no guarda nada. */
    private void crearEsValidacion(Map<String, Object> pedido, String campo, String mensaje) throws Exception {
        esValidacion(conAdmin(post(RUTA), pedido), campo, mensaje);
        assertThat(cantidadTipos()).isZero();
    }

    private static void esError(ResultActions r, int status, String codigo, String mensaje) throws Exception {
        r.andExpect(status().is(status))
                .andExpect(jsonPath("$.codigo").value(codigo))
                .andExpect(jsonPath("$.mensaje").value(mensaje))
                .andExpect(jsonPath("$.campos").isEmpty());
    }

    private static void esDuplicado(ResultActions r) throws Exception {
        esError(r, 409, "TIPO_SERVICIO_DUPLICADO", "Ya existe un tipo de servicio con ese nombre en la categoría.");
    }

    private static void esNoEncontrado(ResultActions r) throws Exception {
        esError(r, 404, "TIPO_SERVICIO_NO_ENCONTRADO", "El tipo de servicio no existe.");
    }

    // --- Crear ---

    /**
     * CA: categoría activa, nombre válido y un ítem válido → 201 con los ítems en el orden enviado y las fotos
     * mínimas como se indicaron. Location y la forma del issue.
     */
    @Test
    void crearValidoDa201ConLosItemsEnOrdenYLasFotosIndicadas() throws Exception {
        ResultActions r = conAdmin(post(RUTA), tipo(maquinaria, " Mantenimiento preventivo 250 h ", 2, 3,
                List.of(filtro(), presion(), correas(), serie())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Mantenimiento preventivo 250 h"))
                .andExpect(jsonPath("$.categoria.id").value(maquinaria))
                .andExpect(jsonPath("$.categoria.nombre").value("Maquinaria de prueba"))
                .andExpect(jsonPath("$.fotosAntesMinimas").value(2))
                .andExpect(jsonPath("$.fotosDespuesMinimas").value(3))
                .andExpect(jsonPath("$.activo").value(true))
                .andExpect(jsonPath("$.items[0].posicion").value(1))
                .andExpect(jsonPath("$.items[0].texto").value("¿El filtro de aire está limpio?"))
                .andExpect(jsonPath("$.items[0].tipoRespuesta").value("SI_NO"))
                .andExpect(jsonPath("$.items[0].obligatorio").value(true))
                .andExpect(jsonPath("$.items[1].posicion").value(2))
                .andExpect(jsonPath("$.items[1].tipoRespuesta").value("NUMERO"))
                .andExpect(jsonPath("$.items[1].unidad").value("psi"))
                .andExpect(jsonPath("$.items[2].posicion").value(3))
                .andExpect(jsonPath("$.items[2].tipoRespuesta").value("OPCION"))
                .andExpect(jsonPath("$.items[3].posicion").value(4))
                .andExpect(jsonPath("$.items[3].tipoRespuesta").value("TEXTO"))
                .andExpect(jsonPath("$.items[3].obligatorio").value(false));
        JsonNode creado = leer(r);
        String id = creado.get("id").asString();
        r.andExpect(header().string("Location", "/api/tipos-servicio/" + id));
        assertThat(campos(creado)).isEqualTo(FORMA_TIPO);
        assertThat(campos(creado.get("categoria"))).isEqualTo(Set.of("id", "nombre"));
        creado.get("items").forEach(i -> assertThat(campos(i)).isEqualTo(FORMA_ITEM));
        assertThat(creado.get("items").get(0).get("opciones").isNull()).isTrue();
        assertThat(creado.get("items").get(0).get("unidad").isNull()).isTrue();
        assertThat(creado.get("items").get(2).get("opciones").valueStream().map(JsonNode::asString).toList())
                .isEqualTo(ESTADOS);
        assertThat(creado.get("items").get(2).get("unidad").isNull()).isTrue();

        assertThat(consultar(id)).isEqualTo(creado);
    }

    @Test
    void crearConUnSoloItemValidoDa201() throws Exception {
        JsonNode creado = crear(tipo(maquinaria, "Inspección", filtro()));
        assertThat(textos(creado)).containsExactly("¿El filtro de aire está limpio?");
        assertThat(creado.get("fotosAntesMinimas").asInt()).isEqualTo(1);
        assertThat(creado.get("fotosDespuesMinimas").asInt()).isEqualTo(1);
    }

    @Test
    void elOrdenEnviadoEsElOrdenDelChecklist() throws Exception {
        JsonNode creado = crear(tipo(maquinaria, "Inspección", serie(), correas(), filtro()));
        assertThat(textos(creado)).containsExactly("Número de serie del filtro instalado",
                "Estado de las correas", "¿El filtro de aire está limpio?");
    }

    /** CA: categoría dada de baja → 409 CATEGORIA_INACTIVA. */
    @Test
    void crearEnCategoriaDadaDeBajaDa409CategoriaInactiva() throws Exception {
        conAdmin(delete("/api/categorias/" + maquinaria)).andExpect(status().isNoContent());
        esError(conAdmin(post(RUTA), tipo(maquinaria, "Inspección", filtro())), 409, "CATEGORIA_INACTIVA",
                "La categoría está dada de baja.");
        assertThat(cantidadTipos()).isZero();
    }

    @Test
    void crearEnCategoriaInexistenteDa404CategoriaNoEncontrada() throws Exception {
        esError(conAdmin(post(RUTA), tipo(UUID.randomUUID().toString(), "Inspección", filtro())), 404,
                "CATEGORIA_NO_ENCONTRADA", "La categoría no existe.");
        assertThat(cantidadTipos()).isZero();
    }

    @Test
    void crearSinCategoriaDa400() throws Exception {
        crearEsValidacion(tipo(null, "Inspección", filtro()), "categoriaId", "La categoría es obligatoria.");
    }

    // --- Nombre ---

    /** CA: nombre de otro tipo activo de la misma categoría (sin distinguir mayúsculas) → 409 al crear. */
    @Test
    void nombreDeOtroTipoActivoDeLaMismaCategoriaDa409AlCrear() throws Exception {
        crear(tipo(maquinaria, "Mantenimiento preventivo 250 h", filtro()));
        esDuplicado(conAdmin(post(RUTA), tipo(maquinaria, "MANTENIMIENTO PREVENTIVO 250 H", filtro())));
        esDuplicado(conAdmin(post(RUTA), tipo(maquinaria, "  mantenimiento preventivo 250 h ", filtro())));
        assertThat(cantidadTipos()).isEqualTo(1);
    }

    /** CA: nombre de otro tipo activo de la misma categoría → 409 al editar, y no cambia nada. */
    @Test
    void nombreDeOtroTipoActivoDeLaMismaCategoriaDa409AlEditarYNoCambiaNada() throws Exception {
        crear(tipo(maquinaria, "Mantenimiento preventivo 250 h", filtro()));
        JsonNode otro = crear(tipo(maquinaria, "Reparación", presion()));
        String id = otro.get("id").asString();
        esDuplicado(conAdmin(put(RUTA + "/" + id), edicion("mantenimiento PREVENTIVO 250 h", correas())));
        assertThat(consultar(id)).isEqualTo(otro);
    }

    /** CA: el mismo nombre en otra categoría → 201. */
    @Test
    void elMismoNombreEnOtraCategoriaDa201() throws Exception {
        crear(tipo(maquinaria, "Mantenimiento preventivo", filtro()));
        conAdmin(post(RUTA), tipo(climatizacion, "Mantenimiento preventivo", filtro()))
                .andExpect(status().isCreated());
        assertThat(cantidadTipos()).isEqualTo(2);
    }

    /** Verificador (L5): sin distinguir mayúsculas también con letras acentuadas y Ñ. */
    @Test
    void nombreDuplicadoConMayusculasYAcentosDa409() throws Exception {
        crear(tipo(maquinaria, "Ñandú Áé", filtro()));
        esDuplicado(conAdmin(post(RUTA), tipo(maquinaria, "ÑANDÚ áé", filtro())));
        assertThat(cantidadTipos()).isEqualTo(1);
    }

    @Test
    void elNombreDeUnTipoDadoDeBajaSePuedeUsar() throws Exception {
        String id = crear(tipo(maquinaria, "Inspección", filtro())).get("id").asString();
        conAdmin(delete(RUTA + "/" + id)).andExpect(status().isNoContent());
        conAdmin(post(RUTA), tipo(maquinaria, "inspección", filtro())).andExpect(status().isCreated());
        assertThat(cantidadTipos()).isEqualTo(2);
    }

    @Test
    void editarConSuPropioNombreConOtrasMayusculasDa200() throws Exception {
        String id = crear(tipo(maquinaria, "Inspección", filtro())).get("id").asString();
        conAdmin(put(RUTA + "/" + id), edicion("INSPECCIÓN", filtro())).andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("INSPECCIÓN"));
    }

    @Test
    void nombreVacioODe81CaracteresDa400() throws Exception {
        crearEsValidacion(tipo(maquinaria, "  ", filtro()), "nombre", "El nombre es obligatorio.");
        crearEsValidacion(tipo(maquinaria, null, filtro()), "nombre", "El nombre es obligatorio.");
        crearEsValidacion(tipo(maquinaria, "n".repeat(81), filtro()), "nombre",
                "El nombre no puede superar 80 caracteres.");
        conAdmin(post(RUTA), tipo(maquinaria, "n".repeat(80), filtro())).andExpect(status().isCreated());
    }

    // --- Fotos mínimas ---

    /** CA: fotosAntesMinimas 0 o 6 → 400 con el mensaje de la tabla. */
    @Test
    void fotosAntesMinimasCeroOSeisDa400() throws Exception {
        crearEsValidacion(tipo(maquinaria, "Inspección", 0, 1, List.of(filtro())), "fotosAntesMinimas",
                MSJ_FOTOS_ANTES);
        crearEsValidacion(tipo(maquinaria, "Inspección", 6, 1, List.of(filtro())), "fotosAntesMinimas",
                MSJ_FOTOS_ANTES);
        crearEsValidacion(tipo(maquinaria, "Inspección", null, 1, List.of(filtro())), "fotosAntesMinimas",
                MSJ_FOTOS_ANTES);
    }

    @Test
    void fotosDespuesMinimasCeroOSeisDa400() throws Exception {
        crearEsValidacion(tipo(maquinaria, "Inspección", 1, 0, List.of(filtro())), "fotosDespuesMinimas",
                MSJ_FOTOS_DESPUES);
        crearEsValidacion(tipo(maquinaria, "Inspección", 1, 6, List.of(filtro())), "fotosDespuesMinimas",
                MSJ_FOTOS_DESPUES);
        crearEsValidacion(tipo(maquinaria, "Inspección", 1, null, List.of(filtro())), "fotosDespuesMinimas",
                MSJ_FOTOS_DESPUES);
    }

    /**
     * Verificador (L5): "Entero de 1 a 5". Un decimal (aunque sea 2.0) no se redondea ni se trunca: 400 en su campo,
     * con el mensaje de la tabla, y no se guarda nada.
     */
    @Test
    void fotosMinimasDecimalesDa400() throws Exception {
        crearEsValidacion(tipo(maquinaria, "Inspección", 1.5, 1, List.of(filtro())), "fotosAntesMinimas",
                MSJ_FOTOS_ANTES);
        crearEsValidacion(tipo(maquinaria, "Inspección", 1, 1.5, List.of(filtro())), "fotosDespuesMinimas",
                MSJ_FOTOS_DESPUES);
        crearEsValidacion(tipo(maquinaria, "Inspección", 2.0, 1, List.of(filtro())), "fotosAntesMinimas",
                MSJ_FOTOS_ANTES);
    }

    /** Verificador (L5): un texto como "2" no es un entero: 400 en su campo, sin guardar nada. */
    @Test
    void fotosMinimasComoTextoOBooleanoDa400() throws Exception {
        crearEsValidacion(tipo(maquinaria, "Inspección", "2", 1, List.of(filtro())), "fotosAntesMinimas",
                MSJ_FOTOS_ANTES);
        crearEsValidacion(tipo(maquinaria, "Inspección", 1, "2", List.of(filtro())), "fotosDespuesMinimas",
                MSJ_FOTOS_DESPUES);
        crearEsValidacion(tipo(maquinaria, "Inspección", true, 1, List.of(filtro())), "fotosAntesMinimas",
                MSJ_FOTOS_ANTES);
    }

    /** Verificador (L5): "obligatorio" es true o false; 1 o "true" dan 400 en items[n].obligatorio. */
    @Test
    void obligatorioQueNoEsBooleanoDa400() throws Exception {
        crearEsValidacion(tipo(maquinaria, "Inspección", filtro(), item("Color", "TEXTO", null, null, 1)),
                "items[1].obligatorio", "Indica si el ítem es obligatorio.");
        crearEsValidacion(tipo(maquinaria, "Inspección", item("Color", "TEXTO", null, null, "true")),
                "items[0].obligatorio", "Indica si el ítem es obligatorio.");
    }

    @Test
    void editarConTiposNoEstrictosDa400YNoCambiaNada() throws Exception {
        JsonNode creado = crear(tipo(maquinaria, "Inspección", filtro()));
        String id = creado.get("id").asString();
        Map<String, Object> pedido = edicion("Inspección", filtro());
        pedido.put("fotosAntesMinimas", 3.7);
        esValidacion(conAdmin(put(RUTA + "/" + id), pedido), "fotosAntesMinimas", MSJ_FOTOS_ANTES);
        esValidacion(conAdmin(put(RUTA + "/" + id), edicion("Inspección", item("Color", "TEXTO", null, null, 0))),
                "items[0].obligatorio", "Indica si el ítem es obligatorio.");
        assertThat(consultar(id)).isEqualTo(creado);
    }

    @Test
    void fotosMinimasEnLosBordesUnoYCincoDa201() throws Exception {
        JsonNode creado = crear(tipo(maquinaria, "Inspección", 1, 5, List.of(filtro())));
        assertThat(creado.get("fotosAntesMinimas").asInt()).isEqualTo(1);
        assertThat(creado.get("fotosDespuesMinimas").asInt()).isEqualTo(5);
        creado = crear(tipo(maquinaria, "Reparación", 5, 1, List.of(filtro())));
        assertThat(creado.get("fotosAntesMinimas").asInt()).isEqualTo(5);
    }

    // --- Lista de ítems ---

    /** CA: lista sin ítems → 400 con campos.items y el mensaje. También si falta la lista. */
    @Test
    void listaSinItemsDa400EnItems() throws Exception {
        crearEsValidacion(tipo(maquinaria, "Inspección", 1, 1, List.of()), "items", MSJ_ITEMS);
        crearEsValidacion(tipo(maquinaria, "Inspección", 1, 1, null), "items", MSJ_ITEMS);
    }

    /** CA: 51 ítems → 400 con el mismo mensaje; 50 se aceptan. */
    @Test
    void cincuentaYUnItemsDa400YCincuentaSeAceptan() throws Exception {
        crearEsValidacion(tipo(maquinaria, "Inspección", 1, 1, itemsNumerados(51)), "items", MSJ_ITEMS);
        JsonNode creado = crear(tipo(maquinaria, "Inspección", 1, 1, itemsNumerados(50)));
        assertThat(creado.get("items")).hasSize(50);
        assertThat(creado.get("items").get(49).get("posicion").asInt()).isEqualTo(50);
    }

    /** CA: ítem con el texto vacío → 400 con items[n].texto. */
    @Test
    void itemConTextoVacioDa400EnItemsNTexto() throws Exception {
        crearEsValidacion(tipo(maquinaria, "Inspección", filtro(), item("  ", "SI_NO", null, null, true)),
                "items[1].texto", "El texto del ítem es obligatorio.");
        crearEsValidacion(tipo(maquinaria, "Inspección", item(null, "SI_NO", null, null, true)),
                "items[0].texto", "El texto del ítem es obligatorio.");
    }

    @Test
    void itemConTextoDe201CaracteresDa400() throws Exception {
        crearEsValidacion(tipo(maquinaria, "Inspección", item("t".repeat(201), "TEXTO", null, null, true)),
                "items[0].texto", "El texto del ítem no puede superar 200 caracteres.");
        conAdmin(post(RUTA), tipo(maquinaria, "Inspección", item("t".repeat(200), "TEXTO", null, null, true)))
                .andExpect(status().isCreated());
    }

    @Test
    void tipoDeRespuestaInvalidoOAusenteDa400() throws Exception {
        crearEsValidacion(tipo(maquinaria, "Inspección", item("Color", "COLOR", null, null, true)),
                "items[0].tipoRespuesta", "El tipo de respuesta no es válido.");
        crearEsValidacion(tipo(maquinaria, "Inspección", item("Color", null, null, null, true)),
                "items[0].tipoRespuesta", "El tipo de respuesta no es válido.");
    }

    @Test
    void obligatorioAusenteDa400() throws Exception {
        crearEsValidacion(tipo(maquinaria, "Inspección", item("Color", "TEXTO", null, null, null)),
                "items[0].obligatorio", "Indica si el ítem es obligatorio.");
    }

    /** CA: ítem OPCION con una sola opción → 400 con items[n].opciones y el mensaje de la tabla. */
    @Test
    void opcionConUnaSolaOpcionDa400EnItemsNOpciones() throws Exception {
        crearEsValidacion(tipo(maquinaria, "Inspección", filtro(),
                item("Estado de las correas", "OPCION", List.of("Bueno"), null, true)),
                "items[1].opciones", MSJ_OPCIONES);
    }

    @Test
    void opcionSinOpcionesRepetidasLargasODemasiadasDa400() throws Exception {
        crearEsValidacion(tipo(maquinaria, "Inspección", item("Estado", "OPCION", null, null, true)),
                "items[0].opciones", MSJ_OPCIONES);
        crearEsValidacion(tipo(maquinaria, "Inspección", item("Estado", "OPCION", List.of("Bueno", "BUENO"),
                null, true)), "items[0].opciones", MSJ_OPCIONES);
        crearEsValidacion(tipo(maquinaria, "Inspección", item("Estado", "OPCION", List.of("Bueno", "o".repeat(61)),
                null, true)), "items[0].opciones", MSJ_OPCIONES);
        List<String> veintiuna = new ArrayList<>();
        for (int i = 1; i <= 21; i++) {
            veintiuna.add("Opción " + i);
        }
        crearEsValidacion(tipo(maquinaria, "Inspección", item("Estado", "OPCION", veintiuna, null, true)),
                "items[0].opciones", MSJ_OPCIONES);
        conAdmin(post(RUTA), tipo(maquinaria, "Inspección", item("Estado", "OPCION", veintiuna.subList(0, 20),
                null, true))).andExpect(status().isCreated());
    }

    /** CA: ítem SI_NO con opciones → 400 "Solo los ítems de opciones llevan opciones.". */
    @Test
    void siNoConOpcionesDa400() throws Exception {
        crearEsValidacion(tipo(maquinaria, "Inspección", item("¿Limpio?", "SI_NO", List.of("Sí", "No"), null,
                true)), "items[0].opciones", "Solo los ítems de opciones llevan opciones.");
    }

    /** CA: ítem TEXTO con unidad → 400 "La unidad solo aplica a ítems numéricos.". */
    @Test
    void textoConUnidadDa400() throws Exception {
        crearEsValidacion(tipo(maquinaria, "Inspección", item("Serie", "TEXTO", null, "psi", false)),
                "items[0].unidad", "La unidad solo aplica a ítems numéricos.");
    }

    @Test
    void unidadDe21CaracteresDa400() throws Exception {
        crearEsValidacion(tipo(maquinaria, "Inspección", item("Presión", "NUMERO", null, "u".repeat(21), true)),
                "items[0].unidad", "La unidad no puede superar 20 caracteres.");
    }

    /** Mensaje que no está en el issue (señalado en el PR). */
    @Test
    void itemNuloDa400EnSuPosicion() throws Exception {
        crearEsValidacion(tipo(maquinaria, "Inspección", filtro(), null), "items[1]", "El ítem no puede estar vacío.");
    }

    // --- Editar ---

    /**
     * CA (parte que no depende de OT): editar agregando un ítem → 200 con la lista completa nueva, en el orden
     * enviado; la consulta la devuelve igual. La copia a las OT es de CU-06.
     */
    @Test
    void editarAgregandoUnItemDa200YReemplazaLaLista() throws Exception {
        JsonNode creado = crear(tipo(maquinaria, "Inspección", filtro(), presion()));
        String id = creado.get("id").asString();
        Map<String, Object> pedido = edicion("Inspección completa", filtro(), correas(), presion());
        pedido.put("fotosAntesMinimas", 2);
        pedido.put("fotosDespuesMinimas", 4);

        JsonNode editado = leer(conAdmin(put(RUTA + "/" + id), pedido).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.nombre").value("Inspección completa"))
                .andExpect(jsonPath("$.fotosAntesMinimas").value(2))
                .andExpect(jsonPath("$.fotosDespuesMinimas").value(4))
                .andExpect(jsonPath("$.categoria.id").value(maquinaria))
                .andExpect(jsonPath("$.activo").value(true)));
        assertThat(textos(editado)).containsExactly("¿El filtro de aire está limpio?", "Estado de las correas",
                "Presión de aceite");
        assertThat(editado.get("items").valueStream().map(n -> n.get("posicion").asInt()).toList())
                .containsExactly(1, 2, 3);
        assertThat(consultar(id)).isEqualTo(editado);
    }

    /** CA: cambiar la categoría de un tipo existente → 400 "La categoría no se puede cambiar.", sin cambios. */
    @Test
    void cambiarLaCategoriaDa400YNoCambiaNada() throws Exception {
        JsonNode creado = crear(tipo(maquinaria, "Inspección", filtro()));
        String id = creado.get("id").asString();
        esValidacion(conAdmin(put(RUTA + "/" + id), tipo(climatizacion, "Inspección nueva", presion())),
                "categoriaId", "La categoría no se puede cambiar.");
        assertThat(consultar(id)).isEqualTo(creado);
    }

    /** Verificador (L5): una categoría que no existe también es "otra" categoría: 400, no 404, y no cambia nada. */
    @Test
    void editarConCategoriaInexistenteDa400CategoriaNoEditable() throws Exception {
        JsonNode creado = crear(tipo(maquinaria, "Inspección", filtro()));
        String id = creado.get("id").asString();
        esValidacion(conAdmin(put(RUTA + "/" + id), tipo(UUID.randomUUID().toString(), "Inspección", filtro())),
                "categoriaId", "La categoría no se puede cambiar.");
        assertThat(consultar(id)).isEqualTo(creado);
    }

    /**
     * Verificador (L5): las claves guardadas en tipos_servicio.items (las de V7 y las que escribe la API) son
     * exactamente los componentes de ItemChecklist, también las que van en null.
     */
    @Test
    void clavesJsonbCoincidenConItemChecklist() throws Exception {
        crear(tipo(maquinaria, "Inspección", filtro(), presion(), correas(), serie()));
        List<String> claves = jdbc.queryForList("select distinct jsonb_object_keys(i) from tipos_servicio,"
                + " jsonb_array_elements(items) i order by 1", String.class);
        assertThat(claves).containsExactly("obligatorio", "opciones", "texto", "tipoRespuesta", "unidad");
        assertThat(jdbc.queryForObject("select count(*) from tipos_servicio", Long.class)).isEqualTo(4);
    }

    @Test
    void editarEnviandoLaMismaCategoriaDa200() throws Exception {
        String id = crear(tipo(maquinaria, "Inspección", filtro())).get("id").asString();
        conAdmin(put(RUTA + "/" + id), tipo(maquinaria, "Inspección nueva", presion()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.categoria.id").value(maquinaria));
    }

    @Test
    void editarConDatosInvalidosDa400YNoCambiaNada() throws Exception {
        JsonNode creado = crear(tipo(maquinaria, "Inspección", filtro()));
        String id = creado.get("id").asString();
        esValidacion(conAdmin(put(RUTA + "/" + id), edicion("Inspección")), "items", MSJ_ITEMS);
        assertThat(consultar(id)).isEqualTo(creado);
    }

    // --- Dar de baja ---

    /**
     * CA (parte que no depende de OT): un tipo dado de baja no se ofrece en la lista (activo=true por defecto). Si ya
     * estaba de baja, también 204. El 409 TIPO_SERVICIO_INACTIVO al crear una OT es de CU-06.
     */
    @Test
    void darDeBajaDa204YYaNoSeOfreceEnLaLista() throws Exception {
        String id = crear(tipo(maquinaria, "Inspección", filtro())).get("id").asString();
        crear(tipo(maquinaria, "Reparación", filtro()));

        conAdmin(delete(RUTA + "/" + id)).andExpect(status().isNoContent());
        conAdmin(delete(RUTA + "/" + id)).andExpect(status().isNoContent());

        assertThat(nombresEnLista(listar("?categoriaId=" + maquinaria))).containsExactly("Reparación");
        assertThat(nombresEnLista(listar("?categoriaId=" + maquinaria + "&activo=false")))
                .containsExactly("Inspección");
        assertThat(consultar(id).get("activo").asBoolean()).isFalse();
    }

    // --- Clonar ---

    /**
     * CA: tipo con 12 ítems, clonar con nombre válido → 201 con otro tipo de la misma categoría, activo, con los
     * mismos 12 ítems y fotos mínimas; el original no cambia.
     */
    @Test
    void clonarUnTipoDe12ItemsDa201ConLosMismosItemsYFotosYElOriginalNoCambia() throws Exception {
        List<Map<String, Object>> items = new ArrayList<>(itemsNumerados(9));
        items.add(presion());
        items.add(correas());
        items.add(serie());
        JsonNode original = crear(tipo(maquinaria, "Mantenimiento preventivo 250 h", 2, 3, items));
        String id = original.get("id").asString();

        ResultActions r = conAdmin(post(RUTA + "/" + id + "/clonaciones"),
                Map.of("nombre", "Mantenimiento preventivo 500 h"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value("Mantenimiento preventivo 500 h"))
                .andExpect(jsonPath("$.categoria.id").value(maquinaria))
                .andExpect(jsonPath("$.activo").value(true))
                .andExpect(jsonPath("$.fotosAntesMinimas").value(2))
                .andExpect(jsonPath("$.fotosDespuesMinimas").value(3));
        JsonNode clon = leer(r);
        String idClon = clon.get("id").asString();
        assertThat(idClon).isNotEqualTo(id);
        r.andExpect(header().string("Location", "/api/tipos-servicio/" + idClon));
        assertThat(campos(clon)).isEqualTo(FORMA_TIPO);
        assertThat(clon.get("items")).hasSize(12);
        assertThat(clon.get("items")).isEqualTo(original.get("items"));
        assertThat(clon.get("categoria")).isEqualTo(original.get("categoria"));

        assertThat(consultar(id)).isEqualTo(original);
        assertThat(consultar(idClon)).isEqualTo(clon);
        assertThat(cantidadTipos()).isEqualTo(2);
    }

    /** CA: clonar con un nombre repetido → 409 TIPO_SERVICIO_DUPLICADO, sin crear nada. */
    @Test
    void clonarConNombreRepetidoDa409() throws Exception {
        String id = crear(tipo(maquinaria, "Inspección", filtro())).get("id").asString();
        crear(tipo(maquinaria, "Reparación", filtro()));
        esDuplicado(conAdmin(post(RUTA + "/" + id + "/clonaciones"), Map.of("nombre", "INSPECCIÓN")));
        esDuplicado(conAdmin(post(RUTA + "/" + id + "/clonaciones"), Map.of("nombre", "reparación")));
        assertThat(cantidadTipos()).isEqualTo(2);
    }

    @Test
    void clonarConNombreInvalidoDa400() throws Exception {
        String id = crear(tipo(maquinaria, "Inspección", filtro())).get("id").asString();
        esValidacion(conAdmin(post(RUTA + "/" + id + "/clonaciones"), Map.of("nombre", " ")), "nombre",
                "El nombre es obligatorio.");
        esValidacion(conAdmin(post(RUTA + "/" + id + "/clonaciones"), Map.of("nombre", "n".repeat(81))), "nombre",
                "El nombre no puede superar 80 caracteres.");
        assertThat(cantidadTipos()).isEqualTo(1);
    }

    /** "El nombre sigue las mismas reglas que al crear": en una categoría dada de baja no se crea el clon. */
    @Test
    void clonarEnCategoriaDadaDeBajaDa409CategoriaInactiva() throws Exception {
        String id = crear(tipo(maquinaria, "Inspección", filtro())).get("id").asString();
        conAdmin(delete("/api/categorias/" + maquinaria)).andExpect(status().isNoContent());
        esError(conAdmin(post(RUTA + "/" + id + "/clonaciones"), Map.of("nombre", "Inspección 2")), 409,
                "CATEGORIA_INACTIVA", "La categoría está dada de baja.");
        assertThat(cantidadTipos()).isEqualTo(1);
    }

    // --- 404 ---

    /** CA: id inexistente al consultar, editar, dar de baja o clonar → 404 TIPO_SERVICIO_NO_ENCONTRADO. */
    @Test
    void idInexistenteDa404AlConsultarEditarDarDeBajaYClonar() throws Exception {
        String ruta = RUTA + "/" + UUID.randomUUID();
        esNoEncontrado(conAdmin(get(ruta)));
        esNoEncontrado(conAdmin(put(ruta), edicion("Inspección", filtro())));
        esNoEncontrado(conAdmin(delete(ruta)));
        esNoEncontrado(conAdmin(post(ruta + "/clonaciones"), Map.of("nombre", "Inspección")));
        assertThat(cantidadTipos()).isZero();
    }

    // --- Listar ---

    @Test
    void listarFiltraPorCategoriaTextoYActivoOrdenadoPorNombre() throws Exception {
        crear(tipo(maquinaria, "Reparación", filtro(), presion()));
        crear(tipo(maquinaria, "inspección", filtro()));
        crear(tipo(maquinaria, "Mantenimiento preventivo", 2, 3, List.of(filtro(), presion(), correas())));
        crear(tipo(climatizacion, "Mantenimiento preventivo", filtro()));

        JsonNode pagina = listar("?categoriaId=" + maquinaria);
        assertThat(nombresEnLista(pagina)).containsExactly("inspección", "Mantenimiento preventivo", "Reparación");
        assertThat(pagina.get("totalElementos").asLong()).isEqualTo(3);
        assertThat(campos(pagina)).isEqualTo(Set.of("contenido", "pagina", "tamano", "totalElementos",
                "totalPaginas"));
        JsonNode mantenimiento = pagina.get("contenido").get(1);
        assertThat(campos(mantenimiento)).isEqualTo(FORMA_ELEMENTO_LISTA);
        assertThat(mantenimiento.get("categoria").get("id").asString()).isEqualTo(maquinaria);
        assertThat(mantenimiento.get("categoria").get("nombre").asString()).isEqualTo("Maquinaria de prueba");
        assertThat(mantenimiento.get("fotosAntesMinimas").asInt()).isEqualTo(2);
        assertThat(mantenimiento.get("fotosDespuesMinimas").asInt()).isEqualTo(3);
        assertThat(mantenimiento.get("cantidadItems").asInt()).isEqualTo(3);
        assertThat(mantenimiento.get("activo").asBoolean()).isTrue();

        assertThat(nombresEnLista(listar("?categoriaId=" + maquinaria + "&texto=MANTENIMIENTO")))
                .containsExactly("Mantenimiento preventivo");
        assertThat(nombresEnLista(listar("?texto=mantenimiento preventivo&tamano=100")))
                .contains("Mantenimiento preventivo", "Mantenimiento preventivo 250 h");
        assertThat(nombresEnLista(listar("?categoriaId=" + maquinaria + "&tamano=2"))).hasSize(2);
        assertThat(nombresEnLista(listar("?categoriaId=" + maquinaria + "&activo=false"))).isEmpty();
    }

    /**
     * R4-002: la lista calcula cantidadItems en la base (jsonb_array_length) y no convierte el checklist a objetos. Un
     * tipo cuyo JSONB no se podría leer como ítems (una lista de números, que el CHECK de V6 permite) igual se lista,
     * con su cantidad.
     */
    @Test
    void listarNoDeserializaElChecklistParaContarLosItems() throws Exception {
        jdbc.update("insert into tipos_servicio (id, categoria_id, nombre, fotos_antes_minimas, fotos_despues_minimas,"
                + " items) values (?::uuid, ?::uuid, 'Solo para contar', 2, 3, '[1, 2, 3]')",
                UUID.randomUUID().toString(), maquinaria);

        JsonNode pagina = listar("?categoriaId=" + maquinaria);
        JsonNode elemento = pagina.get("contenido").get(0);
        assertThat(campos(elemento)).isEqualTo(FORMA_ELEMENTO_LISTA);
        assertThat(elemento.get("nombre").asString()).isEqualTo("Solo para contar");
        assertThat(elemento.get("cantidadItems").asInt()).isEqualTo(3);
        assertThat(elemento.get("fotosAntesMinimas").asInt()).isEqualTo(2);
        assertThat(elemento.get("fotosDespuesMinimas").asInt()).isEqualTo(3);
        assertThat(elemento.get("categoria").get("nombre").asString()).isEqualTo("Maquinaria de prueba");
    }

    @Test
    void listarConParametrosInvalidosDa400() throws Exception {
        esValidacion(conAdmin(get(RUTA + "?tamano=101")), "tamano", "El tamaño de página debe estar entre 1 y 100.");
        esValidacion(conAdmin(get(RUTA + "?categoriaId=abc")), "categoriaId", "El valor no es válido.");
    }

    // --- 401 y 403 ---

    /** CA: un técnico con sesión recibe 403 SIN_PERMISO en cualquier ruta de tipos de servicio. */
    @Test
    void tecnicoConSesionRecibe403EnCualquierRuta() throws Exception {
        String id = crear(tipo(maquinaria, "Inspección", filtro())).get("id").asString();
        String token = tokenDe("ana@empresa.com");
        String cuerpo = json.writeValueAsString(tipo(maquinaria, "Otro", filtro()));
        List<MockHttpServletRequestBuilder> pedidos = List.of(get(RUTA), get(RUTA + "/" + id),
                post(RUTA).contentType(MediaType.APPLICATION_JSON).content(cuerpo),
                put(RUTA + "/" + id).contentType(MediaType.APPLICATION_JSON).content(cuerpo),
                delete(RUTA + "/" + id),
                post(RUTA + "/" + id + "/clonaciones").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Clon\"}"));
        for (MockHttpServletRequestBuilder pedido : pedidos) {
            esError(mvc.perform(pedido.header("Authorization", "Bearer " + token)), 403, "SIN_PERMISO",
                    "No tienes permiso para esta acción.");
        }
        assertThat(cantidadTipos()).isEqualTo(1);
        assertThat(consultar(id).get("activo").asBoolean()).isTrue();
    }

    @Test
    void sinTokenDa401EnCualquierRuta() throws Exception {
        String id = UUID.randomUUID().toString();
        List<MockHttpServletRequestBuilder> pedidos = List.of(get(RUTA), get(RUTA + "/" + id),
                post(RUTA).contentType(MediaType.APPLICATION_JSON).content("{}"),
                put(RUTA + "/" + id).contentType(MediaType.APPLICATION_JSON).content("{}"),
                delete(RUTA + "/" + id),
                post(RUTA + "/" + id + "/clonaciones").contentType(MediaType.APPLICATION_JSON).content("{}"));
        for (MockHttpServletRequestBuilder pedido : pedidos) {
            esError(mvc.perform(pedido), 401, "NO_AUTENTICADO", "Tu sesión no es válida o venció.");
        }
    }
}
