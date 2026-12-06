package com.example.ejemplodemo.service;

import com.example.ejemplodemo.Repository.LibroRepository;
import com.example.ejemplodemo.Repository.MetaEscritorRepository;
import com.example.ejemplodemo.Service.EstadisticasService;
import com.example.ejemplodemo.Service.MetaService;
import com.example.ejemplodemo.Service.ReglaNegocioException;
import com.example.ejemplodemo.dto.estadisticas.Metricas;
import com.example.ejemplodemo.dto.estadisticas.ProgresoMeta;
import com.example.ejemplodemo.model.EstadoLibro;
import com.example.ejemplodemo.model.MetaEscritor;
import com.example.ejemplodemo.model.TipoMeta;
import com.example.ejemplodemo.model.Usuario;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MetaServiceTest {

    private static final Long ID_ESCRITOR = 9L;

    @Mock
    private MetaEscritorRepository metaRepository;
    @Mock
    private LibroRepository libroRepository;
    @Mock
    private EstadisticasService estadisticasService;
    @InjectMocks
    private MetaService metaService;

    private static Usuario escritor() {
        Usuario escritor = new Usuario();
        escritor.setId(ID_ESCRITOR);
        escritor.setNombre("Escritora");
        return escritor;
    }

    private static MetaEscritor meta(TipoMeta tipo, long objetivo, LocalDate fechaLimite) {
        MetaEscritor meta = new MetaEscritor();
        meta.setTipo(tipo);
        meta.setObjetivo(objetivo);
        meta.setFechaLimite(fechaLimite);
        return meta;
    }

    // El escritor lleva 20 visitas y 2 libros publicados
    private void conValoresActuales(Usuario escritor) {
        when(estadisticasService.historico(ID_ESCRITOR)).thenReturn(new Metricas(20, 1, 4, 6));
        when(libroRepository.countByEscritorAndEstado(escritor, EstadoLibro.APROBADO)).thenReturn(2L);
    }

    private static String campoDelError(Runnable accion) {
        return assertThrows(ReglaNegocioException.class, accion::run).getCampo();
    }

    @Test
    @DisplayName("Crea una meta válida con su tipo, objetivo y fecha límite")
    void creaMeta() {
        Usuario escritor = escritor();
        conValoresActuales(escritor);
        when(metaRepository.countByEscritor(escritor)).thenReturn(0L);
        when(metaRepository.save(any(MetaEscritor.class))).thenAnswer(invocacion -> invocacion.getArgument(0));
        LocalDate fecha = LocalDate.now().plusMonths(1);

        MetaEscritor meta = metaService.crear(escritor, TipoMeta.VISITAS, 100L, fecha);

        assertSame(escritor, meta.getEscritor());
        assertEquals(TipoMeta.VISITAS, meta.getTipo());
        assertEquals(100, meta.getObjetivo());
        assertEquals(fecha, meta.getFechaLimite());
    }

    @Test
    @DisplayName("Rechaza metas sin tipo, con objetivo fuera de rango o con fechas no válidas")
    void validaDatosDeLaMeta() {
        Usuario escritor = escritor();
        LocalDate hoy = LocalDate.now();

        assertEquals("tipo", campoDelError(() -> metaService.crear(escritor, null, 10L, null)));
        assertEquals("objetivo", campoDelError(() -> metaService.crear(escritor, TipoMeta.VISITAS, null, null)));
        assertEquals("objetivo", campoDelError(() -> metaService.crear(escritor, TipoMeta.VISITAS, 0L, null)));
        assertEquals("objetivo", campoDelError(() -> metaService.crear(escritor, TipoMeta.VISITAS, 10_000_001L, null)));
        assertEquals("fechaLimite", campoDelError(() -> metaService.crear(escritor, TipoMeta.VISITAS, 10L, hoy.minusDays(1))));
        assertEquals("fechaLimite", campoDelError(() -> metaService.crear(escritor, TipoMeta.VISITAS, 10L, hoy.plusYears(6))));
        verify(metaRepository, never()).save(any());
    }

    @Test
    @DisplayName("El objetivo debe superar el valor actual del indicador")
    void objetivoMayorQueElActual() {
        Usuario escritor = escritor();
        conValoresActuales(escritor);

        assertEquals("objetivo", campoDelError(() -> metaService.crear(escritor, TipoMeta.VISITAS, 20L, null)));
        assertEquals("objetivo", campoDelError(() -> metaService.crear(escritor, TipoMeta.PUBLICADOS, 2L, null)));
        verify(metaRepository, never()).save(any());
    }

    @Test
    @DisplayName("No se pueden tener más de 12 metas")
    void limiteDeMetas() {
        Usuario escritor = escritor();
        conValoresActuales(escritor);
        when(metaRepository.countByEscritor(escritor)).thenReturn(12L);

        assertThrows(ReglaNegocioException.class, () -> metaService.crear(escritor, TipoMeta.VISITAS, 50L, null));
        verify(metaRepository, never()).save(any());
    }

    @Test
    @DisplayName("Un escritor no puede eliminar metas que no son suyas")
    void eliminarMetaAjena() {
        Usuario escritor = escritor();
        when(metaRepository.findByIdAndEscritor(5L, escritor)).thenReturn(Optional.empty());

        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> metaService.eliminar(escritor, 5L));
        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        verify(metaRepository, never()).delete(any());
    }

    @Test
    @DisplayName("Elimina una meta propia")
    void eliminarMetaPropia() {
        Usuario escritor = escritor();
        MetaEscritor meta = meta(TipoMeta.DESCARGAS, 10, null);
        when(metaRepository.findByIdAndEscritor(5L, escritor)).thenReturn(Optional.of(meta));

        assertSame(meta, metaService.eliminar(escritor, 5L));
        verify(metaRepository).delete(meta);
    }

    @Test
    @DisplayName("Sugiere el siguiente hito redondo por encima del valor actual")
    void sugiereSiguienteHito() {
        Map<TipoMeta, Long> valores = new EnumMap<>(TipoMeta.class);
        valores.put(TipoMeta.VISITAS, 10L);
        valores.put(TipoMeta.DESCARGAS, 0L);
        valores.put(TipoMeta.LECTORES, 2_000_000L);

        Map<TipoMeta, Long> sugerencias = metaService.sugerencias(valores);

        assertEquals(25L, sugerencias.get(TipoMeta.VISITAS));
        assertEquals(1L, sugerencias.get(TipoMeta.DESCARGAS));
        assertEquals(4_000_000L, sugerencias.get(TipoMeta.LECTORES));
    }

    @Test
    @DisplayName("El progreso muestra primero las metas en curso, luego las vencidas y al final las completadas")
    void ordenaProgreso() {
        Usuario escritor = escritor();
        LocalDate hoy = LocalDate.now();
        MetaEscritor completada = meta(TipoMeta.VISITAS, 10, null);
        MetaEscritor vencida = meta(TipoMeta.DESCARGAS, 50, hoy.minusDays(3));
        MetaEscritor enCurso = meta(TipoMeta.LECTORES, 40, hoy.plusDays(10));
        when(metaRepository.findByEscritorOrderByFechaCreacionDesc(escritor)).thenReturn(List.of(completada, vencida, enCurso));
        Map<TipoMeta, Long> valores = MetaService.valores(new Metricas(20, 5, 0, 10), 1);

        List<ProgresoMeta> progreso = metaService.progreso(escritor, valores);

        assertEquals(List.of("en-curso", "vencida", "completada"), progreso.stream().map(ProgresoMeta::estado).toList());
        assertEquals(25, progreso.get(0).porcentaje());
        assertEquals(30, progreso.get(0).faltan());
        assertEquals(10L, progreso.get(0).diasRestantes());
        assertEquals(100, progreso.get(2).porcentaje());
    }
}
