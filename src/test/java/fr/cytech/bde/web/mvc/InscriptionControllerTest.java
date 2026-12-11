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
import static org.hamcrest.Matchers.endsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class InscriptionControllerTest {

    private static final String MOT_DE_PASSE = "MotDePasse123!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UtilisateurRepository utilisateurRepository;

    @Autowired
    private UtilisateurService utilisateurService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void afficheFormulairePourAdministrateur() throws Exception {
        Utilisateur admin = administrateur();

        mockMvc.perform(get("/inscription").with(user(principal(admin))))
                .andExpect(status().isOk())
                .andExpect(view().name("inscription"))
                .andExpect(model().attributeExists("inscriptionForm"));
    }

    @Test
    void refuseFormulairePourUtilisateurNonAdministrateur() throws Exception {
        Utilisateur utilisateur = creer("alice@example.com", "alice");

        mockMvc.perform(get("/inscription").with(user(principal(utilisateur))))
                .andExpect(status().isForbidden());
    }

    @Test
    void creeCompteEtRedirigeVersFormulaireAdministrateur() throws Exception {
        Utilisateur admin = administrateur();

        mockMvc.perform(post("/inscription").with(csrf()).with(user(principal(admin)))
                        .param("email", "alice@example.com")
                        .param("identifiant", "alice")
                        .param("motDePasse", MOT_DE_PASSE)
                        .param("confirmation", MOT_DE_PASSE))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/inscription"))
                .andExpect(flash().attributeExists("succes"));

        Utilisateur utilisateur = utilisateurRepository
                .findByEmailIgnoreCase("alice@example.com")
                .orElseThrow();
        assertThat(utilisateur.getIdentifiant()).isEqualTo("alice");
        assertThat(passwordEncoder.matches(MOT_DE_PASSE, utilisateur.getMotDePasseHash())).isTrue();
    }

    @Test
    void refuseCreationParUtilisateurNonAdministrateur() throws Exception {
        Utilisateur utilisateur = creer("alice@example.com", "alice");

        mockMvc.perform(post("/inscription").with(csrf()).with(user(principal(utilisateur)))
                        .param("email", "bob@example.com")
                        .param("identifiant", "bob")
                        .param("motDePasse", MOT_DE_PASSE)
                        .param("confirmation", MOT_DE_PASSE))
                .andExpect(status().isForbidden());

        assertThat(utilisateurRepository.findByEmailIgnoreCase("bob@example.com")).isEmpty();
    }

    @Test
    void redirigeVisiteurAnonymeVersConnexion() throws Exception {
        mockMvc.perform(get("/inscription"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", endsWith("/")));

        mockMvc.perform(post("/inscription").with(csrf())
                        .param("email", "alice@example.com")
                        .param("identifiant", "alice")
                        .param("motDePasse", MOT_DE_PASSE)
                        .param("confirmation", MOT_DE_PASSE))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", endsWith("/")));
    }

    @Test
    void refuseCreationSansJetonCsrf() throws Exception {
        Utilisateur admin = administrateur();

        mockMvc.perform(post("/inscription").with(user(principal(admin)))
                        .param("email", "alice@example.com")
                        .param("identifiant", "alice")
                        .param("motDePasse", MOT_DE_PASSE)
                        .param("confirmation", MOT_DE_PASSE))
                .andExpect(status().isForbidden());

        assertThat(utilisateurRepository.findByEmailIgnoreCase("alice@example.com")).isEmpty();
    }

    @Test
    void refuseAdresseEmailInvalide() throws Exception {
        Utilisateur admin = administrateur();

        mockMvc.perform(post("/inscription").with(csrf()).with(user(principal(admin)))
                        .param("email", "pas-un-email")
                        .param("identifiant", "alice")
                        .param("motDePasse", MOT_DE_PASSE)
                        .param("confirmation", MOT_DE_PASSE))
                .andExpect(status().isOk())
                .andExpect(view().name("inscription"))
                .andExpect(model().attributeHasFieldErrors("inscriptionForm", "email"));

        assertThat(utilisateurRepository.findByEmailIgnoreCase("pas-un-email")).isEmpty();
    }

    @Test
    void refuseMotDePasseTropCourt() throws Exception {
        Utilisateur admin = administrateur();

        mockMvc.perform(post("/inscription").with(csrf()).with(user(principal(admin)))
                        .param("email", "alice@example.com")
                        .param("identifiant", "alice")
                        .param("motDePasse", "court")
                        .param("confirmation", "court"))
                .andExpect(status().isOk())
                .andExpect(view().name("inscription"))
                .andExpect(model().attributeHasFieldErrors("inscriptionForm", "motDePasse"));
    }

    @Test
    void refuseMotDePasseTropLongEnOctets() throws Exception {
        Utilisateur admin = administrateur();
        String motDePasse = "é".repeat(40); // 40 caractères, mais 80 octets en UTF-8

        mockMvc.perform(post("/inscription").with(csrf()).with(user(principal(admin)))
                        .param("email", "alice@example.com")
                        .param("identifiant", "alice")
                        .param("motDePasse", motDePasse)
                        .param("confirmation", motDePasse))
                .andExpect(status().isOk())
                .andExpect(view().name("inscription"))
                .andExpect(model().attributeHasFieldErrors("inscriptionForm", "motDePasse"));

        assertThat(utilisateurRepository.findByEmailIgnoreCase("alice@example.com")).isEmpty();
    }

    @Test
    void refuseConfirmationDifferente() throws Exception {
        Utilisateur admin = administrateur();

        mockMvc.perform(post("/inscription").with(csrf()).with(user(principal(admin)))
                        .param("email", "alice@example.com")
                        .param("identifiant", "alice")
                        .param("motDePasse", MOT_DE_PASSE)
                        .param("confirmation", "AutreMotDePasse456!"))
                .andExpect(status().isOk())
                .andExpect(view().name("inscription"))
                .andExpect(model().attributeHasFieldErrors("inscriptionForm", "confirmation"));

        assertThat(utilisateurRepository.findByEmailIgnoreCase("alice@example.com")).isEmpty();
    }

    @Test
    void refuseEmailDejaUtilise() throws Exception {
        creer("alice@example.com", "alice");
        Utilisateur admin = administrateur();

        mockMvc.perform(post("/inscription").with(csrf()).with(user(principal(admin)))
                        .param("email", "ALICE@example.com")
                        .param("identifiant", "autre")
                        .param("motDePasse", MOT_DE_PASSE)
                        .param("confirmation", MOT_DE_PASSE))
                .andExpect(status().isOk())
                .andExpect(view().name("inscription"))
                .andExpect(model().attributeHasErrors("inscriptionForm"));
    }

    private Utilisateur administrateur() {
        return creer("demo@example.com", "demo");
    }

    private Utilisateur creer(String email, String identifiant) {
        return utilisateurService.creer(email, identifiant, MOT_DE_PASSE);
    }

    private UtilisateurPrincipal principal(Utilisateur utilisateur) {
        return UtilisateurPrincipal.depuis(utilisateur);
    }
}
