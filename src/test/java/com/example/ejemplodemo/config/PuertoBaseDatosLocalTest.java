package com.example.ejemplodemo.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PuertoBaseDatosLocalTest {

    private static final String PARAMETROS = "/biblioteca_virtual?createDatabaseIfNotExist=true&useSSL=false";

    @Test
    @DisplayName("Solo revisa el puerto cuando la base es local y usa el puerto por defecto")
    void reconoceUrlLocalConPuertoPorDefecto() {
        assertEquals(Optional.of("localhost"),
                PuertoBaseDatosLocal.hostLocalConPuertoPorDefecto("jdbc:mysql://localhost:3306" + PARAMETROS));
        assertEquals(Optional.of("127.0.0.1"),
                PuertoBaseDatosLocal.hostLocalConPuertoPorDefecto("jdbc:mysql://127.0.0.1" + PARAMETROS));
    }

    @Test
    @DisplayName("No toca otras bases: Docker, otro puerto elegido o H2 de las pruebas")
    void ignoraOtrasUrls() {
        assertEquals(Optional.empty(), PuertoBaseDatosLocal.hostLocalConPuertoPorDefecto("jdbc:mysql://db:3306" + PARAMETROS));
        assertEquals(Optional.empty(), PuertoBaseDatosLocal.hostLocalConPuertoPorDefecto("jdbc:mysql://localhost:3310" + PARAMETROS));
        assertEquals(Optional.empty(), PuertoBaseDatosLocal.hostLocalConPuertoPorDefecto("jdbc:h2:mem:biblioteca_test;MODE=MySQL"));
        assertEquals(Optional.empty(), PuertoBaseDatosLocal.hostLocalConPuertoPorDefecto(null));
    }

    @Test
    @DisplayName("Prefiere 3306 y usa 3307 si es el único que responde (XAMPP)")
    void eligePrimerPuertoAbierto() {
        assertEquals(Optional.of(3306), PuertoBaseDatosLocal.primerPuertoAbierto(puerto -> true));
        assertEquals(Optional.of(3307), PuertoBaseDatosLocal.primerPuertoAbierto(puerto -> puerto == 3307));
        assertEquals(Optional.empty(), PuertoBaseDatosLocal.primerPuertoAbierto(puerto -> false));
    }
}
