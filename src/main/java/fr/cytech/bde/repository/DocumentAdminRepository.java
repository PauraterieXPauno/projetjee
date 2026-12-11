package fr.cytech.bde.repository;

import fr.cytech.bde.domain.DocumentAdmin;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface DocumentAdminRepository extends JpaRepository<DocumentAdmin, Long> {

    List<DocumentAdmin> findByProprietaireIdOrderByDateCreationDescIdDesc(Long proprietaireId);

    List<DocumentAdmin> findByProprietaireIdAndDossierIsNullOrderByDateCreationDescIdDesc(Long proprietaireId);

    List<DocumentAdmin> findByProprietaireIdAndDossierIdOrderByDateCreationDescIdDesc(
            Long proprietaireId, Long dossierId);

    Optional<DocumentAdmin> findByIdAndProprietaireId(Long id, Long proprietaireId);

    long countByProprietaireId(Long proprietaireId);

    boolean existsByProprietaireIdAndDossierId(Long proprietaireId, Long dossierId);
}
