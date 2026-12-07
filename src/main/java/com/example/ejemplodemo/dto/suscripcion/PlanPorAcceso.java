package com.example.ejemplodemo.dto.suscripcion;

import com.example.ejemplodemo.model.TipoAcceso;

// Cuentas Premium y gratuitas de un tipo de acceso (lectores o escritores)
public record PlanPorAcceso(TipoAcceso acceso, long premium, long total) {

    public long gratuitos() {
        return total - premium;
    }

    public int porcentajePremium() {
        return total == 0 ? 0 : (int) Math.round(premium * 100.0 / total);
    }
}
