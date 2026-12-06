package com.example.ejemplodemo.Repository;

import com.example.ejemplodemo.model.EventoLibro;
import com.example.ejemplodemo.model.Libro;
import com.example.ejemplodemo.model.TipoEvento;
import com.example.ejemplodemo.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

// En todas las consultas, escritorId nulo significa "toda la plataforma" (vista del administrador)
@Repository
public interface EventoLibroRepository extends JpaRepository<EventoLibro, Long> {

    // Evita contar varias veces al mismo lector que recarga la página
    boolean existsByLibroAndUsuarioAndTipoAndFechaAfter(Libro libro, Usuario usuario, TipoEvento tipo, LocalDateTime fecha);

    @Query("""
            select e.libro.id as id, e.tipo as tipo, count(e) as total
            from EventoLibro e
            where e.fecha >= :desde and e.fecha < :hasta
              and (:escritorId is null or e.libro.escritor.id = :escritorId)
            group by e.libro.id, e.tipo
            """)
    List<ConteoEvento> contarPorLibro(@Param("desde") LocalDateTime desde,
                                      @Param("hasta") LocalDateTime hasta,
                                      @Param("escritorId") Long escritorId);

    @Query("""
            select e.libro.id as id, count(distinct e.usuario.id) as total
            from EventoLibro e
            where e.fecha >= :desde and e.fecha < :hasta
              and (:escritorId is null or e.libro.escritor.id = :escritorId)
            group by e.libro.id
            """)
    List<ConteoPorId> contarLectoresPorLibro(@Param("desde") LocalDateTime desde,
                                             @Param("hasta") LocalDateTime hasta,
                                             @Param("escritorId") Long escritorId);

    @Query("""
            select count(distinct e.usuario.id)
            from EventoLibro e
            where e.fecha >= :desde and e.fecha < :hasta
              and (:escritorId is null or e.libro.escritor.id = :escritorId)
            """)
    long contarLectores(@Param("desde") LocalDateTime desde,
                        @Param("hasta") LocalDateTime hasta,
                        @Param("escritorId") Long escritorId);

    @Query("""
            select e.libro.escritor.id as id, e.tipo as tipo, count(e) as total
            from EventoLibro e
            where e.fecha >= :desde and e.libro.escritor is not null
            group by e.libro.escritor.id, e.tipo
            """)
    List<ConteoEvento> contarPorEscritor(@Param("desde") LocalDateTime desde);

    @Query("""
            select e.tipo as tipo, e.fecha as fecha
            from EventoLibro e
            where e.fecha >= :desde and (:escritorId is null or e.libro.escritor.id = :escritorId)
            """)
    List<MarcaEvento> marcasDesde(@Param("desde") LocalDateTime desde, @Param("escritorId") Long escritorId);

    @Modifying
    @Query("delete from EventoLibro e where e.libro = :libro")
    void eliminarDeLibro(@Param("libro") Libro libro);

    // Al eliminar una cuenta de lector sus visitas se conservan como anónimas
    @Modifying
    @Query("update EventoLibro e set e.usuario = null where e.usuario = :usuario")
    void desvincularUsuario(@Param("usuario") Usuario usuario);
}
