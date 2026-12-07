package com.example.ejemplodemo.Service;

import com.example.ejemplodemo.Repository.ConteoEvento;
import com.example.ejemplodemo.Repository.ConteoPorId;
import com.example.ejemplodemo.Repository.EventoLibroRepository;
import com.example.ejemplodemo.Repository.LecturaRepository;
import com.example.ejemplodemo.Repository.LibroRepository;
import com.example.ejemplodemo.Repository.MarcaEvento;
import com.example.ejemplodemo.Repository.UsuarioRepository;
import com.example.ejemplodemo.dto.estadisticas.Logro;
import com.example.ejemplodemo.dto.estadisticas.Metricas;
import com.example.ejemplodemo.dto.estadisticas.MetricasLibro;
import com.example.ejemplodemo.dto.estadisticas.Periodo;
import com.example.ejemplodemo.dto.estadisticas.PuestoRanking;
import com.example.ejemplodemo.dto.estadisticas.RendimientoGrupo;
import com.example.ejemplodemo.dto.estadisticas.ResumenPeriodo;
import com.example.ejemplodemo.dto.estadisticas.SerieActividad;
import com.example.ejemplodemo.model.ColorPortada;
import com.example.ejemplodemo.model.EstadoLibro;
import com.example.ejemplodemo.model.EventoLibro;
import com.example.ejemplodemo.model.Libro;
import com.example.ejemplodemo.model.NivelCuenta;
import com.example.ejemplodemo.model.TipoAcceso;
import com.example.ejemplodemo.model.TipoEvento;
import com.example.ejemplodemo.model.Usuario;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

// Métricas de lectura: visitas, descargas, guardados en listas, rankings y logros.
// En los métodos que reciben escritorId, null significa "toda la plataforma" (panel del administrador).
@Service
public class EstadisticasService {

    // Un mismo lector que vuelve a abrir el libro dentro de esta ventana no suma otra visita (ni otra descarga)
    static final Duration VENTANA_SIN_REPETIR = Duration.ofMinutes(30);

    private static final DateTimeFormatter FORMATO_DIA = DateTimeFormatter.ofPattern("dd/MM");
    private static final int VISTA = 0;
    private static final int DESCARGA = 1;
    private static final int GUARDADO = 2;
    private static final int LECTORES = 3;

    // Orden de popularidad: puntaje descendente y, a igual puntaje, por título
    private static final Comparator<MetricasLibro> POR_POPULARIDAD =
            Comparator.comparingLong((MetricasLibro fila) -> fila.metricas().puntaje()).reversed()
                    .thenComparing(fila -> fila.libro().getTitulo(), String.CASE_INSENSITIVE_ORDER);

    private final EventoLibroRepository eventoRepository;
    private final LecturaRepository lecturaRepository;
    private final LibroRepository libroRepository;
    private final UsuarioRepository usuarioRepository;

    public EstadisticasService(EventoLibroRepository eventoRepository,
                               LecturaRepository lecturaRepository,
                               LibroRepository libroRepository,
                               UsuarioRepository usuarioRepository) {
        this.eventoRepository = eventoRepository;
        this.lecturaRepository = lecturaRepository;
        this.libroRepository = libroRepository;
        this.usuarioRepository = usuarioRepository;
    }

    // ---------- Registro de eventos ----------

    // Devuelve false si el evento no se contó porque el lector ya lo había generado hace poco
    @Transactional
    public boolean registrarVista(Libro libro, Usuario lector) {
        return registrar(libro, lector, TipoEvento.VISTA);
    }

    @Transactional
    public boolean registrarDescarga(Libro libro, Usuario lector) {
        return registrar(libro, lector, TipoEvento.DESCARGA);
    }

    private boolean registrar(Libro libro, Usuario usuario, TipoEvento tipo) {
        // Los escritores también leen: abrir o descargar sus propios libros no suma a sus métricas
        if (usuario != null && libro.getEscritor() != null && Objects.equals(libro.getEscritor().getId(), usuario.getId())) {
            return false;
        }
        LocalDateTime ahora = LocalDateTime.now();
        if (usuario != null && eventoRepository.existsByLibroAndUsuarioAndTipoAndFechaAfter(
                libro, usuario, tipo, ahora.minus(VENTANA_SIN_REPETIR))) {
            return false;
        }
        EventoLibro evento = new EventoLibro();
        evento.setLibro(libro);
        evento.setUsuario(usuario);
        evento.setTipo(tipo);
        evento.setFecha(ahora);
        eventoRepository.save(evento);
        return true;
    }

    // ---------- Métricas por libro y totales ----------

    // Métricas de cada libro con actividad en [desde, hasta)
    public Map<Long, Metricas> metricasPorLibro(LocalDateTime desde, LocalDateTime hasta, Long escritorId) {
        Map<Long, long[]> acumulado = new HashMap<>();
        for (ConteoEvento conteo : eventoRepository.contarPorLibro(desde, hasta, escritorId)) {
            int indice = conteo.getTipo() == TipoEvento.VISTA ? VISTA : DESCARGA;
            acumulado.computeIfAbsent(conteo.getId(), id -> new long[4])[indice] += conteo.getTotal();
        }
        for (ConteoPorId conteo : lecturaRepository.contarPorLibro(desde, hasta, escritorId)) {
            acumulado.computeIfAbsent(conteo.getId(), id -> new long[4])[GUARDADO] += conteo.getTotal();
        }
        for (ConteoPorId conteo : eventoRepository.contarLectoresPorLibro(desde, hasta, escritorId)) {
            acumulado.computeIfAbsent(conteo.getId(), id -> new long[4])[LECTORES] += conteo.getTotal();
        }
        Map<Long, Metricas> resultado = new HashMap<>();
        acumulado.forEach((id, valores) -> resultado.put(id, aMetricas(valores)));
        return resultado;
    }

    // Métricas acumuladas desde siempre de cada libro (columnas de las tablas)
    public Map<Long, Metricas> metricasHistoricas(Long escritorId) {
        return metricasPorLibro(Periodo.INICIO, finDeHoy(LocalDate.now()), escritorId);
    }

    // Totales en [desde, hasta); los lectores únicos se cuentan una sola vez aunque lean varios libros
    public Metricas totales(LocalDateTime desde, LocalDateTime hasta, Long escritorId) {
        Metricas suma = metricasPorLibro(desde, hasta, escritorId).values().stream()
                .reduce(Metricas.VACIAS, Metricas::sumar);
        return new Metricas(suma.vistas(), suma.descargas(), suma.guardados(),
                eventoRepository.contarLectores(desde, hasta, escritorId));
    }

    public Metricas historico(Long escritorId) {
        return totales(Periodo.INICIO, finDeHoy(LocalDate.now()), escritorId);
    }

    // Indicadores del periodo y del periodo anterior (para la tendencia)
    public ResumenPeriodo resumen(Periodo periodo, Long escritorId) {
        LocalDate hoy = LocalDate.now();
        LocalDateTime desde = periodo.desde(hoy);
        Metricas actual = totales(desde, finDeHoy(hoy), escritorId);
        Metricas anterior = periodo.esHistorico() ? null : totales(periodo.desdeAnterior(hoy), desde, escritorId);
        return new ResumenPeriodo(periodo, actual, anterior);
    }

    // Rendimiento de los libros indicados (los de un escritor), del más al menos popular; incluye los que no tienen actividad
    public List<MetricasLibro> rendimiento(List<Libro> libros, Periodo periodo, Long escritorId) {
        LocalDate hoy = LocalDate.now();
        Map<Long, Metricas> metricas = metricasPorLibro(periodo.desde(hoy), finDeHoy(hoy), escritorId);
        return libros.stream()
                .map(libro -> new MetricasLibro(libro, metricas.getOrDefault(libro.getId(), Metricas.VACIAS)))
                .sorted(POR_POPULARIDAD)
                .toList();
    }

    // Libros de toda la plataforma con actividad en el periodo, del más al menos popular
    public List<MetricasLibro> rendimientoPlataforma(Periodo periodo) {
        LocalDate hoy = LocalDate.now();
        Map<Long, Metricas> metricas = metricasPorLibro(periodo.desde(hoy), finDeHoy(hoy), null);
        if (metricas.isEmpty()) {
            return List.of();
        }
        return libroRepository.findByIdIn(metricas.keySet()).stream()
                .map(libro -> new MetricasLibro(libro, metricas.get(libro.getId())))
                .filter(fila -> !fila.metricas().sinActividad())
                .sorted(POR_POPULARIDAD)
                .toList();
    }

    // ---------- Agrupaciones ----------

    public List<RendimientoGrupo> porCategoria(List<MetricasLibro> filas) {
        Map<String, List<MetricasLibro>> grupos = filas.stream()
                .collect(Collectors.groupingBy(fila -> fila.libro().getCategoria() == null
                        ? "Sin categoría" : fila.libro().getCategoria().getNombre(), LinkedHashMap::new, Collectors.toList()));
        return conPorcentaje(grupos.entrySet().stream()
                .map(grupo -> {
                    Libro muestra = grupo.getValue().getFirst().libro();
                    String icono = muestra.getCategoria() == null ? "bi-grid" : muestra.getCategoria().getIcono();
                    return grupo(grupo.getKey(), icono, muestra.getPortada(), grupo.getValue());
                })
                .sorted(Comparator.comparingLong((RendimientoGrupo g) -> g.metricas().puntaje()).reversed())
                .toList());
    }

    // Gratuitos frente a Premium (siempre los dos grupos, aunque alguno esté vacío)
    public List<RendimientoGrupo> porAcceso(List<MetricasLibro> filas) {
        List<MetricasLibro> premium = filas.stream()
                .filter(fila -> fila.libro().getNivelAcceso() == NivelCuenta.PREMIUM).toList();
        List<MetricasLibro> gratuitos = filas.stream()
                .filter(fila -> fila.libro().getNivelAcceso() != NivelCuenta.PREMIUM).toList();
        return conPorcentaje(List.of(grupo("Gratuitos", "bi-unlock", ColorPortada.CIAN.getClase(), gratuitos),
                grupo("Premium", "bi-stars", ColorPortada.NARANJA.getClase(), premium)));
    }

    private static RendimientoGrupo grupo(String nombre, String icono, String portada, List<MetricasLibro> filas) {
        Metricas suma = filas.stream().map(MetricasLibro::metricas).reduce(Metricas.VACIAS, Metricas::sumar);
        return new RendimientoGrupo(nombre, icono, portada, filas.size(), suma, 0);
    }

    // Calcula el largo de cada barra respecto del grupo con más puntaje
    private static List<RendimientoGrupo> conPorcentaje(List<RendimientoGrupo> grupos) {
        long maximo = grupos.stream().mapToLong(g -> g.metricas().puntaje()).max().orElse(0);
        return grupos.stream()
                .map(g -> new RendimientoGrupo(g.nombre(), g.icono(), g.portada(), g.libros(), g.metricas(),
                        maximo == 0 ? 0 : (int) (g.metricas().puntaje() * 100 / maximo)))
                .toList();
    }

    // ---------- Serie diaria ----------

    // Actividad de los últimos "dias" días (hoy incluido) y visitas por día de la semana
    public SerieActividad actividad(int dias, Long escritorId) {
        LocalDate hoy = LocalDate.now();
        LocalDate inicio = hoy.minusDays(dias - 1L);
        long[] vistas = new long[dias];
        long[] descargas = new long[dias];
        long[] guardados = new long[dias];
        long[] semana = new long[7];

        for (MarcaEvento marca : eventoRepository.marcasDesde(inicio.atStartOfDay(), escritorId)) {
            LocalDate dia = marca.getFecha().toLocalDate();
            int indice = (int) ChronoUnit.DAYS.between(inicio, dia);
            if (indice < 0 || indice >= dias) {
                continue;
            }
            if (marca.getTipo() == TipoEvento.VISTA) {
                vistas[indice]++;
                semana[dia.getDayOfWeek().getValue() - 1]++;
            } else {
                descargas[indice]++;
            }
        }
        for (LocalDateTime fecha : lecturaRepository.fechasDesde(inicio.atStartOfDay(), escritorId)) {
            int indice = (int) ChronoUnit.DAYS.between(inicio, fecha.toLocalDate());
            if (indice >= 0 && indice < dias) {
                guardados[indice]++;
            }
        }

        List<String> etiquetas = IntStream.range(0, dias)
                .mapToObj(i -> inicio.plusDays(i).format(FORMATO_DIA))
                .toList();
        return new SerieActividad(etiquetas, lista(vistas), lista(descargas), lista(guardados), lista(semana));
    }

    // ---------- Ranking de escritores ----------

    // Escritores activos ordenados por puntaje de popularidad en el periodo; los empates comparten puesto
    public List<PuestoRanking> rankingEscritores(Periodo periodo) {
        LocalDateTime desde = periodo.desde(LocalDate.now());
        Map<Long, long[]> acumulado = new HashMap<>();
        for (ConteoEvento conteo : eventoRepository.contarPorEscritor(desde)) {
            int indice = conteo.getTipo() == TipoEvento.VISTA ? VISTA : DESCARGA;
            acumulado.computeIfAbsent(conteo.getId(), id -> new long[4])[indice] += conteo.getTotal();
        }
        for (ConteoPorId conteo : lecturaRepository.contarPorEscritor(desde)) {
            acumulado.computeIfAbsent(conteo.getId(), id -> new long[4])[GUARDADO] += conteo.getTotal();
        }
        Map<Long, Long> publicados = libroRepository.contarPorEscritor(EstadoLibro.APROBADO).stream()
                .collect(Collectors.toMap(ConteoPorId::getId, ConteoPorId::getTotal));

        record Fila(Usuario escritor, long publicados, Metricas metricas) {
        }
        List<Fila> filas = usuarioRepository.findByRol_AccesoAndActivoTrueOrderByNombreAsc(TipoAcceso.ESCRITOR).stream()
                .map(escritor -> new Fila(escritor, publicados.getOrDefault(escritor.getId(), 0L),
                        aMetricas(acumulado.getOrDefault(escritor.getId(), new long[4]))))
                .sorted(Comparator.comparingLong((Fila fila) -> fila.metricas().puntaje()).reversed()
                        .thenComparing(Comparator.comparingLong(Fila::publicados).reversed())
                        .thenComparing(fila -> fila.escritor().getNombre(), String.CASE_INSENSITIVE_ORDER))
                .toList();

        List<PuestoRanking> ranking = new ArrayList<>(filas.size());
        for (int i = 0; i < filas.size(); i++) {
            Fila fila = filas.get(i);
            boolean empata = i > 0 && ranking.get(i - 1).puntaje() == fila.metricas().puntaje();
            int puesto = empata ? ranking.get(i - 1).puesto() : i + 1;
            ranking.add(new PuestoRanking(puesto, fila.escritor(), fila.publicados(), fila.metricas()));
        }
        return ranking;
    }

    public Optional<PuestoRanking> puestoDe(List<PuestoRanking> ranking, Usuario escritor) {
        return ranking.stream()
                .filter(puesto -> Objects.equals(puesto.escritor().getId(), escritor.getId()))
                .findFirst();
    }

    // Puntos que le faltan al escritor para alcanzar al que tiene inmediatamente por encima
    public OptionalLong puntosParaSubir(List<PuestoRanking> ranking, PuestoRanking actual) {
        OptionalLong siguiente = ranking.stream()
                .mapToLong(PuestoRanking::puntaje)
                .filter(puntaje -> puntaje > actual.puntaje())
                .min();
        return siguiente.isPresent() ? OptionalLong.of(siguiente.getAsLong() - actual.puntaje()) : OptionalLong.empty();
    }

    // ---------- Logros ----------

    // Insignias que se desbloquean solas con las métricas históricas del escritor
    public List<Logro> logros(Metricas historico, long publicados, PuestoRanking puesto) {
        long enPodio = puesto != null && puesto.enPodio() ? 1 : 0;
        return List.of(
                new Logro("bi-rocket-takeoff", "Primera publicación", "Publica tu primer libro en el catálogo.", publicados, 1),
                new Logro("bi-eye", "Primeros lectores", "Alcanza 10 visitas en tus libros.", historico.vistas(), 10),
                new Logro("bi-download", "Primera descarga", "Un lector Premium descarga uno de tus libros.", historico.descargas(), 1),
                new Logro("bi-bookmark-heart", "Favorito de lectores", "Tus libros se guardan 10 veces en listas de lectura.",
                        historico.guardados(), 10),
                new Logro("bi-people", "Comunidad fiel", "Llega a 25 lectores únicos.", historico.lectores(), 25),
                new Logro("bi-graph-up-arrow", "Centenario", "Suma 100 visitas.", historico.vistas(), 100),
                new Logro("bi-collection", "Autor prolífico", "Ten 5 libros publicados.", publicados, 5),
                new Logro("bi-cloud-arrow-down", "Imprescindible", "Consigue 50 descargas.", historico.descargas(), 50),
                new Logro("bi-trophy", "En el podio", "Entra al top 3 del ranking histórico de escritores.", enPodio, 1),
                new Logro("bi-fire", "Fenómeno editorial", "Supera las 1000 visitas.", historico.vistas(), 1000));
    }

    // ---------- Utilidades ----------

    private static LocalDateTime finDeHoy(LocalDate hoy) {
        return hoy.plusDays(1).atStartOfDay();
    }

    private static Metricas aMetricas(long[] valores) {
        return new Metricas(valores[VISTA], valores[DESCARGA], valores[GUARDADO], valores[LECTORES]);
    }

    private static List<Long> lista(long[] valores) {
        return Arrays.stream(valores).boxed().toList();
    }
}
