package fr.cytech.bde.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Détermine si le compte connecté est l'administrateur de l'application.
 *
 * <p>Pour rester simple, l'administrateur est désigné par configuration
 * ({@code app.admin.login}) et non par un rôle stocké en base. La valeur peut
 * être un identifiant ou une adresse e-mail.</p>
 */
@Component
public class AdministrateurService {

    private final String loginAdministrateur;

    public AdministrateurService(@Value("${app.admin.login:demo}") String loginAdministrateur) {
        this.loginAdministrateur = loginAdministrateur == null ? "" : loginAdministrateur.trim();
    }

    public boolean estAdministrateur(UtilisateurPrincipal principal) {
        if (principal == null || loginAdministrateur.isBlank()) {
            return false;
        }
        return loginAdministrateur.equalsIgnoreCase(principal.getIdentifiant())
                || loginAdministrateur.equalsIgnoreCase(principal.getEmail());
    }

    public boolean estAdministrateurCourant() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)
                && authentication.getPrincipal() instanceof UtilisateurPrincipal principal
                && estAdministrateur(principal);
    }
}
