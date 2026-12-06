package com.example.ejemplodemo.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ArchivoPdfTest {

    @Test
    @DisplayName("El nombre del PDF descargado se arma con el título sin tildes ni símbolos")
    void nombreDesdeTitulo() {
        assertEquals("clean-code-guia-practica.pdf", ArchivoPdf.nombreArchivo("Clean Code: guía práctica", 4L));
        assertEquals("el-nino-y-la-ciguena.pdf", ArchivoPdf.nombreArchivo("  El Niño y la Cigüeña!! ", 4L));
    }

    @Test
    @DisplayName("Sin un título utilizable se usa el id del libro")
    void nombrePorDefecto() {
        assertEquals("libro-7.pdf", ArchivoPdf.nombreArchivo(null, 7L));
        assertEquals("libro-7.pdf", ArchivoPdf.nombreArchivo("¿¡!?", 7L));
    }

    @Test
    @DisplayName("Los títulos muy largos se recortan a 80 caracteres")
    void recortaTitulosLargos() {
        String nombre = ArchivoPdf.nombreArchivo("a".repeat(200), 1L);

        assertEquals(80 + ".pdf".length(), nombre.length());
        assertTrue(nombre.endsWith(".pdf"));
    }
}
