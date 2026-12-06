package com.example.ejemplodemo.Repository;

import com.example.ejemplodemo.model.MetaEscritor;
import com.example.ejemplodemo.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MetaEscritorRepository extends JpaRepository<MetaEscritor, Long> {
    List<MetaEscritor> findByEscritorOrderByFechaCreacionDesc(Usuario escritor);

    // Un escritor solo puede ver o borrar sus propias metas
    Optional<MetaEscritor> findByIdAndEscritor(Long id, Usuario escritor);

    long countByEscritor(Usuario escritor);

    @Modifying
    @Query("delete from MetaEscritor m where m.escritor = :escritor")
    void eliminarDeEscritor(@Param("escritor") Usuario escritor);
}
