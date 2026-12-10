package fr.cytech.bde.repository;

import fr.cytech.bde.domain.DossierAdmin;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DossierAdminRepository extends JpaRepository<DossierAdmin, Long> {

    List<DossierAdmin> findByProprietaireIdOrderByNomAsc(Long proprietaireId);

    Optional<DossierAdmin> findByIdAndProprietaireId(Long id, Long proprietaireId);

    long countByProprietaireId(Long proprietaireId);
}
