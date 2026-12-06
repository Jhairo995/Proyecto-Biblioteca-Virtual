package com.example.ejemplodemo.controller.escritor;

import com.example.ejemplodemo.Service.CategoriaService;
import com.example.ejemplodemo.Service.ConsejosEscritor;
import com.example.ejemplodemo.Service.EstadisticasService;
import com.example.ejemplodemo.Service.LibroService;
import com.example.ejemplodemo.Service.LibroService.DatosLibro;
import com.example.ejemplodemo.Service.MetaService;
import com.example.ejemplodemo.controller.ArchivoPdf;
import com.example.ejemplodemo.dto.estadisticas.Logro;
import com.example.ejemplodemo.dto.estadisticas.Metricas;
import com.example.ejemplodemo.dto.estadisticas.MetricasLibro;
import com.example.ejemplodemo.dto.estadisticas.Periodo;
import com.example.ejemplodemo.dto.estadisticas.ProgresoMeta;
import com.example.ejemplodemo.dto.estadisticas.PuestoRanking;
import com.example.ejemplodemo.model.EstadoLibro;
import com.example.ejemplodemo.model.Libro;
import com.example.ejemplodemo.model.NivelCuenta;
import com.example.ejemplodemo.model.Usuario;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.stream.Collectors;

// Panel del escritor: resumen, sus libros y publicación de nuevos libros
@Controller
@RequestMapping("/escritor")
public class EscritorController {

    private static final int RECIENTES = 5;
    private static final int TOP_RANKING = 5;
    private static final int METAS_RESUMEN = 3;
    private static final int MEJORES_LIBROS = 3;
    private static final String VISTA_PUBLICAR = "escritor/publicar";

    private final LibroService libroService;
    private final CategoriaService categoriaService;
    private final EstadisticasService estadisticasService;
    private final MetaService metaService;

    public EscritorController(LibroService libroService,
                              CategoriaService categoriaService,
                              EstadisticasService estadisticasService,
                              MetaService metaService) {
        this.libroService = libroService;
        this.categoriaService = categoriaService;
        this.estadisticasService = estadisticasService;
        this.metaService = metaService;
    }

    @GetMapping
    public String resumen(@ModelAttribute(name = "usuarioActual", binding = false) Usuario escritor, Model model) {
        Long id = escritor.getId();
        List<Libro> libros = libroService.librosDeEscritor(escritor);
        long publicados = contar(libros, EstadoLibro.APROBADO);
        Metricas historico = estadisticasService.historico(id);
        List<MetricasLibro> rendimiento = estadisticasService.rendimiento(libros, Periodo.HISTORICO, id);
        List<PuestoRanking> ranking = estadisticasService.rankingEscritores(Periodo.HISTORICO);
        PuestoRanking puesto = estadisticasService.puestoDe(ranking, escritor).orElse(null);
        OptionalLong puntos = puesto == null ? OptionalLong.empty() : estadisticasService.puntosParaSubir(ranking, puesto);
        List<ProgresoMeta> metas = metaService.progreso(escritor, MetaService.valores(historico, publicados));
        List<Logro> logros = estadisticasService.logros(historico, publicados, puesto);

        model.addAttribute("resumen", estadisticasService.resumen(Periodo.MES, id));
        model.addAttribute("serie", estadisticasService.actividad(Periodo.MES.getDias(), id));
        model.addAttribute("historico", historico);
        model.addAttribute("totalLibros", libros.size());
        model.addAttribute("publicados", publicados);
        model.addAttribute("enRevision", contar(libros, EstadoLibro.PENDIENTE));
        model.addAttribute("rechazados", contar(libros, EstadoLibro.RECHAZADO));
        model.addAttribute("recientes", libros.stream().limit(RECIENTES).toList());
        model.addAttribute("mejores", rendimiento.stream()
                .filter(fila -> !fila.metricas().sinActividad()).limit(MEJORES_LIBROS).toList());
        model.addAttribute("ranking", ranking.stream().limit(TOP_RANKING).toList());
        model.addAttribute("totalEscritores", ranking.size());
        model.addAttribute("puesto", puesto);
        model.addAttribute("puntosParaSubir", puntos.isPresent() ? puntos.getAsLong() : null);
        model.addAttribute("metas", metas.stream().limit(METAS_RESUMEN).toList());
        model.addAttribute("totalMetas", metas.size());
        model.addAttribute("logros", logros);
        model.addAttribute("logrosDesbloqueados", logros.stream().filter(Logro::desbloqueado).count());
        model.addAttribute("consejos", ConsejosEscritor.generar(libros, puesto, puntos, !metas.isEmpty()));
        return "escritor/resumen";
    }

    @GetMapping("/libros")
    public String libros(@ModelAttribute(name = "usuarioActual", binding = false) Usuario escritor,
                         @RequestParam(required = false) String estado, Model model) {
        List<Libro> libros = libroService.librosDeEscritor(escritor);
        EstadoLibro filtro = estadoDesde(estado);
        Map<String, Long> conteos = libros.stream()
                .collect(Collectors.groupingBy(libro -> libro.getEstado().name(), Collectors.counting()));

        model.addAttribute("libros", filtro == null ? libros
                : libros.stream().filter(libro -> libro.getEstado() == filtro).toList());
        model.addAttribute("totalLibros", libros.size());
        model.addAttribute("conteos", conteos);
        model.addAttribute("estadoFiltro", filtro);
        model.addAttribute("metricas", estadisticasService.metricasHistoricas(escritor.getId()));
        return "escritor/libros";
    }

    @GetMapping("/publicar")
    public String formularioPublicar(Model model) {
        return formulario(model);
    }

    @PostMapping("/libros")
    public String publicar(@ModelAttribute(name = "usuarioActual", binding = false) Usuario escritor,
                           @RequestParam String titulo,
                           @RequestParam(required = false) String descripcion,
                           @RequestParam(required = false) Long categoria,
                           @RequestParam(required = false) String idioma,
                           @RequestParam(defaultValue = "GRATUITO") NivelCuenta nivelAcceso,
                           @RequestParam("archivo") MultipartFile archivo,
                           Model model, RedirectAttributes redirect) {
        DatosLibro datos = new DatosLibro(titulo, descripcion, categoria, idioma, nivelAcceso);
        try {
            Libro libro = libroService.registrarLibro(datos, archivo, escritor);
            redirect.addFlashAttribute("exito",
                    "«" + libro.getTitulo() + "» se envió a revisión. Un administrador debe aprobarlo para publicarlo.");
            return "redirect:/escritor/libros";
        } catch (IllegalArgumentException e) {
            // Se vuelve a mostrar el formulario con lo que el escritor ya había escrito (el PDF debe elegirse otra vez)
            model.addAttribute("error", e.getMessage());
            model.addAttribute("valores", datos);
            return formulario(model);
        }
    }

    // El escritor solo puede ver los archivos de sus propios libros
    @GetMapping("/libros/{id}/archivo")
    public ResponseEntity<Resource> verArchivo(@ModelAttribute(name = "usuarioActual", binding = false) Usuario escritor,
                                               @PathVariable Long id) {
        Libro libro = libroService.buscar(id);
        if (libro.getEscritor() == null || !Objects.equals(libro.getEscritor().getId(), escritor.getId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Libro no encontrado.");
        }
        return ArchivoPdf.enLinea(libroService.archivoDe(libro), libro.getId());
    }

    private String formulario(Model model) {
        model.addAttribute("categorias", categoriaService.listarActivas());
        model.addAttribute("niveles", NivelCuenta.values());
        return VISTA_PUBLICAR;
    }

    // Un filtro desconocido (?estado=xyz) muestra todos los libros
    private static EstadoLibro estadoDesde(String estado) {
        return Arrays.stream(EstadoLibro.values())
                .filter(valor -> valor.name().equalsIgnoreCase(estado))
                .findFirst()
                .orElse(null);
    }

    private static long contar(List<Libro> libros, EstadoLibro estado) {
        return libros.stream().filter(libro -> libro.getEstado() == estado).count();
    }
}
