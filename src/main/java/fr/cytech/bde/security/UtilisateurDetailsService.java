package fr.cytech.bde.security;

import fr.cytech.bde.service.UtilisateurService;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Fournit les comptes à Spring Security à partir de la base applicative.
 * La connexion accepte indifféremment l'adresse e-mail ou l'identifiant.
 */
@Service
public class UtilisateurDetailsService implements UserDetailsService {

    private final UtilisateurService utilisateurService;

    public UtilisateurDetailsService(UtilisateurService utilisateurService) {
        this.utilisateurService = utilisateurService;
    }

    @Override
    public UserDetails loadUserByUsername(String login) throws UsernameNotFoundException {
        return utilisateurService.trouverParLogin(login)
                .map(UtilisateurPrincipal::depuis)
                .orElseThrow(() -> new UsernameNotFoundException("Identifiants invalides."));
    }
}
