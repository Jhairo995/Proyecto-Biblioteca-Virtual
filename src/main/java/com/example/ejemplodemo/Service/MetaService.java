package com.example.ejemplodemo.Service;

import com.example.ejemplodemo.Repository.LibroRepository;
import com.example.ejemplodemo.Repository.MetaEscritorRepository;
import com.example.ejemplodemo.dto.estadisticas.Metricas;
import com.example.ejemplodemo.dto.estadisticas.ProgresoMeta;
import com.example.ejemplodemo.model.EstadoLibro;
import com.example.ejemplodemo.model.MetaEscritor;
import com.example.ejemplodemo.model.TipoMeta;
import com.example.ejemplodemo.model.Usuario;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

// Metas personales del escritor: su avance se calcula con las métricas acumuladas de sus libros
@Service
public class MetaService {

    static final int MAX_METAS = 12;
    static final long OBJETIVO_MAX = 10_000_000;
    static final int ANIOS_MAX = 5;

    // Hitos "redondos" que se sugieren como siguiente objetivo
    private static final long[] HITOS = {1, 3, 5, 10, 25, 50, 100, 250, 500, 1_000, 2_500, 5_000, 10_000,
            25_000, 50_000, 100_000, 250_000, 500_000, 1_000_000};

    // Primero las metas en curso (las que vencen antes arriba), luego las vencidas y al final las completadas
    private static final Comparator<ProgresoMeta> ORDEN = Comparator
            .comparingInt((ProgresoMeta p) -> p.completada() ? 2 : p.vencida() ? 1 : 0)
            .thenComparing(p -> p.meta().getFechaLimite(), Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(p -> p.meta().getFechaCreacion(), Comparator.reverseOrder());

    private final MetaEscritorRepository metaRepository;
    private final LibroRepository libroRepository;
    private final EstadisticasService estadisticasService;

    public MetaService(MetaEscritorRepository metaRepository,
                       LibroRepository libroRepository,
                       EstadisticasService estadisticasService) {
        this.metaRepository = metaRepository;
        this.libroRepository = libroRepository;
        this.estadisticasService = estadisticasService;
    }

    // Valor actual de cada indicador que puede medir una meta
    public Map<TipoMeta, Long> valoresActuales(Usuario escritor) {
        return valores(estadisticasService.historico(escritor.getId()),
                libroRepository.countByEscritorAndEstado(escritor, EstadoLibro.APROBADO));
    }

    // Versión para cuando las métricas históricas ya se calcularon (evita repetir las consultas)
    public static Map<TipoMeta, Long> valores(Metricas historico, long publicados) {
        Map<TipoMeta, Long> valores = new EnumMap<>(TipoMeta.class);
        valores.put(TipoMeta.VISITAS, historico.vistas());
        valores.put(TipoMeta.DESCARGAS, historico.descargas());
        valores.put(TipoMeta.GUARDADOS, historico.guardados());
        valores.put(TipoMeta.LECTORES, historico.lectores());
        valores.put(TipoMeta.PUBLICADOS, publicados);
        return valores;
    }

    public List<ProgresoMeta> progreso(Usuario escritor, Map<TipoMeta, Long> valores) {
        LocalDate hoy = LocalDate.now();
        return metaRepository.findByEscritorOrderByFechaCreacionDesc(escritor).stream()
                .map(meta -> new ProgresoMeta(meta, valores.getOrDefault(meta.getTipo(), 0L), hoy))
                .sorted(ORDEN)
                .toList();
    }

    // Siguiente hito por encima del valor actual de cada indicador
    public Map<TipoMeta, Long> sugerencias(Map<TipoMeta, Long> valores) {
        Map<TipoMeta, Long> sugerencias = new EnumMap<>(TipoMeta.class);
        valores.forEach((tipo, actual) -> sugerencias.put(tipo, siguienteHito(actual)));
        return sugerencias;
    }

    static long siguienteHito(long actual) {
        for (long hito : HITOS) {
            if (hito > actual) {
                return hito;
            }
        }
        return actual * 2;
    }

    @Transactional
    public MetaEscritor crear(Usuario escritor, TipoMeta tipo, Long objetivo, LocalDate fechaLimite) {
        if (tipo == null) {
            throw new ReglaNegocioException("tipo", "Elige qué quieres medir.");
        }
        if (objetivo == null || objetivo < 1) {
            throw new ReglaNegocioException("objetivo", "El objetivo debe ser un número mayor que cero.");
        }
        if (objetivo > OBJETIVO_MAX) {
            throw new ReglaNegocioException("objetivo", "El objetivo admite como máximo 10 000 000.");
        }
        LocalDate hoy = LocalDate.now();
        if (fechaLimite != null && fechaLimite.isBefore(hoy)) {
            throw new ReglaNegocioException("fechaLimite", "La fecha límite no puede estar en el pasado.");
        }
        if (fechaLimite != null && fechaLimite.isAfter(hoy.plusYears(ANIOS_MAX))) {
            throw new ReglaNegocioException("fechaLimite", "La fecha límite debe estar dentro de los próximos 5 años.");
        }
        long actual = valoresActuales(escritor).getOrDefault(tipo, 0L);
        if (objetivo <= actual) {
            throw new ReglaNegocioException("objetivo", "Ya tienes " + actual + " " + tipo.getUnidad()
                    + ": elige un objetivo mayor que tu valor actual.");
        }
        if (metaRepository.countByEscritor(escritor) >= MAX_METAS) {
            throw new ReglaNegocioException("Puedes tener hasta " + MAX_METAS + " metas. Elimina alguna para crear otra.");
        }

        MetaEscritor meta = new MetaEscritor();
        meta.setEscritor(escritor);
        meta.setTipo(tipo);
        meta.setObjetivo(objetivo);
        meta.setFechaLimite(fechaLimite);
        return metaRepository.save(meta);
    }

    @Transactional
    public MetaEscritor eliminar(Usuario escritor, Long id) {
        MetaEscritor meta = metaRepository.findByIdAndEscritor(id, escritor)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Meta no encontrada."));
        metaRepository.delete(meta);
        return meta;
    }
}
