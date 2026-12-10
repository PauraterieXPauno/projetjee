package fr.cytech.bde.web;

import fr.cytech.bde.domain.Utilisateur;
import fr.cytech.bde.security.UtilisateurPrincipal;
import fr.cytech.bde.service.UtilisateurService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Vérifie qu'un utilisateur ne peut ni lister, ni consulter, ni associer les
 * données d'un autre utilisateur. Les accès directs à une ressource étrangère
 * doivent produire un 404, jamais un 403 qui révélerait son existence.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CloisonnementTest {

    private static final String MOT_DE_PASSE = "MotDePasse123!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UtilisateurService utilisateurService;

    @Test
    void chaqueUtilisateurNeVoitQueSesPropresRessources() throws Exception {
        Utilisateur alice = utilisateur("alice@example.com", "alice");
        Utilisateur bob = utilisateur("bob@example.com", "bob");

        long membreAlice = creerMembre(alice, "MembreAlice", "alice.membre@example.com");
        long membreBob = creerMembre(bob, "MembreBob", "bob.membre@example.com");
        long evenementAlice = creerEvenement(alice, "EvenementAlice");
        long evenementBob = creerEvenement(bob, "EvenementBob");
        long dossierAlice = creerDossier(alice, "DossierAlice");
        long dossierBob = creerDossier(bob, "DossierBob");
        long documentAlice = creerDocument(alice, "DocumentAlice");
        long documentBob = creerDocument(bob, "DocumentBob");
        long ligneAlice = creerLigne(alice, "LigneAlice", membreAlice);
        long ligneBob = creerLigne(bob, "LigneBob", membreBob);

        // Listes API : une seule ressource, celle du propriétaire.
        verifierListeApi(alice, "/api/v1/membres", "$[0].nom", "MembreAlice");
        verifierListeApi(alice, "/api/v1/evenements", "$[0].titre", "EvenementAlice");
        verifierListeApi(alice, "/api/v1/dossiers", "$[0].nom", "DossierAlice");
        verifierListeApi(alice, "/api/v1/documents", "$[0].titre", "DocumentAlice");
        verifierListeApi(alice, "/api/v1/tresorerie", "$[0].libelle", "LigneAlice");

        verifierListeApi(bob, "/api/v1/membres", "$[0].nom", "MembreBob");
        verifierListeApi(bob, "/api/v1/evenements", "$[0].titre", "EvenementBob");
        verifierListeApi(bob, "/api/v1/dossiers", "$[0].nom", "DossierBob");
        verifierListeApi(bob, "/api/v1/documents", "$[0].titre", "DocumentBob");
        verifierListeApi(bob, "/api/v1/tresorerie", "$[0].libelle", "LigneBob");

        // Accès direct à une ressource étrangère : 404 côté API et MVC.
        verifierAccesEtrangerApi(alice, "/api/v1/membres/" + membreBob);
        verifierAccesEtrangerApi(alice, "/api/v1/evenements/" + evenementBob);
        verifierAccesEtrangerApi(alice, "/api/v1/dossiers/" + dossierBob);
        verifierAccesEtrangerApi(alice, "/api/v1/documents/" + documentBob);
        verifierAccesEtrangerApi(alice, "/api/v1/tresorerie/" + ligneBob);

        mockMvc.perform(get("/membres/" + membreBob).with(user(principal(alice))))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/dossiers/" + dossierBob).with(user(principal(alice))))
                .andExpect(status().isNotFound());

        // Les associations inter-utilisateurs sont également refusées.
        verifierAccesEtrangerApi(alice,
                post("/api/v1/evenements/" + evenementAlice + "/organisateurs/" + membreBob));
        verifierAccesEtrangerApi(alice,
                post("/api/v1/documents/" + documentAlice + "/relecteurs/" + membreBob));
        verifierAccesEtrangerApi(alice,
                post("/api/v1/dossiers/" + dossierAlice + "/documents/" + documentBob));

        mockMvc.perform(post("/api/v1/tresorerie").with(csrf()).with(user(principal(alice)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "libelle": "Tentative croisée",
                                  "type": "RECETTE",
                                  "montant": 10.00,
                                  "categorie": "Test",
                                  "dateOperation": "2026-01-15",
                                  "createurId": %d,
                                  "validationExplicite": true
                                }
                                """.formatted(membreBob)))
                .andExpect(status().isNotFound());
    }

    private void verifierListeApi(Utilisateur utilisateur, String url, String champ, String valeur)
            throws Exception {
        mockMvc.perform(get(url).with(user(principal(utilisateur))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath(champ).value(valeur));
    }

    private void verifierAccesEtrangerApi(Utilisateur utilisateur, String url) throws Exception {
        verifierAccesEtrangerApi(utilisateur, get(url));
    }

    private void verifierAccesEtrangerApi(Utilisateur utilisateur,
                                          org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder requete)
            throws Exception {
        mockMvc.perform(requete.with(csrf()).with(user(principal(utilisateur))))
                .andExpect(status().isNotFound());
    }

    private Utilisateur utilisateur(String email, String identifiant) {
        return utilisateurService.creer(email, identifiant, MOT_DE_PASSE);
    }

    private UtilisateurPrincipal principal(Utilisateur utilisateur) {
        return UtilisateurPrincipal.depuis(utilisateur);
    }

    private long creerMembre(Utilisateur proprietaire, String nom, String email) throws Exception {
        return idDepuisLocation(mockMvc.perform(post("/api/v1/membres")
                        .with(csrf()).with(user(principal(proprietaire)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nom": "%s",
                                  "prenom": "Test",
                                  "email": "%s",
                                  "role": "Membre",
                                  "promotion": "ING2"
                                }
                                """.formatted(nom, email)))
                .andExpect(status().isCreated())
                .andReturn());
    }

    private long creerEvenement(Utilisateur proprietaire, String titre) throws Exception {
        return idDepuisLocation(mockMvc.perform(post("/api/v1/evenements")
                        .with(csrf()).with(user(principal(proprietaire)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "titre": "%s",
                                  "date": "2026-12-01",
                                  "lieu": "Cergy",
                                  "budgetPrevisionnel": 1000.00,
                                  "statut": "PLANIFIE"
                                }
                                """.formatted(titre)))
                .andExpect(status().isCreated())
                .andReturn());
    }

    private long creerDossier(Utilisateur proprietaire, String nom) throws Exception {
        return idDepuisLocation(mockMvc.perform(post("/api/v1/dossiers")
                        .with(csrf()).with(user(principal(proprietaire)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "nom": "%s",
                                  "categorie": "Test",
                                  "description": "Dossier de test"
                                }
                                """.formatted(nom)))
                .andExpect(status().isCreated())
                .andReturn());
    }

    private long creerDocument(Utilisateur proprietaire, String titre) throws Exception {
        return idDepuisLocation(mockMvc.perform(post("/api/v1/documents")
                        .with(csrf()).with(user(principal(proprietaire)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "titre": "%s",
                                  "type": "AUTORISATION",
                                  "reference": "%s",
                                  "dateCreation": "2026-12-01"
                                }
                                """.formatted(titre, titre)))
                .andExpect(status().isCreated())
                .andReturn());
    }

    private long creerLigne(Utilisateur proprietaire, String libelle, long createurId) throws Exception {
        return idDepuisLocation(mockMvc.perform(post("/api/v1/tresorerie")
                        .with(csrf()).with(user(principal(proprietaire)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "libelle": "%s",
                                  "type": "RECETTE",
                                  "montant": 100.00,
                                  "categorie": "Test",
                                  "dateOperation": "2026-01-15",
                                  "createurId": %d,
                                  "validationExplicite": true
                                }
                                """.formatted(libelle, createurId)))
                .andExpect(status().isCreated())
                .andReturn());
    }

    private long idDepuisLocation(MvcResult resultat) {
        String location = resultat.getResponse().getHeader("Location");
        if (location == null) {
            throw new IllegalStateException("La réponse ne contient pas d'en-tête Location.");
        }
        return Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
    }
}
