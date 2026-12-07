package com.example.ejemplodemo.model;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.ColumnDefault;

import java.time.Duration;
import java.time.LocalDateTime;

@Entity
@Table(name = "usuarios")
@Data
public class Usuario {
    // Días antes del fin del Premium en que se avisa al usuario (y al administrador) que está por vencer
    public static final int DIAS_AVISO_VENCIMIENTO = 7;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nombre;

    @Column(unique = true, nullable = false)
    private String correo;

    @Column(nullable = false)
    private String contrasena;

    // La columna admite NULL solo para poder migrar las bases antiguas (rol como texto); el servicio siempre asigna uno
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "rol_id")
    private Rol rol;

    // Fin del Premium vigente (nulo si nunca fue Premium). Lo mantiene SuscripcionService a partir de las suscripciones
    private LocalDateTime premiumHasta;

    // Una cuenta desactivada no puede iniciar sesión (alternativa segura a eliminarla)
    @ColumnDefault("true")
    @Column(nullable = false)
    private boolean activo = true;

    // Nulo en los usuarios creados antes de existir esta columna
    @Column(updatable = false)
    private LocalDateTime fechaRegistro = LocalDateTime.now();

    public String getCorreo() { return correo; }
    public void setCorreo(String correo) { this.correo = correo; }

    public String getContrasena() { return contrasena; }
    public void setContrasena(String contrasena) { this.contrasena = contrasena; }

    // Nivel de acceso efectivo del usuario (LECTOR si por algún motivo no tiene rol)
    public TipoAcceso getAcceso() {
        return rol == null ? TipoAcceso.LECTOR : rol.getAcceso();
    }

    // Los administradores no tienen plan: gestionan la plataforma y no se cuentan como Premium ni como gratuitos
    public boolean isTienePlan() {
        return getAcceso() != TipoAcceso.ADMINISTRADOR;
    }

    // Premium mientras no haya llegado la fecha de fin de su última suscripción
    public boolean isPremium() {
        return isTienePlan() && premiumHasta != null && premiumHasta.isAfter(LocalDateTime.now());
    }

    // Plan efectivo en este momento (vence solo, sin tareas programadas)
    public NivelCuenta getNivelCuenta() {
        return isPremium() ? NivelCuenta.PREMIUM : NivelCuenta.GRATUITO;
    }

    // Tuvo Premium y ya se le terminó
    public boolean isPremiumVencido() {
        return isTienePlan() && premiumHasta != null && !isPremium();
    }

    // Le queda una semana o menos de Premium: se le avisa para que lo extienda
    public boolean isPremiumPorVencer() {
        return isPremium() && getDiasPremium() <= DIAS_AVISO_VENCIMIENTO;
    }

    // Días de Premium que le quedan (contando el día en curso); 0 si no es Premium
    public long getDiasPremium() {
        if (!isPremium()) {
            return 0;
        }
        long horas = Duration.between(LocalDateTime.now(), premiumHasta).toHours();
        return Math.max(1, (horas + 23) / 24);
    }

    // Iniciales para el avatar del panel
    public String getIniciales() {
        if (nombre == null || nombre.isBlank()) {
            return "?";
        }
        String[] partes = nombre.trim().split("\\s+");
        String iniciales = partes[0].substring(0, 1)
                + (partes.length > 1 ? partes[partes.length - 1].substring(0, 1) : "");
        return iniciales.toUpperCase();
    }
}
