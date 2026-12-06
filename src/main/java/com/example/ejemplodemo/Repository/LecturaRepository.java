package com.example.ejemplodemo.Repository;

import com.example.ejemplodemo.model.Lectura;
import com.example.ejemplodemo.model.Libro;
import com.example.ejemplodemo.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface LecturaRepository extends JpaRepository<Lectura, Long> {
    List<Lectura> findByLectorOrderByFechaAgregadoDesc(Usuario lector);

    boolean existsByLectorAndLibro(Usuario lector, Libro libro);

    void deleteByLectorAndLibro(Usuario lector, Libro libro);

    long countByLector(Usuario lector);

    void deleteByLector(Usuario lector);

    void deleteByLibro(Libro libro);

    // Estadísticas: cuántas veces se guardó cada libro en una lista (escritorId nulo = toda la plataforma)
    @Query("""
            select l.libro.id as id, count(l) as total
            from Lectura l
            where l.fechaAgregado >= :desde and l.fechaAgregado < :hasta
              and (:escritorId is null or l.libro.escritor.id = :escritorId)
            group by l.libro.id
            """)
    List<ConteoPorId> contarPorLibro(@Param("desde") LocalDateTime desde,
                                     @Param("hasta") LocalDateTime hasta,
                                     @Param("escritorId") Long escritorId);

    @Query("""
            select l.libro.escritor.id as id, count(l) as total
            from Lectura l
            where l.fechaAgregado >= :desde and l.libro.escritor is not null
            group by l.libro.escritor.id
            """)
    List<ConteoPorId> contarPorEscritor(@Param("desde") LocalDateTime desde);

    @Query("""
            select l.fechaAgregado
            from Lectura l
            where l.fechaAgregado >= :desde and (:escritorId is null or l.libro.escritor.id = :escritorId)
            """)
    List<LocalDateTime> fechasDesde(@Param("desde") LocalDateTime desde, @Param("escritorId") Long escritorId);
}
