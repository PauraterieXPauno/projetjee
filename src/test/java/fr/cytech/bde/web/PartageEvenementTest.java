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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Vérifie le partage d'un événement entre comptes : le propriétaire invite un
 * organisateur, qui peut à son tour modifier l'événement, ses membres et ses
 * lignes, sans accéder aux autres données privées du propriétaire.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PartageEvenementTest {

    private static final String MOT_DE_PASSE = "MotDePasse123!";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UtilisateurService utilisateurService;

    @Test
    void unInviteVoitEtModifieLEvenementSansAccederAuxAutresDonnees() throws Exception {
        Utilisateur alice = utilisateur("alice-partage@example.com", "alice-partage");
        Utilisateur bob = utilisateur("bob-partage@example.com", "bob-partage");
        Utilisateur charlie = utilisateur("charlie-partage@example.com", "charlie-partage");

        long evenementPartage = creerEvenement(alice, "Evenement partage");
        long evenementPrive = creerEvenement(alice, "Evenement prive");

        // Avant l'invitation, Bob ne voit ni la liste ni le détail.
        mockMvc.perform(get("/api/v1/evenements").with(user(principal(bob))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        verifierAccesEtrangerApi(bob, get("/api/v1/evenements/" + evenementPartage));

        inviterParApi(alice, evenementPartage, bob.getEmail());

        // Après l'invitation, Bob ne voit que l'événement partagé.
        mockMvc.perform(get("/api/v1/evenements").with(user(principal(bob))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(evenementPartage))
                .andExpect(jsonPath("$[0].proprietaire.identifiant").value("alice-partage"))
                .andExpect(jsonPath("$[0].comptesInvites", hasSize(1)))
                .andExpect(jsonPath("$[0].comptesInvites[0].identifiant").value("bob-partage"));

        // L'invité peut modifier l'événement.
        mockMvc.perform(put("/api/v1/evenements/" + evenementPartage)
                        .with(csrf()).with(user(principal(bob)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "titre": "Evenement modifie par Bob",
                                  "date": "2026-12-02",
                                  "lieu": "Cergy",
                                  "budgetPrevisionnel": 1500.00,
                                  "statut": "EN_COURS"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.titre").value("Evenement modifie par Bob"));

        mockMvc.perform(get("/api/v1/evenements/" + evenementPartage)
                        .with(user(principal(alice))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.titre").value("Evenement modifie par Bob"));

        // L'événement non partagé et les autres données d'Alice restent privés.
        verifierAccesEtrangerApi(bob, get("/api/v1/evenements/" + evenementPrive));
        verifierAccesEtrangerApi(bob, put("/api/v1/evenements/" + evenementPrive)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "titre": "Tentative",
                          "date": "2026-12-02",
                          "lieu": "Cergy",
                          "budgetPrevisionnel": 10.00,
                          "statut": "PLANIFIE"
                        }
                        """));
        mockMvc.perform(get("/api/v1/membres").with(user(principal(bob))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // Un tiers qui n'est pas invité n'a aucun accès.
        verifierAccesEtrangerApi(charlie, get("/api/v1/evenements/" + evenementPartage));
        verifierAccesEtrangerApi(charlie, put("/api/v1/evenements/" + evenementPartage)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "titre": "Tentative de Charlie",
                          "date": "2026-12-02",
                          "lieu": "Cergy",
                          "budgetPrevisionnel": 10.00,
                          "statut": "PLANIFIE"
                        }
                        """));

        // La fiche MVC est également accessible à l'invité.
        mockMvc.perform(get("/evenements").with(user(principal(bob))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Evenement modifie par Bob")));
        mockMvc.perform(get("/evenements/" + evenementPartage).with(user(principal(bob))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Comptes organisateurs")))
                .andExpect(content().string(containsString("Partagé")));
    }

    @Test
    void lesInvitesPeuventGererLesAssociationsEtLaTresorerieDeLEvenement() throws Exception {
        Utilisateur alice = utilisateur("alice-collab@example.com", "alice-collab");
        Utilisateur bob = utilisateur("bob-collab@example.com", "bob-collab");
        Utilisateur charlie = utilisateur("charlie-collab@example.com", "charlie-collab");

        long evenement = creerEvenement(alice, "Evenement collaboratif");
        long membreAlice = creerMembre(alice, "MembreAlice",
                "alice.membre.collab@example.com");
        associerOrganisateur(alice, evenement, membreAlice);
        long ligneAlice = creerLigne(alice, "Ligne Alice", membreAlice, evenement, "100.00");

        inviterParApi(alice, evenement, bob.getEmail());

        // Bob voit la ligne de l'événement partagé et peut agir dessus.
        mockMvc.perform(get("/api/v1/evenements/" + evenement + "/lignes")
                        .with(user(principal(bob))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(ligneAlice));
        mockMvc.perform(post("/api/v1/tresorerie/" + ligneAlice + "/valider")
                        .with(csrf()).with(user(principal(bob))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("VALIDEE"));

        // Bob ajoute son propre membre à l'équipe organisatrice.
        long membreBob = creerMembre(bob, "MembreBob", "bob.membre.collab@example.com");
        mockMvc.perform(post("/api/v1/evenements/" + evenement
                                + "/organisateurs/" + membreBob)
                        .with(csrf()).with(user(principal(bob))))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/evenements/" + evenement)
                        .with(user(principal(alice))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.equipeOrganisatrice", hasSize(2)));

        // Bob crée une ligne rattachée à l'événement d'Alice.
        long ligneBob = creerLigne(bob, "Ligne Bob", membreBob, evenement, "50.00");

        // Le bilan de l'événement agrège les lignes de tous les organisateurs.
        mockMvc.perform(get("/api/v1/evenements/" + evenement)
                        .with(user(principal(alice))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bilan.nombreLignes").value(2));

        // Chacun retrouve sa propre ligne dans sa trésorerie personnelle.
        mockMvc.perform(get("/api/v1/tresorerie").with(user(principal(bob))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(ligneBob));
        mockMvc.perform(get("/api/v1/tresorerie").with(user(principal(alice))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(ligneAlice));

        // Les lignes de l'événement sont accessibles aux organisateurs, pas aux tiers.
        mockMvc.perform(get("/api/v1/tresorerie/" + ligneAlice)
                        .with(user(principal(bob))))
                .andExpect(status().isOk());
        verifierAccesEtrangerApi(charlie, get("/api/v1/tresorerie/" + ligneAlice));
        verifierAccesEtrangerApi(charlie, get("/api/v1/evenements/" + evenement + "/lignes"));

        long membreCharlie = creerMembre(charlie, "MembreCharlie",
                "charlie.membre.collab@example.com");
        verifierAccesEtrangerApi(charlie, post("/api/v1/tresorerie")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "libelle": "Tentative de Charlie",
                          "type": "DEPENSE",
                          "montant": 10.00,
                          "categorie": "Test",
                          "dateOperation": "2026-01-15",
                          "evenementId": %d,
                          "createurId": %d,
                          "validationExplicite": true
                        }
                        """.formatted(evenement, membreCharlie)));
    }

    @Test
    void unOrganisateurPeutInviterEtRetirerUnAutreCompte() throws Exception {
        Utilisateur alice = utilisateur("alice-invitation@example.com", "alice-invitation");
        Utilisateur bob = utilisateur("bob-invitation@example.com", "bob-invitation");
        Utilisateur charlie = utilisateur("charlie-invitation@example.com", "charlie-invitation");

        long evenement = creerEvenement(alice, "Evenement invitations");
        inviterParApi(alice, evenement, bob.getEmail());

        // Bob, simple organisateur invité, peut inviter Charlie.
        inviterParApi(bob, evenement, charlie.getIdentifiant());
        mockMvc.perform(get("/api/v1/evenements/" + evenement)
                        .with(user(principal(charlie))))
                .andExpect(status().isOk());

        // Bob peut retirer Charlie.
        mockMvc.perform(delete("/api/v1/evenements/" + evenement
                                + "/invites/" + charlie.getId())
                        .with(csrf()).with(user(principal(bob))))
                .andExpect(status().isNoContent());
        verifierAccesEtrangerApi(charlie, get("/api/v1/evenements/" + evenement));

        // Le propriétaire ne peut pas être retiré.
        mockMvc.perform(delete("/api/v1/evenements/" + evenement
                                + "/invites/" + alice.getId())
                        .with(csrf()).with(user(principal(bob))))
                .andExpect(status().isBadRequest());

        // Un compte inconnu et une invitation en double sont refusés.
        mockMvc.perform(post("/api/v1/evenements/" + evenement + "/invites")
                        .with(csrf()).with(user(principal(alice)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"compte": "inconnu@example.com"}
                                """))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/v1/evenements/" + evenement + "/invites")
                        .with(csrf()).with(user(principal(alice)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"compte": "%s"}
                                """.formatted(bob.getEmail())))
                .andExpect(status().isBadRequest());

        // Un compte retiré ne peut plus inviter à son tour.
        verifierAccesEtrangerApi(charlie, post("/api/v1/evenements/" + evenement + "/invites")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"compte": "%s"}
                        """.formatted(bob.getEmail())));
    }

    @Test
    void laFicheMvcDUneEvenementPartagePermetDInviterEtCacheLaSuppression() throws Exception {
        Utilisateur alice = utilisateur("alice-mvc@example.com", "alice-mvc");
        Utilisateur bob = utilisateur("bob-mvc@example.com", "bob-mvc");
        Utilisateur charlie = utilisateur("charlie-mvc@example.com", "charlie-mvc");

        long evenement = creerEvenement(alice, "Evenement MVC partage");
        long membreAlice = creerMembre(alice, "MembreAliceMvc", "alice.mvc@example.com");
        associerOrganisateur(alice, evenement, membreAlice);
        inviterParApi(alice, evenement, bob.getEmail());

        mockMvc.perform(get("/evenements/" + evenement).with(user(principal(bob))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Evenement MVC partage")))
                .andExpect(content().string(containsString("Comptes organisateurs")))
                .andExpect(content().string(containsString("bob-mvc")))
                .andExpect(content().string(containsString("Seul le propriétaire")))
                .andExpect(content().string(not(containsString("Supprimer l'événement"))));

        // Le membre d'Alice n'est pas consultable en détail par Bob.
        mockMvc.perform(get("/membres/" + membreAlice).with(user(principal(bob))))
                .andExpect(status().isNotFound());

        // Bob peut inviter Charlie depuis la fiche.
        mockMvc.perform(post("/evenements/" + evenement + "/invites")
                        .with(csrf()).with(user(principal(bob)))
                        .param("compte", charlie.getEmail()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/evenements/" + evenement))
                .andExpect(flash().attributeExists("succes"));

        mockMvc.perform(get("/evenements/" + evenement).with(user(principal(charlie))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("charlie-mvc")));
    }

    @Test
    void unInvitePeutQuitterLEvenementDepuisLaFiche() throws Exception {
        Utilisateur alice = utilisateur("alice-quitter@example.com", "alice-quitter");
        Utilisateur bob = utilisateur("bob-quitter@example.com", "bob-quitter");

        long evenement = creerEvenement(alice, "Evenement quittable");
        inviterParApi(alice, evenement, bob.getEmail());

        mockMvc.perform(post("/evenements/" + evenement
                                + "/invites/" + bob.getId() + "/supprimer")
                        .with(csrf()).with(user(principal(bob))))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/evenements"))
                .andExpect(flash().attributeExists("succes"));

        verifierAccesEtrangerApi(bob, get("/api/v1/evenements/" + evenement));
        mockMvc.perform(get("/evenements/" + evenement).with(user(principal(bob))))
                .andExpect(status().isNotFound());

        // Le propriétaire conserve l'événement et peut toujours y accéder.
        mockMvc.perform(get("/evenements/" + evenement).with(user(principal(alice))))
                .andExpect(status().isOk());
    }

    @Test
    void leProprietaireNePeutPasSupprimerUnMembreUtiliseParUnAutreOrganisateur() throws Exception {
        Utilisateur alice = utilisateur("alice-suppression@example.com", "alice-suppression");
        Utilisateur bob = utilisateur("bob-suppression@example.com", "bob-suppression");

        long evenement = creerEvenement(alice, "Evenement suppression membre");
        long membreAlice = creerMembre(alice, "MembrePartage", "membre.partage@example.com");
        associerOrganisateur(alice, evenement, membreAlice);
        inviterParApi(alice, evenement, bob.getEmail());

        // Bob utilise le membre d'Alice comme créateur d'une ligne de
        // l'événement partagé, sans être propriétaire de ce membre.
        creerLigne(bob, "Ligne de Bob", membreAlice, evenement, "25.00");

        // Alice ne peut donc pas supprimer le membre : la ligne de Bob le référence.
        mockMvc.perform(post("/membres/" + membreAlice + "/supprimer")
                        .with(csrf()).with(user(principal(alice))))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/membres"))
                .andExpect(flash().attribute("erreur",
                        containsString("créateur de lignes de trésorerie")));

        // La fiche du membre est toujours accessible et n'a pas été supprimée.
        mockMvc.perform(get("/membres/" + membreAlice).with(user(principal(alice))))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("MembrePartage")));
    }

    private Utilisateur utilisateur(String email, String identifiant) {
        return utilisateurService.creer(email, identifiant, MOT_DE_PASSE);
    }

    private UtilisateurPrincipal principal(Utilisateur utilisateur) {
        return UtilisateurPrincipal.depuis(utilisateur);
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

    private long creerLigne(Utilisateur proprietaire, String libelle, long createurId,
                            long evenementId, String montant) throws Exception {
        return idDepuisLocation(mockMvc.perform(post("/api/v1/tresorerie")
                        .with(csrf()).with(user(principal(proprietaire)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "libelle": "%s",
                                  "type": "DEPENSE",
                                  "montant": %s,
                                  "categorie": "Test",
                                  "dateOperation": "2026-01-15",
                                  "evenementId": %d,
                                  "createurId": %d,
                                  "validationExplicite": true
                                }
                                """.formatted(libelle, montant, evenementId, createurId)))
                .andExpect(status().isCreated())
                .andReturn());
    }

    private void associerOrganisateur(Utilisateur utilisateur, long evenementId,
                                      long membreId) throws Exception {
        mockMvc.perform(post("/api/v1/evenements/" + evenementId
                                + "/organisateurs/" + membreId)
                        .with(csrf()).with(user(principal(utilisateur))))
                .andExpect(status().isNoContent());
    }

    private void inviterParApi(Utilisateur expediteur, long evenementId, String compte)
            throws Exception {
        mockMvc.perform(post("/api/v1/evenements/" + evenementId + "/invites")
                        .with(csrf()).with(user(principal(expediteur)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"compte": "%s"}
                                """.formatted(compte)))
                .andExpect(status().isNoContent());
    }

    private void verifierAccesEtrangerApi(Utilisateur utilisateur,
                                          MockHttpServletRequestBuilder requete)
            throws Exception {
        mockMvc.perform(requete.with(csrf()).with(user(principal(utilisateur))))
                .andExpect(status().isNotFound());
    }

    private long idDepuisLocation(MvcResult resultat) {
        String location = resultat.getResponse().getHeader("Location");
        if (location == null) {
            throw new IllegalStateException("La réponse ne contient pas d'en-tête Location.");
        }
        return Long.parseLong(location.substring(location.lastIndexOf('/') + 1));
    }
}
