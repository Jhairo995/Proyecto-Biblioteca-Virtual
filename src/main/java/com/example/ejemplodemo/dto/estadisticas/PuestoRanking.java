package com.example.ejemplodemo.dto.estadisticas;

import com.example.ejemplodemo.model.Usuario;

// Posición de un escritor en el ranking; los empates comparten puesto
public record PuestoRanking(int puesto, Usuario escritor, long librosPublicados, Metricas metricas) {

    public long puntaje() {
        return metricas.puntaje();
    }

    public boolean enPodio() {
        return puesto <= 3 && puntaje() > 0;
    }
}
