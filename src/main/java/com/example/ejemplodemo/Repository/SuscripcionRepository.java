package com.example.ejemplodemo.Repository;

import com.example.ejemplodemo.model.OrigenSuscripcion;
import com.example.ejemplodemo.model.Suscripcion;
import com.example.ejemplodemo.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface SuscripcionRepository extends JpaRepository<Suscripcion, Long> {

    List<Suscripcion> findByUsuarioOrderByFechaRegistroDesc(Usuario usuario);

    Optional<Suscripcion> findByIdAndUsuario(Long id, Usuario usuario);

    boolean existsByCodigoOperacion(String codigoOperacion);

    List<Suscripcion> findTop10ByOrderByFechaRegistroDescIdDesc();

    List<Suscripcion> findByOrigenAndFechaRegistroGreaterThanEqual(OrigenSuscripcion origen, LocalDateTime desde);

    // Suscripciones que todavía dan (o darán) Premium: sin cancelar y con fin en el futuro
    @Query("select s from Suscripcion s where s.usuario = :usuario and s.fechaCancelacion is null and s.fechaFin > :ahora")
    List<Suscripcion> vigentesDe(@Param("usuario") Usuario usuario, @Param("ahora") LocalDateTime ahora);

    @Query("""
            select s.origen as origen, count(s) as total, sum(s.montoTotal) as monto, sum(s.meses) as meses
            from Suscripcion s
            where s.fechaRegistro >= :desde and s.fechaRegistro < :hasta
            group by s.origen
            """)
    List<TotalesSuscripcion> totalesPorOrigen(@Param("desde") LocalDateTime desde, @Param("hasta") LocalDateTime hasta);

    // Al eliminar una cuenta, sus suscripciones quedan anónimas para no alterar las estadísticas de ingresos
    @Modifying
    @Query("update Suscripcion s set s.usuario = null where s.usuario = :usuario")
    void desvincularUsuario(@Param("usuario") Usuario usuario);

    @Modifying
    @Query("update Suscripcion s set s.otorgadaPor = null where s.otorgadaPor = :usuario")
    void desvincularOtorgante(@Param("usuario") Usuario usuario);
}
