package fr.cytech.bde.service;

import fr.cytech.bde.service.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StockageFichierServiceTest {

    @TempDir
    Path dossier;

    @Test
    void enregistreRechargeEtSupprimeUnFichier() {
        StockageFichierService service = new StockageFichierService(dossier.toString());
        MockMultipartFile fichier = new MockMultipartFile(
                "fichier", "Facture été.pdf", "application/pdf",
                "contenu".getBytes(StandardCharsets.UTF_8));

        StockageFichierService.FichierStocke stocke = service.enregistrer(fichier);

        assertThat(stocke.nomOriginal()).isEqualTo("Facture été.pdf");
        assertThat(stocke.nomStocke()).endsWith(".pdf").doesNotContain("..").doesNotContain("/");
        assertThat(stocke.typeMime()).isEqualTo("application/pdf");
        assertThat(stocke.taille()).isEqualTo(7);
        assertThat(service.charger(stocke.nomStocke()).exists()).isTrue();

        service.supprimer(stocke.nomStocke());

        assertThatThrownBy(() -> service.charger(stocke.nomStocke()))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("introuvable");
    }

    @Test
    void nettoieUnNomContenantUnChemin() {
        StockageFichierService service = new StockageFichierService(dossier.toString());
        MockMultipartFile fichier = new MockMultipartFile(
                "fichier", "../../etc/statuts.PDF", "application/pdf", new byte[]{1, 2, 3});

        StockageFichierService.FichierStocke stocke = service.enregistrer(fichier);

        assertThat(stocke.nomOriginal()).isEqualTo("statuts.PDF");
        assertThat(stocke.nomStocke()).endsWith(".pdf").doesNotContain("..");
        service.supprimer(stocke.nomStocke());
    }

    @Test
    void refuseUneExtensionNonAutorisee() {
        StockageFichierService service = new StockageFichierService(dossier.toString());
        MockMultipartFile fichier = new MockMultipartFile(
                "fichier", "programme.exe", "application/octet-stream", new byte[]{1});

        assertThatThrownBy(() -> service.enregistrer(fichier))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Format de fichier non autorisé");
    }

    @Test
    void refuseUnFichierVide() {
        StockageFichierService service = new StockageFichierService(dossier.toString());
        MockMultipartFile fichier = new MockMultipartFile(
                "fichier", "vide.pdf", "application/pdf", new byte[0]);

        assertThatThrownBy(() -> service.enregistrer(fichier))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("vide");
    }

    @Test
    void refuseUnFichierTropVolumineux() {
        StockageFichierService service = new StockageFichierService(dossier.toString());
        byte[] contenu = new byte[(int) StockageFichierService.TAILLE_MAX_OCTETS + 1];
        MockMultipartFile fichier = new MockMultipartFile(
                "fichier", "volumineux.pdf", "application/pdf", contenu);

        assertThatThrownBy(() -> service.enregistrer(fichier))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("10 Mo");
    }

    @Test
    void refuseDeChargerUnFichierHorsDuRepertoire() {
        StockageFichierService service = new StockageFichierService(dossier.toString());

        assertThatThrownBy(() -> service.charger("../secret.pdf"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("invalide");
    }
}
