package com.example.ejemplodemo.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;

// Objetivo que un escritor se propone (por ejemplo, llegar a 500 visitas antes de fin de mes)
@Entity
@Table(name = "metas_escritor")
@Getter
@Setter
public class MetaEscritor {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "escritor_id")
    private Usuario escritor;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private TipoMeta tipo;

    @Column(nullable = false)
    private long objetivo;

    // Opcional: sin fecha límite la meta nunca vence
    private LocalDate fechaLimite;

    @Column(nullable = false, updatable = false)
    private LocalDateTime fechaCreacion = LocalDateTime.now();
}
