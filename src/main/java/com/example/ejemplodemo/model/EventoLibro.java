package com.example.ejemplodemo.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

// Registro de una visita o descarga de un libro: de aquí salen las métricas del escritor y del administrador
@Entity
@Table(name = "eventos_libro", indexes = {
        @Index(name = "idx_evento_libro_fecha", columnList = "libro_id, fecha"),
        @Index(name = "idx_evento_fecha", columnList = "fecha")
})
@Getter
@Setter
public class EventoLibro {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "libro_id")
    private Libro libro;

    // Nulo si la cuenta del lector se eliminó: el evento se conserva para no alterar las métricas del libro
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private TipoEvento tipo;

    @Column(nullable = false, updatable = false)
    private LocalDateTime fecha = LocalDateTime.now();
}
