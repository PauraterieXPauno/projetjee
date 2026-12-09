package fr.cytech.bde.repository;

import fr.cytech.bde.domain.Utilisateur;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UtilisateurRepository extends JpaRepository<Utilisateur, Long> {

    Optional<Utilisateur> findByEmailIgnoreCase(String email);

    Optional<Utilisateur> findByIdentifiantIgnoreCase(String identifiant);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByIdentifiantIgnoreCase(String identifiant);
}
