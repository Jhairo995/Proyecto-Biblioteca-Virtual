package com.example.ejemplodemo.dto.estadisticas;

// Indicadores de un periodo y, salvo en el histórico, los del periodo anterior para mostrar la tendencia
public record ResumenPeriodo(Periodo periodo, Metricas actual, Metricas anterior) {

    public boolean conTendencia() {
        return anterior != null;
    }

    public Tendencia vistas() {
        return tendencia(actual.vistas(), anterior == null ? 0 : anterior.vistas());
    }

    public Tendencia descargas() {
        return tendencia(actual.descargas(), anterior == null ? 0 : anterior.descargas());
    }

    public Tendencia guardados() {
        return tendencia(actual.guardados(), anterior == null ? 0 : anterior.guardados());
    }

    public Tendencia lectores() {
        return tendencia(actual.lectores(), anterior == null ? 0 : anterior.lectores());
    }

    private Tendencia tendencia(long valorActual, long valorAnterior) {
        return anterior == null ? null : new Tendencia(valorActual, valorAnterior);
    }
}
