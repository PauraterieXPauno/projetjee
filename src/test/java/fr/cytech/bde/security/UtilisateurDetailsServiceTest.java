package fr.cytech.bde.security;

import fr.cytech.bde.domain.Utilisateur;
import fr.cytech.bde.repository.UtilisateurRepository;
import fr.cytech.bde.service.UtilisateurService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class UtilisateurDetailsServiceTest {

    private static final String MOT_DE_PASSE = "MotDePasse123!";

    @Autowired
    private UtilisateurService utilisateurService;

    @Autowired
    private UtilisateurRepository utilisateurRepository;

    @Autowired
    private UserDetailsService userDetailsService;

    @Test
    void chargeUnUtilisateurParEmail() {
        Utilisateur utilisateur = utilisateurService.creer(
                "demo@example.com", "demo", MOT_DE_PASSE);

        UserDetails details = userDetailsService.loadUserByUsername("DEMO@EXAMPLE.COM");

        assertThat(details).isInstanceOf(UtilisateurPrincipal.class);
        assertThat(details.getUsername()).isEqualTo("demo");
        assertThat(details.getPassword()).isEqualTo(utilisateur.getMotDePasseHash());
        assertThat(details.getAuthorities())
                .extracting("authority")
                .containsExactly("ROLE_USER");
    }

    @Test
    void chargeUnUtilisateurParIdentifiant() {
        utilisateurService.creer("demo@example.com", "demo", MOT_DE_PASSE);

        UserDetails details = userDetailsService.loadUserByUsername("DEMO");

        assertThat(details.getUsername()).isEqualTo("demo");
        assertThat(((UtilisateurPrincipal) details).getEmail()).isEqualTo("demo@example.com");
    }

    @Test
    void refuseUnLoginInconnu() {
        assertThatThrownBy(() -> userDetailsService.loadUserByUsername("inconnu"))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void signaleUnCompteDesactive() {
        Utilisateur utilisateur = utilisateurService.creer(
                "demo@example.com", "demo", MOT_DE_PASSE);
        utilisateur.setActif(false);
        utilisateurRepository.save(utilisateur);

        UserDetails details = userDetailsService.loadUserByUsername("demo");

        assertThat(details.isEnabled()).isFalse();
    }
}
