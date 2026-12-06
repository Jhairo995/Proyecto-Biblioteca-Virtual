package com.example.ejemplodemo.dto.estadisticas;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;

// Rango de fechas que eligen el escritor y el administrador para ver sus estadísticas
public enum Periodo {
    SEMANA("7d", "7 días", 7),
    MES("30d", "30 días", 30),
    TRIMESTRE("90d", "90 días", 90),
    HISTORICO("todo", "Histórico", 0);

    // Fecha anterior a cualquier registro: "desde siempre"
    public static final LocalDateTime INICIO = LocalDateTime.of(2000, 1, 1, 0, 0);
    // El histórico grafica los últimos 90 días para que la serie siga siendo legible
    private static final int DIAS_GRAFICO_HISTORICO = 90;

    private final String clave;
    private final String etiqueta;
    private final int dias;

    Periodo(String clave, String etiqueta, int dias) {
        this.clave = clave;
        this.etiqueta = etiqueta;
        this.dias = dias;
    }

    // Un valor desconocido en la URL (?periodo=xyz) vuelve al periodo por defecto en lugar de dar error
    public static Periodo desdeClave(String clave) {
        return Arrays.stream(values())
                .filter(periodo -> periodo.clave.equalsIgnoreCase(clave))
                .findFirst()
                .orElse(MES);
    }

    public boolean esHistorico() {
        return dias == 0;
    }

    // Inicio del periodo, contando hoy como uno de sus días
    public LocalDateTime desde(LocalDate hoy) {
        return esHistorico() ? INICIO : hoy.minusDays(dias - 1L).atStartOfDay();
    }

    // Inicio del periodo anterior de la misma duración (para calcular la tendencia)
    public LocalDateTime desdeAnterior(LocalDate hoy) {
        return esHistorico() ? INICIO : desde(hoy).minusDays(dias);
    }

    public int getDiasGrafico() {
        return esHistorico() ? DIAS_GRAFICO_HISTORICO : dias;
    }

    public String getClave() {
        return clave;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    public int getDias() {
        return dias;
    }
}
