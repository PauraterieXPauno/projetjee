package fr.cytech.bde.service;

import fr.cytech.bde.service.exception.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Stocke les pièces jointes hors de la base de données.
 *
 * <p>Le nom physique est un UUID : le nom d'origine n'est conservé qu'en base
 * pour l'affichage et le téléchargement. Cela évite les collisions et les
 * tentatives de traversée de répertoire.</p>
 */
@Service
public class StockageFichierService {

    public static final long TAILLE_MAX_OCTETS = 10L * 1024 * 1024;

    private static final Set<String> EXTENSIONS_AUTORISEES = Set.of(
            "pdf", "png", "jpg", "jpeg", "gif", "webp",
            "txt", "csv",
            "doc", "docx", "xls", "xlsx", "ppt", "pptx",
            "odt", "ods", "odp"
    );

    private static final String MESSAGE_FORMATS = "Format de fichier non autorisé. "
            + "Formats acceptés : PDF, images (PNG, JPG, GIF, WEBP), documents Office "
            + "(DOC, DOCX, XLS, XLSX, PPT, PPTX, ODT, ODS, ODP), TXT et CSV.";

    private final Path racine;

    public StockageFichierService(@Value("${app.storage.dir:uploads}") String repertoire) {
        this.racine = Paths.get(repertoire).toAbsolutePath().normalize();
    }

    public FichierStocke enregistrer(MultipartFile fichier) {
        if (fichier == null || fichier.isEmpty()) {
            throw new BusinessException("Le fichier sélectionné est vide.");
        }
        if (fichier.getSize() > TAILLE_MAX_OCTETS) {
            throw new BusinessException("Le fichier ne peut pas dépasser 10 Mo.");
        }

        String nomOriginal = nettoyerNom(fichier.getOriginalFilename());
        String extension = extraireExtension(nomOriginal);
        String nomStocke = UUID.randomUUID() + "." + extension;
        Path destination = resoudre(nomStocke);

        try {
            Files.createDirectories(racine);
            try (InputStream flux = fichier.getInputStream()) {
                Files.copy(flux, destination, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception) {
            supprimerSilencieusement(destination);
            throw new BusinessException("Impossible d'enregistrer le fichier. Réessayez.");
        }

        String typeMime = fichier.getContentType();
        if (typeMime == null || typeMime.isBlank()) {
            typeMime = "application/octet-stream";
        }
        return new FichierStocke(nomOriginal, nomStocke, typeMime, fichier.getSize());
    }

    public Resource charger(String nomStocke) {
        Path chemin = resoudre(nomStocke);
        if (!Files.isRegularFile(chemin)) {
            throw new BusinessException("Le fichier demandé est introuvable.");
        }
        return new PathResource(chemin);
    }

    public void supprimer(String nomStocke) {
        if (nomStocke == null || nomStocke.isBlank()) {
            return;
        }
        try {
            supprimerSilencieusement(resoudre(nomStocke));
        } catch (BusinessException ignored) {
            // Nom invalide : il n'y a rien à supprimer sur le disque.
        }
    }

    private Path resoudre(String nomStocke) {
        if (nomStocke == null || nomStocke.isBlank()) {
            throw new BusinessException("Nom de fichier invalide.");
        }
        Path chemin = racine.resolve(nomStocke).normalize();
        if (!chemin.startsWith(racine) || chemin.equals(racine)) {
            throw new BusinessException("Nom de fichier invalide.");
        }
        return chemin;
    }

    private String nettoyerNom(String nom) {
        String nettoye = StringUtils.cleanPath(nom == null ? "" : nom);
        int separateur = Math.max(nettoye.lastIndexOf('/'), nettoye.lastIndexOf('\\'));
        if (separateur >= 0) {
            nettoye = nettoye.substring(separateur + 1);
        }
        nettoye = nettoye.replaceAll("\\p{Cntrl}", "").trim();
        if (nettoye.isBlank() || ".".equals(nettoye) || "..".equals(nettoye)) {
            throw new BusinessException("Le nom du fichier est invalide.");
        }
        if (nettoye.length() > 255) {
            String extension = extraireExtension(nettoye);
            nettoye = nettoye.substring(0, 250 - extension.length()) + "." + extension;
        }
        return nettoye;
    }

    private String extraireExtension(String nom) {
        int point = nom.lastIndexOf('.');
        if (point < 0 || point == nom.length() - 1) {
            throw new BusinessException("Le fichier doit avoir une extension.");
        }
        String extension = nom.substring(point + 1).toLowerCase(Locale.ROOT);
        if (!extension.matches("[a-z0-9]{1,10}") || !EXTENSIONS_AUTORISEES.contains(extension)) {
            throw new BusinessException(MESSAGE_FORMATS);
        }
        return extension;
    }

    private void supprimerSilencieusement(Path chemin) {
        try {
            Files.deleteIfExists(chemin);
        } catch (IOException ignored) {
            // Suppression best-effort : un fichier orphelin ne doit pas bloquer l'application.
        }
    }

    public record FichierStocke(String nomOriginal, String nomStocke, String typeMime, long taille) {
    }
}
