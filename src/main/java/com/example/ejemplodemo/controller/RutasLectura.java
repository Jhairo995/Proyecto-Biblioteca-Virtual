package com.example.ejemplodemo.controller;

/**
 * Direcciones de la biblioteca y de la suscripción que usan los fragmentos compartidos (fragments/lectura.html).
 * El lector las ve en el sitio público; el escritor, dentro de su estudio, sin salir de su panel.
 * Las rutas con {id} se completan en la vista: @{${rutas.leer}(id=${libro.id})}.
 *
 * @param estudio     true si las pantallas se muestran dentro del estudio del escritor
 * @param biblioteca  lista de lectura y catálogo
 * @param agregar     agrega un libro a la lista (POST)
 * @param quitar      quita un libro de la lista (POST)
 * @param leer        visor del libro
 * @param planes      dónde contratar Premium
 * @param miPlan      estado del plan e historial de pagos
 * @param pagar       checkout con pago simulado
 * @param comprobante comprobante de una suscripción
 */
public record RutasLectura(boolean estudio, String biblioteca, String agregar, String quitar, String leer,
                           String planes, String miPlan, String pagar, String comprobante) {

    public static final RutasLectura LECTOR = new RutasLectura(false,
            "/lector", "/lector/lista/{id}", "/lector/lista/{id}/quitar", "/lector/libros/{id}/leer",
            "/suscripcion", "/suscripcion/mi-plan", "/suscripcion/pagar", "/suscripcion/comprobante/{id}");

    // En el estudio, "Mi suscripción" ya ofrece las duraciones para contratar: hace también de página de planes
    public static final RutasLectura ESCRITOR = new RutasLectura(true,
            "/escritor/biblioteca", "/escritor/biblioteca/lista/{id}", "/escritor/biblioteca/lista/{id}/quitar",
            "/escritor/biblioteca/{id}/leer",
            "/escritor/suscripcion", "/escritor/suscripcion", "/escritor/suscripcion/pagar",
            "/escritor/suscripcion/comprobante/{id}");
}
