package com.example.ejemplodemo.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Periodo de Premium de un usuario: comprado en el checkout (pago simulado) o regalado por un administrador.
 * Cada compra o regalo es un registro nuevo; si el usuario ya era Premium, el periodo empieza cuando termina el anterior.
 * De la tarjeta solo se guardan la marca y los últimos 4 dígitos, como haría una pasarela real.
 */
@Entity
@Table(name = "suscripciones", indexes = {
        @Index(name = "idx_suscripcion_usuario", columnList = "usuario_id"),
        @Index(name = "idx_suscripcion_registro", columnList = "fecha_registro")
})
@Getter
@Setter
public class Suscripcion {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Nulo si la cuenta se eliminó: el registro se conserva para no alterar las estadísticas de ingresos
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private OrigenSuscripcion origen;

    @Column(nullable = false)
    private int meses;

    // Precio por mes ya con el descuento por duración (0 en los regalos)
    @Column(nullable = false, precision = 8, scale = 2)
    private BigDecimal precioMensual = BigDecimal.ZERO;

    // Porcentaje de descuento aplicado al precio de lista
    @Column(nullable = false)
    private int descuento;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal montoTotal = BigDecimal.ZERO;

    @Column(nullable = false)
    private LocalDateTime fechaInicio;

    @Column(nullable = false)
    private LocalDateTime fechaFin;

    @Column(nullable = false, updatable = false)
    private LocalDateTime fechaRegistro = LocalDateTime.now();

    // Número de operación que se muestra en el comprobante (p. ej. CL-20261206-7K3F9Q)
    @Column(nullable = false, unique = true, length = 24)
    private String codigoOperacion;

    @Column(length = 20)
    private String marcaTarjeta;

    @Column(length = 4)
    private String ultimosDigitos;

    // Administrador que regaló la suscripción (nulo en las compras o si esa cuenta se eliminó)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "otorgada_por_id")
    private Usuario otorgadaPor;

    // Momento en que un administrador canceló el Premium (nulo si nunca se canceló)
    private LocalDateTime fechaCancelacion;

    public boolean isRegalo() {
        return origen == OrigenSuscripcion.REGALO;
    }

    public boolean isCancelada() {
        return fechaCancelacion != null;
    }

    public EstadoSuscripcion getEstado() {
        LocalDateTime ahora = LocalDateTime.now();
        if (isCancelada()) {
            return EstadoSuscripcion.CANCELADA;
        }
        if (!fechaFin.isAfter(ahora)) {
            return EstadoSuscripcion.VENCIDA;
        }
        return fechaInicio.isAfter(ahora) ? EstadoSuscripcion.PROGRAMADA : EstadoSuscripcion.ACTIVA;
    }

    // "Visa •••• 4242" (vacío en los regalos)
    public String getMetodoPago() {
        if (marcaTarjeta == null || ultimosDigitos == null) {
            return "";
        }
        return marcaTarjeta + " •••• " + ultimosDigitos;
    }
}
