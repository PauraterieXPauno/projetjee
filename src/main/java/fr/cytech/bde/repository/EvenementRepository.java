package fr.cytech.bde.repository;

import fr.cytech.bde.domain.Evenement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface EvenementRepository extends JpaRepository<Evenement, Long> {

    @Query("""
            select distinct e
            from Evenement e
            left join e.invites i
            where e.proprietaire.id = :utilisateurId or i.id = :utilisateurId
            order by e.date desc, e.id desc
            """)
    List<Evenement> findAccessiblesPour(@Param("utilisateurId") Long utilisateurId);

    @Query("""
            select distinct e
            from Evenement e
            left join e.invites i
            where e.id = :id
              and (e.proprietaire.id = :utilisateurId or i.id = :utilisateurId)
            """)
    Optional<Evenement> findAccessibleParId(@Param("id") Long id,
                                            @Param("utilisateurId") Long utilisateurId);

    @Query("""
            select count(distinct e.id)
            from Evenement e
            left join e.invites i
            where e.proprietaire.id = :utilisateurId or i.id = :utilisateurId
            """)
    long countAccessiblesPour(@Param("utilisateurId") Long utilisateurId);
}
