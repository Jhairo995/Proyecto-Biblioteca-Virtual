package com.example.ejemplodemo.service;

import com.example.ejemplodemo.Repository.ConteoEvento;
import com.example.ejemplodemo.Repository.ConteoPorId;
import com.example.ejemplodemo.Repository.EventoLibroRepository;
import com.example.ejemplodemo.Repository.LecturaRepository;
import com.example.ejemplodemo.Repository.LibroRepository;
import com.example.ejemplodemo.Repository.UsuarioRepository;
import com.example.ejemplodemo.Service.EstadisticasService;
import com.example.ejemplodemo.dto.estadisticas.Logro;
import com.example.ejemplodemo.dto.estadisticas.Metricas;
import com.example.ejemplodemo.dto.estadisticas.MetricasLibro;
import com.example.ejemplodemo.dto.estadisticas.Periodo;
import com.example.ejemplodemo.dto.estadisticas.PuestoRanking;
import com.example.ejemplodemo.dto.estadisticas.Tendencia;
import com.example.ejemplodemo.model.EstadoLibro;
import com.example.ejemplodemo.model.EventoLibro;
import com.example.ejemplodemo.model.Libro;
import com.example.ejemplodemo.model.TipoAcceso;
import com.example.ejemplodemo.model.TipoEvento;
import com.example.ejemplodemo.model.Usuario;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EstadisticasServiceTest {

    private static final LocalDateTime DESDE = LocalDateTime.of(2026, 1, 1, 0, 0);
    private static final LocalDateTime HASTA = LocalDateTime.of(2026, 2, 1, 0, 0);
    private static final Long ESCRITOR = 7L;

    @Mock
    private EventoLibroRepository eventoRepository;
    @Mock
    private LecturaRepository lecturaRepository;
    @Mock
    private LibroRepository libroRepository;
    @Mock
    private UsuarioRepository usuarioRepository;
    @InjectMocks
    private EstadisticasService estadisticasService;

    // Implementaciones simples de las proyecciones que devuelven los repositorios
    private record Evento(Long id, TipoEvento tipo, long total) implements ConteoEvento {
        public Long getId() { return id; }
        public TipoEvento getTipo() { return tipo; }
        public long getTotal() { return total; }
    }

    private record Conteo(Long id, long total) implements ConteoPorId {
        public Long getId() { return id; }
        public long getTotal() { return total; }
    }

    private static Libro libro(Long id, String titulo) {
        Libro libro = new Libro();
        libro.setId(id);
        libro.setTitulo(titulo);
        return libro;
    }

    private static Usuario usuario(Long id, String nombre) {
        Usuario usuario = new Usuario();
        usuario.setId(id);
        usuario.setNombre(nombre);
        return usuario;
    }

    @Test
    @DisplayName("Una visita nueva se guarda con su libro, lector y tipo")
    void registraVistaNueva() {
        Libro libro = libro(1L, "Clean Code");
        Usuario lector = usuario(2L, "Lector");
        when(eventoRepository.existsByLibroAndUsuarioAndTipoAndFechaAfter(eq(libro), eq(lector), eq(TipoEvento.VISTA), any()))
                .thenReturn(false);

        assertTrue(estadisticasService.registrarVista(libro, lector));

        ArgumentCaptor<EventoLibro> evento = ArgumentCaptor.forClass(EventoLibro.class);
        verify(eventoRepository).save(evento.capture());
        assertSame(libro, evento.getValue().getLibro());
        assertSame(lector, evento.getValue().getUsuario());
        assertEquals(TipoEvento.VISTA, evento.getValue().getTipo());
        assertNotNull(evento.getValue().getFecha());
    }

    @Test
    @DisplayName("Si el lector vuelve a abrir el libro en poco tiempo no se suma otra visita")
    void noRepiteVistaReciente() {
        Libro libro = libro(1L, "Clean Code");
        Usuario lector = usuario(2L, "Lector");
        when(eventoRepository.existsByLibroAndUsuarioAndTipoAndFechaAfter(eq(libro), eq(lector), eq(TipoEvento.VISTA), any()))
                .thenReturn(true);

        assertFalse(estadisticasService.registrarVista(libro, lector));
        verify(eventoRepository, never()).save(any());
    }

    @Test
    @DisplayName("Las descargas se registran como su propio tipo de evento")
    void registraDescarga() {
        Libro libro = libro(1L, "Clean Code");
        Usuario lector = usuario(2L, "Lector");
        when(eventoRepository.existsByLibroAndUsuarioAndTipoAndFechaAfter(eq(libro), eq(lector), eq(TipoEvento.DESCARGA), any()))
                .thenReturn(false);

        assertTrue(estadisticasService.registrarDescarga(libro, lector));

        ArgumentCaptor<EventoLibro> evento = ArgumentCaptor.forClass(EventoLibro.class);
        verify(eventoRepository).save(evento.capture());
        assertEquals(TipoEvento.DESCARGA, evento.getValue().getTipo());
    }

    @Test
    @DisplayName("Las métricas por libro combinan visitas, descargas, guardados y lectores únicos")
    void combinaMetricasPorLibro() {
        when(eventoRepository.contarPorLibro(DESDE, HASTA, ESCRITOR)).thenReturn(List.of(
                new Evento(1L, TipoEvento.VISTA, 4), new Evento(1L, TipoEvento.DESCARGA, 1), new Evento(2L, TipoEvento.VISTA, 2)));
        when(lecturaRepository.contarPorLibro(DESDE, HASTA, ESCRITOR)).thenReturn(List.of(new Conteo(1L, 3)));
        when(eventoRepository.contarLectoresPorLibro(DESDE, HASTA, ESCRITOR))
                .thenReturn(List.of(new Conteo(1L, 2), new Conteo(2L, 1)));

        Map<Long, Metricas> metricas = estadisticasService.metricasPorLibro(DESDE, HASTA, ESCRITOR);

        assertEquals(new Metricas(4, 1, 3, 2), metricas.get(1L));
        assertEquals(new Metricas(2, 0, 0, 1), metricas.get(2L));
        assertEquals(18, metricas.get(1L).puntaje(), "4 visitas + 3×3 guardados + 5×1 descarga");
    }

    @Test
    @DisplayName("En los totales un lector que lee varios libros cuenta una sola vez")
    void totalesConLectoresUnicos() {
        when(eventoRepository.contarPorLibro(DESDE, HASTA, null)).thenReturn(List.of(
                new Evento(1L, TipoEvento.VISTA, 3), new Evento(2L, TipoEvento.VISTA, 2)));
        when(lecturaRepository.contarPorLibro(DESDE, HASTA, null)).thenReturn(List.of());
        when(eventoRepository.contarLectoresPorLibro(DESDE, HASTA, null))
                .thenReturn(List.of(new Conteo(1L, 2), new Conteo(2L, 2)));
        when(eventoRepository.contarLectores(DESDE, HASTA, null)).thenReturn(3L);

        Metricas totales = estadisticasService.totales(DESDE, HASTA, null);

        assertEquals(5, totales.vistas());
        assertEquals(3, totales.lectores());
    }

    @Test
    @DisplayName("El rendimiento de un escritor incluye sus libros sin actividad, del más al menos popular")
    void rendimientoIncluyeLibrosSinActividad() {
        Libro sinVisitas = libro(1L, "A sin visitas");
        Libro popular = libro(2L, "B popular");
        when(eventoRepository.contarPorLibro(any(), any(), eq(ESCRITOR)))
                .thenReturn(List.of(new Evento(2L, TipoEvento.VISTA, 5)));
        when(lecturaRepository.contarPorLibro(any(), any(), eq(ESCRITOR))).thenReturn(List.of());
        when(eventoRepository.contarLectoresPorLibro(any(), any(), eq(ESCRITOR))).thenReturn(List.of());

        List<MetricasLibro> filas = estadisticasService.rendimiento(List.of(sinVisitas, popular), Periodo.MES, ESCRITOR);

        assertEquals(2, filas.size());
        assertSame(popular, filas.get(0).libro());
        assertSame(sinVisitas, filas.get(1).libro());
        assertTrue(filas.get(1).metricas().sinActividad());
    }

    @Test
    @DisplayName("Sin actividad en la plataforma no se consultan libros")
    void plataformaSinActividad() {
        when(eventoRepository.contarPorLibro(any(), any(), isNull())).thenReturn(List.of());
        when(lecturaRepository.contarPorLibro(any(), any(), isNull())).thenReturn(List.of());
        when(eventoRepository.contarLectoresPorLibro(any(), any(), isNull())).thenReturn(List.of());

        assertTrue(estadisticasService.rendimientoPlataforma(Periodo.SEMANA).isEmpty());
        verify(libroRepository, never()).findByIdIn(any());
    }

    @Test
    @DisplayName("El ranking ordena por puntaje y los empates comparten puesto")
    void rankingConEmpates() {
        Usuario ana = usuario(1L, "Ana");
        Usuario beto = usuario(2L, "Beto");
        Usuario carla = usuario(3L, "Carla");
        Usuario dani = usuario(4L, "Dani");
        when(eventoRepository.contarPorEscritor(any())).thenReturn(List.of(
                new Evento(1L, TipoEvento.VISTA, 10), new Evento(2L, TipoEvento.DESCARGA, 2)));
        when(lecturaRepository.contarPorEscritor(any())).thenReturn(List.of(new Conteo(3L, 1)));
        when(libroRepository.contarPorEscritor(EstadoLibro.APROBADO))
                .thenReturn(List.of(new Conteo(1L, 1), new Conteo(2L, 2)));
        when(usuarioRepository.findByRol_AccesoAndActivoTrueOrderByNombreAsc(TipoAcceso.ESCRITOR))
                .thenReturn(List.of(ana, beto, carla, dani));

        List<PuestoRanking> ranking = estadisticasService.rankingEscritores(Periodo.HISTORICO);

        // Ana (10 visitas) y Beto (2 descargas × 5) empatan con 10 puntos; Beto va antes por tener más libros publicados
        assertEquals(List.of("Beto", "Ana", "Carla", "Dani"),
                ranking.stream().map(p -> p.escritor().getNombre()).toList());
        assertEquals(List.of(1, 1, 3, 4), ranking.stream().map(PuestoRanking::puesto).toList());
        assertTrue(ranking.get(1).enPodio());
        assertFalse(ranking.get(3).enPodio(), "Sin puntos no se está en el podio");

        assertEquals(7, estadisticasService.puntosParaSubir(ranking, ranking.get(2)).orElseThrow());
        assertTrue(estadisticasService.puntosParaSubir(ranking, ranking.get(0)).isEmpty());
        assertEquals(3, estadisticasService.puestoDe(ranking, carla).orElseThrow().puesto());
    }

    @Test
    @DisplayName("Los logros se desbloquean al alcanzar su requisito")
    void logrosSegunMetricas() {
        Metricas historico = new Metricas(12, 0, 0, 3);
        PuestoRanking podio = new PuestoRanking(2, usuario(1L, "Ana"), 1, historico);

        List<Logro> logros = estadisticasService.logros(historico, 1, podio);

        assertEquals(10, logros.size());
        assertTrue(porTitulo(logros, "Primera publicación").desbloqueado());
        assertTrue(porTitulo(logros, "Primeros lectores").desbloqueado());
        assertTrue(porTitulo(logros, "En el podio").desbloqueado());
        assertFalse(porTitulo(logros, "Primera descarga").desbloqueado());
        assertEquals(12, porTitulo(logros, "Centenario").porcentaje());
    }

    @Test
    @DisplayName("La tendencia compara con el periodo anterior")
    void tendencia() {
        assertEquals(50, new Tendencia(15, 10).porcentaje());
        assertTrue(new Tendencia(15, 10).sube());
        assertEquals(-50, new Tendencia(5, 10).porcentaje());
        assertTrue(new Tendencia(5, 10).baja());
        assertEquals(0, new Tendencia(0, 0).porcentaje());
        assertNull(new Tendencia(4, 0).porcentaje(), "Sin datos previos se muestra como «Nuevo»");
    }

    private static Logro porTitulo(List<Logro> logros, String titulo) {
        return logros.stream().filter(l -> l.titulo().equals(titulo)).findFirst().orElseThrow();
    }
}
