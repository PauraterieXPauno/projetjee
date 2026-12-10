package fr.cytech.bde.repository;

import fr.cytech.bde.domain.LigneTresorerie;
import fr.cytech.bde.domain.enums.StatutLigne;
import fr.cytech.bde.domain.enums.TypeLigne;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface LigneTresorerieRepository extends JpaRepository<LigneTresorerie, Long> {

    List<LigneTresorerie> findByProprietaireIdOrderByDateOperationDescIdDesc(Long proprietaireId);

    Optional<LigneTresorerie> findByIdAndProprietaireId(Long id, Long proprietaireId);

    List<LigneTresorerie> findByProprietaireIdAndEvenementIdOrderByDateOperationDescIdDesc(
            Long proprietaireId, Long evenementId);

    List<LigneTresorerie> findByProprietaireIdAndEvenementIsNullOrderByDateOperationDescIdDesc(
            Long proprietaireId);

    List<LigneTresorerie> findByProprietaireIdAndDocumentJustificatifId(
            Long proprietaireId, Long documentId);

    List<LigneTresorerie> findByProprietaireIdAndCreateurIdOrderByDateOperationDescIdDesc(
            Long proprietaireId, Long membreId);

    List<LigneTresorerie> findByEvenementIdOrderByDateOperationDescIdDesc(Long evenementId);

    boolean existsByProprietaireIdAndEvenementIdAndStatut(
            Long proprietaireId, Long evenementId, StatutLigne statut);

    boolean existsByEvenementIdAndStatut(Long evenementId, StatutLigne statut);

    boolean existsByEvenementIdAndDocumentJustificatifId(Long evenementId, Long documentId);

    boolean existsByDocumentJustificatifId(Long documentId);

    boolean existsByProprietaireIdAndCreateurId(Long proprietaireId, Long membreId);

    boolean existsByProprietaireIdAndDocumentJustificatifId(Long proprietaireId, Long documentId);

    long countByProprietaireId(Long proprietaireId);

    long countByEvenementId(Long evenementId);

    long countByEvenementIdAndStatut(Long evenementId, StatutLigne statut);

    long countByProprietaireIdAndEvenementId(Long proprietaireId, Long evenementId);

    long countByProprietaireIdAndEvenementIdAndStatut(
            Long proprietaireId, Long evenementId, StatutLigne statut);

    long countByProprietaireIdAndStatut(Long proprietaireId, StatutLigne statut);

    @Query("""
            select coalesce(sum(l.montant), 0)
            from LigneTresorerie l
            where l.proprietaire.id = :proprietaireId
              and l.type = :type and l.statut = :statut
            """)
    BigDecimal sumMontantByTypeAndStatut(@Param("proprietaireId") Long proprietaireId,
                                          @Param("type") TypeLigne type,
                                          @Param("statut") StatutLigne statut);

    @Query("""
            select coalesce(sum(l.montant), 0)
            from LigneTresorerie l
            where l.proprietaire.id = :proprietaireId and l.statut = :statut
            """)
    BigDecimal sumMontantByStatut(@Param("proprietaireId") Long proprietaireId,
                                  @Param("statut") StatutLigne statut);

    @Query("""
            select coalesce(sum(l.montant), 0)
            from LigneTresorerie l
            where l.proprietaire.id = :proprietaireId
              and l.evenement.id = :evenementId
              and l.type = :type and l.statut = :statut
            """)
    BigDecimal sumMontantForEvenement(@Param("proprietaireId") Long proprietaireId,
                                      @Param("evenementId") Long evenementId,
                                      @Param("type") TypeLigne type,
                                      @Param("statut") StatutLigne statut);

    @Query("""
            select coalesce(sum(l.montant), 0)
            from LigneTresorerie l
            where l.proprietaire.id = :proprietaireId
              and l.evenement.id = :evenementId
              and l.statut = :statut
            """)
    BigDecimal sumMontantForEvenementByStatut(@Param("proprietaireId") Long proprietaireId,
                                               @Param("evenementId") Long evenementId,
                                               @Param("statut") StatutLigne statut);

    @Query("""
            select coalesce(sum(l.montant), 0)
            from LigneTresorerie l
            where l.evenement.id = :evenementId
              and l.type = :type and l.statut = :statut
            """)
    BigDecimal sumMontantEvenement(@Param("evenementId") Long evenementId,
                                   @Param("type") TypeLigne type,
                                   @Param("statut") StatutLigne statut);

    @Query("""
            select coalesce(sum(l.montant), 0)
            from LigneTresorerie l
            where l.evenement.id = :evenementId and l.statut = :statut
            """)
    BigDecimal sumMontantEvenementByStatut(@Param("evenementId") Long evenementId,
                                           @Param("statut") StatutLigne statut);

    @Query("""
            select count(l)
            from LigneTresorerie l
            join l.evenement e
            left join e.invites i
            where l.documentJustificatif.id = :documentId
              and (e.proprietaire.id = :utilisateurId or i.id = :utilisateurId)
            """)
    long countDocumentJustificatifDansEvenementAccessible(
            @Param("documentId") Long documentId,
            @Param("utilisateurId") Long utilisateurId);
}
