package com.example.ejemplodemo.Repository;

import com.example.ejemplodemo.model.Rol;
import com.example.ejemplodemo.model.TipoAcceso;
import com.example.ejemplodemo.model.Usuario;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {
    Optional<Usuario> findByCorreo(String correo);

    boolean existsByCorreo(String correo);

    boolean existsByCorreoIgnoreCase(String correo);

    boolean existsByCorreoIgnoreCaseAndIdNot(String correo, Long id);

    long countByRol(Rol rol);

    List<Usuario> findByRol(Rol rol);

    long countByActivoTrue();

    List<Usuario> findByRol_AccesoAndActivoTrueOrderByNombreAsc(TipoAcceso acceso);

    // Administradores activos sin contar a un usuario (para no dejar el sistema sin administradores)
    @Query("select count(u) from Usuario u where u.activo = true and u.rol.acceso = :acceso and u.id <> :usuarioId")
    long contarActivosPorAccesoExcepto(@Param("acceso") TipoAcceso acceso, @Param("usuarioId") Long usuarioId);

    // Usuarios activos con ese acceso que pertenecen a otros roles
    @Query("select count(u) from Usuario u where u.activo = true and u.rol.acceso = :acceso and u.rol <> :rol")
    long contarActivosPorAccesoFueraDeRol(@Param("acceso") TipoAcceso acceso, @Param("rol") Rol rol);

    @Query("select u.rol.id as id, count(u) as total from Usuario u group by u.rol.id")
    List<ConteoPorId> contarPorRol();

    // Búsqueda del panel: cada filtro se ignora cuando llega nulo. plan: PREMIUM o GRATUITO (los administradores no tienen plan)
    @Query(value = """
            select u from Usuario u left join u.rol r
            where (:texto is null or lower(u.nombre) like :texto or lower(u.correo) like :texto)
              and (:rolId is null or r.id = :rolId)
              and (:activo is null or u.activo = :activo)
              and (:plan is null
                   or (:plan = 'PREMIUM' and (r is null or r.acceso <> :admin) and u.premiumHasta > :ahora)
                   or (:plan = 'GRATUITO' and (r is null or r.acceso <> :admin) and (u.premiumHasta is null or u.premiumHasta <= :ahora)))
            """,
            countQuery = """
            select count(u) from Usuario u left join u.rol r
            where (:texto is null or lower(u.nombre) like :texto or lower(u.correo) like :texto)
              and (:rolId is null or r.id = :rolId)
              and (:activo is null or u.activo = :activo)
              and (:plan is null
                   or (:plan = 'PREMIUM' and (r is null or r.acceso <> :admin) and u.premiumHasta > :ahora)
                   or (:plan = 'GRATUITO' and (r is null or r.acceso <> :admin) and (u.premiumHasta is null or u.premiumHasta <= :ahora)))
            """)
    Page<Usuario> buscar(@Param("texto") String texto,
                         @Param("rolId") Long rolId,
                         @Param("activo") Boolean activo,
                         @Param("plan") String plan,
                         @Param("admin") TipoAcceso admin,
                         @Param("ahora") LocalDateTime ahora,
                         Pageable pageable);

    // Cuentas con plan (todas menos las de administrador) agrupadas por tipo de acceso
    @Query("select r.acceso as acceso, count(u) as total from Usuario u join u.rol r where r.acceso <> :admin group by r.acceso")
    List<ConteoPorAcceso> contarConPlanPorAcceso(@Param("admin") TipoAcceso admin);

    // Cuentas Premium vigentes agrupadas por tipo de acceso (sin administradores)
    @Query("""
            select r.acceso as acceso, count(u) as total from Usuario u join u.rol r
            where r.acceso <> :admin and u.premiumHasta > :ahora
            group by r.acceso
            """)
    List<ConteoPorAcceso> contarPremiumPorAcceso(@Param("admin") TipoAcceso admin, @Param("ahora") LocalDateTime ahora);

    // Premium que terminan dentro de [desde, hasta), del más próximo al más lejano
    @Query("""
            select u from Usuario u join u.rol r
            where r.acceso <> :admin and u.premiumHasta > :desde and u.premiumHasta <= :hasta
            order by u.premiumHasta asc
            """)
    List<Usuario> premiumQueVencen(@Param("admin") TipoAcceso admin,
                                   @Param("desde") LocalDateTime desde,
                                   @Param("hasta") LocalDateTime hasta);
}
