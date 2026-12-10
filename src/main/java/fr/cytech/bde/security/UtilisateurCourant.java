package fr.cytech.bde.security;

import fr.cytech.bde.domain.Utilisateur;
import fr.cytech.bde.repository.UtilisateurRepository;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Donne accès au compte authentifié de la requête courante.
 *
 * <p>Ce composant centralise la lecture du contexte Spring Security afin que
 * les services puissent filtrer systématiquement les données par propriétaire
 * sans dépendre des contrôleurs.</p>
 */
@Component
public class UtilisateurCourant {

    private final UtilisateurRepository utilisateurRepository;

    public UtilisateurCourant(UtilisateurRepository utilisateurRepository) {
        this.utilisateurRepository = utilisateurRepository;
    }

    public Long id() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            throw new IllegalStateException("Aucun utilisateur authentifié.");
        }
        if (authentication.getPrincipal() instanceof UtilisateurPrincipal principal) {
            return principal.getId();
        }
        throw new IllegalStateException("Le compte connecté n'est pas un compte applicatif.");
    }

    /**
     * Référence JPA du propriétaire courant, utilisable pour renseigner une
     * association sans requête supplémentaire.
     */
    public Utilisateur utilisateur() {
        return utilisateurRepository.getReferenceById(id());
    }
}
