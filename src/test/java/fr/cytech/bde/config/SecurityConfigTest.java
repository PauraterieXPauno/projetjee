package fr.cytech.bde.config;

import fr.cytech.bde.domain.Utilisateur;
import fr.cytech.bde.security.UtilisateurPrincipal;
import fr.cytech.bde.service.UtilisateurService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.endsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SecurityConfigTest {

    private static final String MOT_DE_PASSE = "MotDePasse123!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UtilisateurService utilisateurService;

    @Test
    void affichePageConnexionPourVisiteurAnonyme() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("login"))
                .andExpect(content().string(containsString("name=\"_csrf\"")));
    }

    @Test
    void redirigeRoutesProtegeesVersConnexion() throws Exception {
        mockMvc.perform(get("/membres"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", endsWith("/")));

        mockMvc.perform(get("/api/v1/membres"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", endsWith("/")));

        mockMvc.perform(get("/inscription"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", endsWith("/")));

        mockMvc.perform(get("/h2-console"))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", endsWith("/")));
    }

    @Test
    void autoriseAccesRessourcesStatiques() throws Exception {
        mockMvc.perform(get("/css/app.css"))
                .andExpect(status().isOk());
    }

    @Test
    void autoriseTableauBordPourUtilisateurAuthentifie() throws Exception {
        Utilisateur utilisateur = utilisateurService.creer(
                "dashboard@example.com", "dashboard", MOT_DE_PASSE);

        mockMvc.perform(get("/").with(user(UtilisateurPrincipal.depuis(utilisateur))))
                .andExpect(status().isOk())
                .andExpect(view().name("home"));
    }

    @Test
    void refuseConnexionSansJetonCsrf() throws Exception {
        mockMvc.perform(post("/connexion")
                        .param("username", "inconnu")
                        .param("password", "mot-de-passe"))
                .andExpect(status().isForbidden());
    }

    @Test
    void redirigeVersErreurPourIdentifiantsInvalides() throws Exception {
        mockMvc.perform(post("/connexion")
                        .with(csrf())
                        .param("username", "inconnu")
                        .param("password", "mot-de-passe"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/?error"));
    }
}
