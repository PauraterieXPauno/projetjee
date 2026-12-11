package fr.cytech.bde.service;

import fr.cytech.bde.domain.Utilisateur;
import fr.cytech.bde.service.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class UtilisateurServiceTest {

    private static final String MOT_DE_PASSE = "MotDePasse123!";

    @Autowired
    private UtilisateurService utilisateurService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void creeUnUtilisateurAvecMotDePasseHache() {
        Utilisateur utilisateur = utilisateurService.creer(
                "demo@example.com", "demo", MOT_DE_PASSE);

        assertThat(utilisateur.getId()).isNotNull();
        assertThat(utilisateur.getMotDePasseHash()).isNotEqualTo(MOT_DE_PASSE);
        assertThat(passwordEncoder.matches(MOT_DE_PASSE, utilisateur.getMotDePasseHash())).isTrue();
        assertThat(utilisateur.isActif()).isTrue();
        assertThat(utilisateur.getDateCreation()).isNotNull();
    }

    @Test
    void normaliseEmailEtIdentifiant() {
        Utilisateur utilisateur = utilisateurService.creer(
                "  Demo@Example.COM ", " DemoUser ", MOT_DE_PASSE);

        assertThat(utilisateur.getEmail()).isEqualTo("demo@example.com");
        assertThat(utilisateur.getIdentifiant()).isEqualTo("demouser");
    }

    @Test
    void refuseEmailDejaUtilise() {
        utilisateurService.creer("alice@example.com", "alice", MOT_DE_PASSE);

        assertThatThrownBy(() -> utilisateurService.creer(
                "ALICE@EXAMPLE.COM", "autre", MOT_DE_PASSE))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("e-mail");
    }

    @Test
    void refuseIdentifiantDejaUtilise() {
        utilisateurService.creer("alice@example.com", "alice", MOT_DE_PASSE);

        assertThatThrownBy(() -> utilisateurService.creer(
                "autre@example.com", "ALICE", MOT_DE_PASSE))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("identifiant");
    }

    @Test
    void refuseCollisionEntreEmailEtIdentifiant() {
        utilisateurService.creer("contact@example.com", "contact", MOT_DE_PASSE);

        assertThatThrownBy(() -> utilisateurService.creer(
                "autre@example.com", "CONTACT@EXAMPLE.COM", MOT_DE_PASSE))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("identifiant");
    }

    @Test
    void refuseMotDePasseTropCourt() {
        assertThatThrownBy(() -> utilisateurService.creer(
                "demo@example.com", "demo", "court"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("12 caractères");
    }

    @Test
    void refuseMotDePasseTropLongEnOctets() {
        String motDePasse = "é".repeat(40); // 40 caractères, mais 80 octets en UTF-8

        assertThatThrownBy(() -> utilisateurService.creer(
                "demo@example.com", "demo", motDePasse))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("72 octets");
    }

    @Test
    void accepteMotDePasseAccentueJusquA72Octets() {
        String motDePasse = "é".repeat(36); // exactement 72 octets en UTF-8

        Utilisateur utilisateur = utilisateurService.creer(
                "demo@example.com", "demo", motDePasse);

        assertThat(passwordEncoder.matches(motDePasse, utilisateur.getMotDePasseHash())).isTrue();
    }

    @Test
    void modifieEmailEtIdentifiant() {
        Utilisateur utilisateur = utilisateurService.creer(
                "demo@example.com", "demo", MOT_DE_PASSE);

        Utilisateur misAJour = utilisateurService.modifierIdentite(
                utilisateur.getId(), " New@Example.com ", " NewLogin ");

        assertThat(misAJour.getEmail()).isEqualTo("new@example.com");
        assertThat(misAJour.getIdentifiant()).isEqualTo("newlogin");
    }

    @Test
    void refuseIdentifiantDejaUtiliseLorsDeLaModification() {
        utilisateurService.creer("alice@example.com", "alice", MOT_DE_PASSE);
        Utilisateur bob = utilisateurService.creer("bob@example.com", "bob", MOT_DE_PASSE);

        assertThatThrownBy(() -> utilisateurService.modifierIdentite(
                bob.getId(), "bob@example.com", "alice"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("identifiant");
    }

    @Test
    void changeMotDePasseApresVerificationDeLActuel() {
        Utilisateur utilisateur = utilisateurService.creer(
                "demo@example.com", "demo", MOT_DE_PASSE);

        assertThatThrownBy(() -> utilisateurService.changerMotDePasse(
                utilisateur.getId(), "MauvaisMotDePasse123!", "NouveauMotDePasse456!"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("actuel");

        utilisateurService.changerMotDePasse(
                utilisateur.getId(), MOT_DE_PASSE, "NouveauMotDePasse456!");

        Utilisateur misAJour = utilisateurService.trouver(utilisateur.getId());
        assertThat(passwordEncoder.matches(
                "NouveauMotDePasse456!", misAJour.getMotDePasseHash())).isTrue();
    }
}
