package fr.cytech.bde.web.mvc;

import fr.cytech.bde.domain.Utilisateur;
import fr.cytech.bde.repository.UtilisateurRepository;
import fr.cytech.bde.security.UtilisateurPrincipal;
import fr.cytech.bde.service.UtilisateurService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CompteControllerTest {

    private static final String MOT_DE_PASSE = "MotDePasse123!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UtilisateurService utilisateurService;

    @Autowired
    private UtilisateurRepository utilisateurRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void affichePageComptePourUtilisateurAuthentifie() throws Exception {
        Utilisateur utilisateur = creer("demo@example.com", "demo");

        mockMvc.perform(get("/compte").with(user(UtilisateurPrincipal.depuis(utilisateur))))
                .andExpect(status().isOk())
                .andExpect(view().name("compte"))
                .andExpect(model().attributeExists("utilisateur", "identiteForm", "motDePasseForm"));
    }

    @Test
    void modifieEmailEtIdentifiant() throws Exception {
        Utilisateur utilisateur = creer("demo@example.com", "demo");

        mockMvc.perform(post("/compte/identite").with(csrf())
                        .with(user(UtilisateurPrincipal.depuis(utilisateur)))
                        .param("email", "Nouvelle@Example.com")
                        .param("identifiant", "NouvelIdentifiant"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/compte"))
                .andExpect(flash().attributeExists("succes"));

        Utilisateur misAJour = utilisateurRepository.findById(utilisateur.getId()).orElseThrow();
        assertThat(misAJour.getEmail()).isEqualTo("nouvelle@example.com");
        assertThat(misAJour.getIdentifiant()).isEqualTo("nouvelidentifiant");
    }

    @Test
    void refuseIdentifiantDejaUtilise() throws Exception {
        Utilisateur utilisateur = creer("demo@example.com", "demo");
        creer("bob@example.com", "bob");

        mockMvc.perform(post("/compte/identite").with(csrf())
                        .with(user(UtilisateurPrincipal.depuis(utilisateur)))
                        .param("email", "demo@example.com")
                        .param("identifiant", "bob"))
                .andExpect(status().isOk())
                .andExpect(view().name("compte"))
                .andExpect(model().attributeHasErrors("identiteForm"));

        Utilisateur inchange = utilisateurRepository.findById(utilisateur.getId()).orElseThrow();
        assertThat(inchange.getIdentifiant()).isEqualTo("demo");
    }

    @Test
    void changeMotDePasseApresVerificationDeLActuel() throws Exception {
        Utilisateur utilisateur = creer("demo@example.com", "demo");
        String nouveau = "NouveauMotDePasse456!";

        mockMvc.perform(post("/compte/mot-de-passe").with(csrf())
                        .with(user(UtilisateurPrincipal.depuis(utilisateur)))
                        .param("actuel", MOT_DE_PASSE)
                        .param("nouveau", nouveau)
                        .param("confirmation", nouveau))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/compte"))
                .andExpect(flash().attributeExists("succes"));

        Utilisateur misAJour = utilisateurRepository.findById(utilisateur.getId()).orElseThrow();
        assertThat(passwordEncoder.matches(nouveau, misAJour.getMotDePasseHash())).isTrue();
        assertThat(passwordEncoder.matches(MOT_DE_PASSE, misAJour.getMotDePasseHash())).isFalse();
    }

    @Test
    void refuseMotDePasseActuelIncorrect() throws Exception {
        Utilisateur utilisateur = creer("demo@example.com", "demo");

        mockMvc.perform(post("/compte/mot-de-passe").with(csrf())
                        .with(user(UtilisateurPrincipal.depuis(utilisateur)))
                        .param("actuel", "MauvaisMotDePasse123!")
                        .param("nouveau", "NouveauMotDePasse456!")
                        .param("confirmation", "NouveauMotDePasse456!"))
                .andExpect(status().isOk())
                .andExpect(view().name("compte"))
                .andExpect(model().attributeHasFieldErrors("motDePasseForm", "actuel"));

        Utilisateur inchange = utilisateurRepository.findById(utilisateur.getId()).orElseThrow();
        assertThat(passwordEncoder.matches(MOT_DE_PASSE, inchange.getMotDePasseHash())).isTrue();
    }

    @Test
    void refuseConfirmationDifferente() throws Exception {
        Utilisateur utilisateur = creer("demo@example.com", "demo");

        mockMvc.perform(post("/compte/mot-de-passe").with(csrf())
                        .with(user(UtilisateurPrincipal.depuis(utilisateur)))
                        .param("actuel", MOT_DE_PASSE)
                        .param("nouveau", "NouveauMotDePasse456!")
                        .param("confirmation", "AutreMotDePasse789!"))
                .andExpect(status().isOk())
                .andExpect(view().name("compte"))
                .andExpect(model().attributeHasFieldErrors("motDePasseForm", "confirmation"));
    }

    private Utilisateur creer(String email, String identifiant) {
        return utilisateurService.creer(email, identifiant, MOT_DE_PASSE);
    }
}
