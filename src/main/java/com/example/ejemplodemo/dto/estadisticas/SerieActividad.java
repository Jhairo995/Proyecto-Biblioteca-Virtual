package com.example.ejemplodemo.dto.estadisticas;

import java.util.List;

// Actividad diaria de un periodo (para el gráfico de líneas) y visitas por día de la semana (lunes a domingo)
public record SerieActividad(List<String> etiquetas,
                             List<Long> vistas,
                             List<Long> descargas,
                             List<Long> guardados,
                             List<Long> vistasPorDiaSemana) {

    public static final List<String> DIAS_SEMANA = List.of("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom");

    public long totalVistas() {
        return vistas.stream().mapToLong(Long::longValue).sum();
    }

    public boolean vacia() {
        return totalVistas() == 0
                && descargas.stream().allMatch(valor -> valor == 0)
                && guardados.stream().allMatch(valor -> valor == 0);
    }

    // Día de la semana con más visitas (null si no hubo ninguna)
    public String diaMasActivo() {
        int mejor = -1;
        long maximo = 0;
        for (int i = 0; i < vistasPorDiaSemana.size(); i++) {
            if (vistasPorDiaSemana.get(i) > maximo) {
                maximo = vistasPorDiaSemana.get(i);
                mejor = i;
            }
        }
        return mejor < 0 ? null : DIAS_SEMANA.get(mejor);
    }

    public List<String> getDiasSemana() {
        return DIAS_SEMANA;
    }
}
