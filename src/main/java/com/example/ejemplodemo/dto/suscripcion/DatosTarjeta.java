package com.example.ejemplodemo.dto.suscripcion;

// Datos de la tarjeta tal como llegan del checkout. Nunca se guardan: la pasarela solo devuelve marca y últimos 4 dígitos
public record DatosTarjeta(String titular, String numero, String vencimiento, String cvv) {

    // Evita que el número completo o el CVV terminen en un log por accidente
    @Override
    public String toString() {
        return "DatosTarjeta[titular=" + titular + ", numero=****, vencimiento=" + vencimiento + ", cvv=***]";
    }
}
