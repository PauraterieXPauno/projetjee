package fr.cytech.bde.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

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
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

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
        mockMvc.perform(get("/").with(user("demo").roles("USER")))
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
