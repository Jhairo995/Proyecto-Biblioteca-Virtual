package com.example.ejemplodemo.Repository;

import com.example.ejemplodemo.model.TipoAcceso;

// Proyección "cuántos usuarios hay por tipo de acceso" (estadísticas de planes)
public interface ConteoPorAcceso {
    TipoAcceso getAcceso();

    long getTotal();
}
