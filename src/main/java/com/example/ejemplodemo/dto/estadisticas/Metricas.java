package com.example.ejemplodemo.dto.estadisticas;

// Indicadores de un libro, de un escritor o de toda la plataforma en un periodo
public record Metricas(long vistas, long descargas, long guardados, long lectores) {

    public static final Metricas VACIAS = new Metricas(0, 0, 0, 0);

    // Peso de cada interacción en el puntaje de popularidad: guardar o descargar vale más que abrir el libro
    public static final int PESO_GUARDADO = 3;
    public static final int PESO_DESCARGA = 5;

    // Puntaje que ordena los rankings de libros y escritores
    public long puntaje() {
        return vistas + PESO_GUARDADO * guardados + PESO_DESCARGA * descargas;
    }

    // Porcentaje de visitas que terminaron en descarga
    public int conversion() {
        return vistas == 0 ? 0 : (int) Math.min(100, Math.round(descargas * 100.0 / vistas));
    }

    public boolean sinActividad() {
        return vistas == 0 && descargas == 0 && guardados == 0;
    }

    public Metricas sumar(Metricas otras) {
        return new Metricas(vistas + otras.vistas, descargas + otras.descargas,
                guardados + otras.guardados, lectores + otras.lectores);
    }
}
