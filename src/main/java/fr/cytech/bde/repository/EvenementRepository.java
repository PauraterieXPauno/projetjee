package fr.cytech.bde.repository;

import fr.cytech.bde.domain.Evenement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EvenementRepository extends JpaRepository<Evenement, Long> {

    List<Evenement> findByProprietaireIdOrderByDateDescIdDesc(Long proprietaireId);

    Optional<Evenement> findByIdAndProprietaireId(Long id, Long proprietaireId);

    long countByProprietaireId(Long proprietaireId);
}
