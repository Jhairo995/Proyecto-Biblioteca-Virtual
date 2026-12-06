package com.example.ejemplodemo.Repository;

import com.example.ejemplodemo.model.TipoEvento;

// Proyección "cuántos eventos de cada tipo tiene un id" (por libro o por escritor)
public interface ConteoEvento {
    Long getId();

    TipoEvento getTipo();

    long getTotal();
}
