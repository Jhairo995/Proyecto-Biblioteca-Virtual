package com.example.ejemplodemo;

import com.example.ejemplodemo.Repository.CategoriaRepository;
import com.example.ejemplodemo.Repository.LibroRepository;
import com.example.ejemplodemo.model.Libro;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Prueba de integración: recorre el flujo completo de la aplicación con H2 y la seguridad real
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:flujo_completo;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "app.admin.password=Admin12345"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FlujoCompletoTest {

    private static final String TITULO = "Libro Flujo Integracion";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private LibroRepository libroRepository;

    @Autowired
    private CategoriaRepository categoriaRepository;

    @Test
    @DisplayName("Las páginas públicas cargan sin iniciar sesión")
    void paginasPublicas() throws Exception {
        for (String ruta : new String[]{"/", "/login", "/catalogo", "/categorias", "/suscripcion", "/ejemplo-clase"}) {
            mockMvc.perform(get(ruta)).andExpect(status().isOk());
        }
        mockMvc.perform(get("/api/inicio")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Los paneles exigen iniciar sesión")
    void panelesProtegidos() throws Exception {
        for (String ruta : new String[]{"/admin", "/escritor", "/lector"}) {
            mockMvc.perform(get(ruta)).andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/login"));
        }
    }

    @Test
    @DisplayName("El registro rechaza datos incompletos o duplicados con 400")
    void registroInvalido() throws Exception {
        registrar("Dup", "dup@correo.com", "LECTOR");

        mockMvc.perform(post("/api/auth/registro").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Sin Clave\",\"correo\":\"sinclave@correo.com\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/auth/registro").contentType(MediaType.APPLICATION_JSON)
                        .content(json("Otro", "dup@correo.com", "LECTOR")))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Escritor publica, administrador aprueba y lector agrega y lee el libro")
    void flujoPublicarAprobarLeer() throws Exception {
        registrar("Escritor Uno", "escritor@correo.com", "ESCRITOR");
        registrar("Lector Uno", "lector@correo.com", "LECTOR");

        // Escritor: publica un PDF
        MockHttpSession escritor = login("escritor@correo.com", "secreta123", "/escritor");
        mockMvc.perform(get("/escritor").session(escritor)).andExpect(status().isOk());
        MockMultipartFile pdf = new MockMultipartFile("archivo", "libro.pdf", "application/pdf", "%PDF-1.4 prueba".getBytes());
        mockMvc.perform(multipart("/escritor/libros").file(pdf).session(escritor)
                        .param("titulo", TITULO)
                        .param("descripcion", "Descripcion de prueba")
                        .param("categoria", idCategoria("Java"))
                        .param("idioma", "Español")
                        .param("nivelAcceso", "GRATUITO"))
                .andExpect(redirectedUrl("/escritor/libros"));
        mockMvc.perform(get("/escritor").session(escritor))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(TITULO)));
        mockMvc.perform(get("/escritor/libros").session(escritor))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(TITULO)));

        // Módulos del estudio del escritor
        for (String ruta : new String[]{"/escritor/publicar", "/escritor/estadisticas", "/escritor/estadisticas?periodo=todo",
                "/escritor/ranking", "/escritor/metas"}) {
            mockMvc.perform(get(ruta).session(escritor)).andExpect(status().isOk());
        }
        mockMvc.perform(post("/escritor/metas").session(escritor)
                        .param("tipo", "VISITAS")
                        .param("objetivo", "10"))
                .andExpect(redirectedUrl("/escritor/metas"))
                .andExpect(flash().attributeExists("exito"));
        mockMvc.perform(post("/escritor/metas").session(escritor)
                        .param("tipo", "VISITAS")
                        .param("objetivo", "0"))
                .andExpect(redirectedUrl("/escritor/metas"))
                .andExpect(flash().attributeExists("error"));
        // Con una meta creada, el resumen y la pantalla de metas muestran su progreso
        mockMvc.perform(get("/escritor/metas").session(escritor)).andExpect(status().isOk());
        mockMvc.perform(get("/escritor").session(escritor)).andExpect(status().isOk());

        Libro libro = libroRepository.findAll().stream()
                .filter(l -> TITULO.equals(l.getTitulo()))
                .findFirst().orElseThrow();
        mockMvc.perform(get("/escritor/libros/{id}/archivo", libro.getId()).session(escritor))
                .andExpect(status().isOk());

        // Todavía no es público
        mockMvc.perform(get("/catalogo")).andExpect(content().string(not(containsString(TITULO))));

        // Administrador: revisa y aprueba
        MockHttpSession admin = login("admin@codelibrary.com", "Admin12345", "/admin");
        mockMvc.perform(get("/admin").session(admin))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(TITULO)));
        mockMvc.perform(get("/admin/libros/{id}/archivo", libro.getId()).session(admin))
                .andExpect(status().isOk());
        mockMvc.perform(post("/admin/libros/{id}/aprobar", libro.getId()).session(admin))
                .andExpect(redirectedUrl("/admin"));

        // Catálogo público (visitante y escritor)
        mockMvc.perform(get("/catalogo")).andExpect(status().isOk())
                .andExpect(content().string(containsString(TITULO)));
        mockMvc.perform(get("/catalogo").session(escritor)).andExpect(status().isOk())
                .andExpect(content().string(containsString(TITULO)));

        // Lector: agrega a su lista, lee y abre el PDF
        MockHttpSession lector = login("lector@correo.com", "secreta123", "/lector");
        mockMvc.perform(post("/lector/lista/{id}", libro.getId()).session(lector))
                .andExpect(redirectedUrl("/lector"));
        mockMvc.perform(get("/lector").session(lector)).andExpect(status().isOk())
                .andExpect(content().string(containsString(TITULO)));
        mockMvc.perform(get("/lector/libros/{id}/leer", libro.getId()).session(lector))
                .andExpect(status().isOk());
        mockMvc.perform(get("/lector/libros/{id}/archivo", libro.getId()).session(lector))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF));
        mockMvc.perform(post("/lector/lista/{id}/quitar", libro.getId()).session(lector))
                .andExpect(redirectedUrl("/lector"));

        // Descarga: bloqueada en el plan gratuito, disponible como adjunto al pasar a Premium
        mockMvc.perform(get("/lector/libros/{id}/descargar", libro.getId()).session(lector))
                .andExpect(redirectedUrl("/suscripcion"));

        // Checkout simulado: 3 meses con 5% de descuento = S/ 33.16 al mes, S/ 99.48 en total
        mockMvc.perform(get("/suscripcion/pagar").param("meses", "3").session(lector))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("99.48")));
        // Tarjeta rechazada: no se cobra ni se activa nada
        mockMvc.perform(pagar(lector, "4000 0000 0000 0002"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("rechazó el pago")));
        mockMvc.perform(get("/lector/libros/{id}/descargar", libro.getId()).session(lector))
                .andExpect(redirectedUrl("/suscripcion"));
        // Tarjeta aprobada: comprobante con el monto y solo los últimos 4 dígitos
        String comprobante = mockMvc.perform(pagar(lector, "4242 4242 4242 4242"))
                .andExpect(redirectedUrlPattern("/suscripcion/comprobante/*"))
                .andReturn().getResponse().getRedirectedUrl();
        mockMvc.perform(get(comprobante).session(lector))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("99.48")))
                .andExpect(content().string(containsString("4242")))
                .andExpect(content().string(not(containsString("4242424242424242"))));
        mockMvc.perform(get("/suscripcion/mi-plan").session(lector))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Premium activo")));
        // Nadie más puede ver ese comprobante (el escritor lo busca dentro de su estudio)
        mockMvc.perform(get(comprobante).session(escritor)).andExpect(redirectedUrl("/escritor" + comprobante));
        mockMvc.perform(get("/escritor" + comprobante).session(escritor)).andExpect(status().isNotFound());
        mockMvc.perform(get("/admin/suscripciones").session(admin))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("99.48")));

        mockMvc.perform(get("/lector/libros/{id}/descargar", libro.getId()).session(lector))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string("Content-Disposition", containsString("attachment")));

        // La visita y la descarga aparecen en las estadísticas del escritor y del administrador
        mockMvc.perform(get("/escritor/estadisticas").session(escritor))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(TITULO)));
        mockMvc.perform(get("/escritor/ranking").session(escritor))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Escritor Uno")));
        mockMvc.perform(get("/admin/estadisticas").session(admin))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(TITULO)));
        mockMvc.perform(get("/admin/libros").session(admin)).andExpect(status().isOk());
        mockMvc.perform(get("/admin").session(admin)).andExpect(status().isOk());

        // Cada rol solo entra a su panel
        mockMvc.perform(get("/admin").session(lector)).andExpect(status().isForbidden());
        mockMvc.perform(get("/escritor").session(lector)).andExpect(status().isForbidden());
        mockMvc.perform(get("/escritor/biblioteca").session(lector)).andExpect(status().isForbidden());
        mockMvc.perform(get("/suscripcion/pagar").session(admin)).andExpect(status().isForbidden());

        // El escritor también lee, con su propio plan, pero dentro de su estudio: las pantallas públicas lo redirigen
        mockMvc.perform(get("/lector").session(escritor)).andExpect(redirectedUrl("/escritor/biblioteca"));
        mockMvc.perform(get("/lector/libros/{id}/leer", libro.getId()).session(escritor))
                .andExpect(redirectedUrl("/escritor/biblioteca/" + libro.getId() + "/leer"));
        mockMvc.perform(get("/suscripcion/mi-plan").session(escritor)).andExpect(redirectedUrl("/escritor/suscripcion"));
        mockMvc.perform(get("/suscripcion/pagar").param("meses", "3").session(escritor))
                .andExpect(redirectedUrl("/escritor/suscripcion/pagar?meses=3"));

        mockMvc.perform(get("/escritor").session(escritor))
                .andExpect(content().string(containsString("/escritor/biblioteca")))
                .andExpect(content().string(containsString("/escritor/suscripcion")));
        mockMvc.perform(post("/escritor/biblioteca/lista/{id}", libro.getId()).session(escritor))
                .andExpect(redirectedUrl("/escritor/biblioteca"))
                .andExpect(flash().attributeExists("exito"));
        mockMvc.perform(get("/escritor/biblioteca").session(escritor))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(TITULO)))
                .andExpect(content().string(containsString("/escritor/biblioteca/lista/" + libro.getId() + "/quitar")));
        mockMvc.perform(get("/escritor/biblioteca/{id}/leer", libro.getId()).session(escritor))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/lector/libros/" + libro.getId() + "/archivo")));
        mockMvc.perform(post("/escritor/biblioteca/lista/{id}/quitar", libro.getId()).session(escritor))
                .andExpect(redirectedUrl("/escritor/biblioteca"));

        // Suscripción del escritor: plan, checkout, pago y comprobante sin salir del estudio
        mockMvc.perform(get("/escritor/suscripcion").session(escritor))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Plan gratuito")));
        mockMvc.perform(get("/escritor/suscripcion/pagar").param("meses", "3").session(escritor))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("99.48")));
        mockMvc.perform(pagar("/escritor/suscripcion/pagar", escritor, "4000 0000 0000 0002"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("rechazó el pago")));
        String comprobanteEscritor = mockMvc.perform(pagar("/escritor/suscripcion/pagar", escritor, "4242 4242 4242 4242"))
                .andExpect(redirectedUrlPattern("/escritor/suscripcion/comprobante/*"))
                .andReturn().getResponse().getRedirectedUrl();
        mockMvc.perform(get(comprobanteEscritor).session(escritor))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("99.48")));
        mockMvc.perform(get("/escritor/suscripcion").session(escritor))
                .andExpect(content().string(containsString("Premium activo")));
        // El lector no ve el comprobante del escritor
        mockMvc.perform(get(comprobanteEscritor.replace("/escritor", "")).session(lector)).andExpect(status().isNotFound());

        mockMvc.perform(post("/logout").session(lector)).andExpect(redirectedUrl("/login?logout"));
    }

    @Test
    @DisplayName("Credenciales incorrectas vuelven al login con error")
    void loginInvalido() throws Exception {
        mockMvc.perform(post("/login").param("correo", "nadie@correo.com").param("contrasena", "incorrecta"))
                .andExpect(redirectedUrl("/login?error"));
    }

    // Las categorías iniciales las crea DatosIniciales al arrancar
    private String idCategoria(String nombre) {
        return String.valueOf(categoriaRepository.findByNombreIgnoreCase(nombre).orElseThrow().getId());
    }

    private void registrar(String nombre, String correo, String rol) throws Exception {
        mockMvc.perform(post("/api/auth/registro").contentType(MediaType.APPLICATION_JSON)
                        .content(json(nombre, correo, rol)))
                .andExpect(status().isCreated());
    }

    private static String json(String nombre, String correo, String rol) {
        return "{\"nombre\":\"" + nombre + "\",\"correo\":\"" + correo
                + "\",\"contrasena\":\"secreta123\",\"rol\":\"" + rol + "\"}";
    }

    // Pago de 3 meses con una tarjeta de prueba que vence dentro de 2 años
    private static MockHttpServletRequestBuilder pagar(MockHttpSession sesion, String tarjeta) {
        return pagar("/suscripcion/pagar", sesion, tarjeta);
    }

    private static MockHttpServletRequestBuilder pagar(String ruta, MockHttpSession sesion, String tarjeta) {
        String vencimiento = YearMonth.now().plusYears(2).format(DateTimeFormatter.ofPattern("MM/yy"));
        return post(ruta).session(sesion)
                .param("meses", "3")
                .param("titular", "Lector Uno")
                .param("numeroTarjeta", tarjeta)
                .param("vencimiento", vencimiento)
                .param("cvv", "123")
                .param("aceptaTerminos", "true");
    }

    private MockHttpSession login(String correo, String contrasena, String panelEsperado) throws Exception {
        MvcResult resultado = mockMvc.perform(post("/login").param("correo", correo).param("contrasena", contrasena))
                .andExpect(redirectedUrl(panelEsperado))
                .andReturn();
        return (MockHttpSession) resultado.getRequest().getSession(false);
    }
}
