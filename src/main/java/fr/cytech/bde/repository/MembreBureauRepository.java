package fr.cytech.bde.repository;

import fr.cytech.bde.domain.MembreBureau;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MembreBureauRepository extends JpaRepository<MembreBureau, Long> {

    List<MembreBureau> findByProprietaireIdOrderByNomAscPrenomAsc(Long proprietaireId);

    Optional<MembreBureau> findByIdAndProprietaireId(Long id, Long proprietaireId);

    Optional<MembreBureau> findByEmailIgnoreCaseAndProprietaireId(String email, Long proprietaireId);

    boolean existsByEmailIgnoreCaseAndProprietaireId(String email, Long proprietaireId);

    long countByProprietaireId(Long proprietaireId);
}
