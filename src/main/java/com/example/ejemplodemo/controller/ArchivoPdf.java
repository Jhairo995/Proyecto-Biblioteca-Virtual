package com.example.ejemplodemo.controller;

import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Locale;

// Respuesta HTTP para mostrar un PDF dentro del navegador
public final class ArchivoPdf {

    private ArchivoPdf() {
    }

    public static ResponseEntity<Resource> enLinea(Resource archivo, Long idLibro) {
        ContentDisposition disposicion = ContentDisposition.inline()
                .filename("libro-" + idLibro + ".pdf")
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposicion.toString())
                .body(archivo);
    }

    // Descarga del PDF con el título del libro como nombre de archivo
    public static ResponseEntity<Resource> adjunto(Resource archivo, Long idLibro, String titulo) {
        ContentDisposition disposicion = ContentDisposition.attachment()
                .filename(nombreArchivo(titulo, idLibro), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposicion.toString())
                .body(archivo);
    }

    // "Clean Code: guía práctica" -> "clean-code-guia-practica.pdf"
    static String nombreArchivo(String titulo, Long idLibro) {
        String base = titulo == null ? "" : Normalizer.normalize(titulo, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-+|-+$)", "");
        if (base.length() > 80) {
            base = base.substring(0, 80).replaceAll("-+$", "");
        }
        return (base.isEmpty() ? "libro-" + idLibro : base) + ".pdf";
    }
}
