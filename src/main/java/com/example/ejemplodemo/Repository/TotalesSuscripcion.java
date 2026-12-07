package com.example.ejemplodemo.Repository;

import com.example.ejemplodemo.model.OrigenSuscripcion;

import java.math.BigDecimal;

// Proyección: suscripciones registradas en un periodo, agrupadas por origen (pago o regalo)
public interface TotalesSuscripcion {
    OrigenSuscripcion getOrigen();

    long getTotal();

    BigDecimal getMonto();

    Long getMeses();
}
