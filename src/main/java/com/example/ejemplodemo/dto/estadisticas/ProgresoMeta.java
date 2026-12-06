package com.example.ejemplodemo.dto.estadisticas;

import com.example.ejemplodemo.model.MetaEscritor;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

// Avance de una meta del escritor respecto de su valor actual
public record ProgresoMeta(MetaEscritor meta, long actual, LocalDate hoy) {

    public int porcentaje() {
        long objetivo = meta.getObjetivo();
        return objetivo <= 0 ? 100 : (int) Math.min(100, actual * 100 / objetivo);
    }

    public boolean completada() {
        return actual >= meta.getObjetivo();
    }

    public boolean vencida() {
        return !completada() && meta.getFechaLimite() != null && meta.getFechaLimite().isBefore(hoy);
    }

    public long faltan() {
        return Math.max(0, meta.getObjetivo() - actual);
    }

    // Días hasta la fecha límite (null si la meta no tiene fecha)
    public Long diasRestantes() {
        return meta.getFechaLimite() == null ? null : ChronoUnit.DAYS.between(hoy, meta.getFechaLimite());
    }

    // Clase CSS del estado: completada, vencida o en-curso
    public String estado() {
        if (completada()) {
            return "completada";
        }
        return vencida() ? "vencida" : "en-curso";
    }
}
