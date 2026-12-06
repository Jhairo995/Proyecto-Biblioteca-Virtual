package com.example.ejemplodemo.Repository;

import com.example.ejemplodemo.model.TipoEvento;

import java.time.LocalDateTime;

// Proyección mínima de un evento para armar la serie de actividad por día
public interface MarcaEvento {
    TipoEvento getTipo();

    LocalDateTime getFecha();
}
