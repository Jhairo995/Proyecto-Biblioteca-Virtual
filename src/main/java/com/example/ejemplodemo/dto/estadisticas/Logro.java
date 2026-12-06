package com.example.ejemplodemo.dto.estadisticas;

// Insignia que el escritor desbloquea automáticamente al alcanzar un hito
public record Logro(String icono, String titulo, String descripcion, long actual, long requerido) {

    public boolean desbloqueado() {
        return actual >= requerido;
    }

    public int porcentaje() {
        return requerido <= 0 ? 100 : (int) Math.min(100, actual * 100 / requerido);
    }
}
