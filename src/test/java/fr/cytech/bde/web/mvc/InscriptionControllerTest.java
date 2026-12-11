package fr.cytech.bde.web.mvc;

import fr.cytech.bde.domain.Utilisateur;
import fr.cytech.bde.repository.UtilisateurRepository;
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
    void afficheFormulairePourVisiteurAnonyme() throws Exception {
        mockMvc.perform(get("/inscription"))
                .andExpect(status().isOk())
                .andExpect(view().name("inscription"))
                .andExpect(model().attributeExists("inscriptionForm"));
    }

    @Test
    void creeCompteEtRedirigeVersConnexion() throws Exception {
        mockMvc.perform(post("/inscription").with(csrf())
                        .param("email", "alice@example.com")
                        .param("identifiant", "alice")
                        .param("motDePasse", MOT_DE_PASSE)
                        .param("confirmation", MOT_DE_PASSE))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"))
                .andExpect(flash().attributeExists("succes"));

        Utilisateur utilisateur = utilisateurRepository
                .findByEmailIgnoreCase("alice@example.com")
                .orElseThrow();
        assertThat(utilisateur.getIdentifiant()).isEqualTo("alice");
        assertThat(passwordEncoder.matches(MOT_DE_PASSE, utilisateur.getMotDePasseHash())).isTrue();
    }

    @Test
    void refuseInscriptionSansJetonCsrf() throws Exception {
        mockMvc.perform(post("/inscription")
                        .param("email", "alice@example.com")
                        .param("identifiant", "alice")
                        .param("motDePasse", MOT_DE_PASSE)
                        .param("confirmation", MOT_DE_PASSE))
                .andExpect(status().isForbidden());

        assertThat(utilisateurRepository.count()).isZero();
    }

    @Test
    void refuseAdresseEmailInvalide() throws Exception {
        mockMvc.perform(post("/inscription").with(csrf())
                        .param("email", "pas-un-email")
                        .param("identifiant", "alice")
                        .param("motDePasse", MOT_DE_PASSE)
                        .param("confirmation", MOT_DE_PASSE))
                .andExpect(status().isOk())
                .andExpect(view().name("inscription"))
                .andExpect(model().attributeHasFieldErrors("inscriptionForm", "email"));

        assertThat(utilisateurRepository.count()).isZero();
    }

    @Test
    void refuseMotDePasseTropCourt() throws Exception {
        mockMvc.perform(post("/inscription").with(csrf())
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
        String motDePasse = "é".repeat(40); // 40 caractères, mais 80 octets en UTF-8

        mockMvc.perform(post("/inscription").with(csrf())
                        .param("email", "alice@example.com")
                        .param("identifiant", "alice")
                        .param("motDePasse", motDePasse)
                        .param("confirmation", motDePasse))
                .andExpect(status().isOk())
                .andExpect(view().name("inscription"))
                .andExpect(model().attributeHasFieldErrors("inscriptionForm", "motDePasse"));

        assertThat(utilisateurRepository.count()).isZero();
    }

    @Test
    void refuseConfirmationDifferente() throws Exception {
        mockMvc.perform(post("/inscription").with(csrf())
                        .param("email", "alice@example.com")
                        .param("identifiant", "alice")
                        .param("motDePasse", MOT_DE_PASSE)
                        .param("confirmation", "AutreMotDePasse456!"))
                .andExpect(status().isOk())
                .andExpect(view().name("inscription"))
                .andExpect(model().attributeHasFieldErrors("inscriptionForm", "confirmation"));

        assertThat(utilisateurRepository.count()).isZero();
    }

    @Test
    void refuseEmailDejaUtilise() throws Exception {
        utilisateurService.creer("alice@example.com", "alice", MOT_DE_PASSE);

        mockMvc.perform(post("/inscription").with(csrf())
                        .param("email", "ALICE@example.com")
                        .param("identifiant", "autre")
                        .param("motDePasse", MOT_DE_PASSE)
                        .param("confirmation", MOT_DE_PASSE))
                .andExpect(status().isOk())
                .andExpect(view().name("inscription"))
                .andExpect(model().attributeHasErrors("inscriptionForm"));
    }
}
