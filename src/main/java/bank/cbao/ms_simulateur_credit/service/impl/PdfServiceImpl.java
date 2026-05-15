package bank.cbao.ms_simulateur_credit.service.impl;

import bank.cbao.ms_simulateur_credit.dto.request.SimulationRequestDTO;
import bank.cbao.ms_simulateur_credit.dto.response.LigneAmortissementDTO;
import bank.cbao.ms_simulateur_credit.dto.response.SimulationResultDTO;
import bank.cbao.ms_simulateur_credit.service.PdfService;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.Image;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * Génération du récapitulatif PDF de simulation via la bibliothèque OpenPDF.
 * Aucune logique métier ici — les données arrivent déjà calculées.
 */
@Slf4j
@Service
public class PdfServiceImpl implements PdfService {

    // Charte graphique CBAO Groupe
    private static final Color CBAO_RED = new Color(231, 85, 64);       // #E75540
    private static final Color CBAO_GOLD = new Color(247, 182, 26);     // #F7B61A
    private static final Color CBAO_DARK = new Color(30, 24, 26);       // #1E181A
    private static final Color CBAO_RED_LIGHT = new Color(253, 236, 233);
    private static final Color ROW_ALTERNATE = new Color(253, 246, 237);
    private static final Color ALERT_BG = new Color(254, 243, 205);
    private static final Color ALERT_BORDER = new Color(231, 85, 64);
    private static final Color ALERT_TEXT = new Color(150, 40, 20);
    private static final Color HEADER_SUBTEXT = new Color(255, 230, 220);
    private static final Color LABEL_COLOR = new Color(60, 55, 55);
    private static final Color FOOTER_COLOR = new Color(120, 110, 110);

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Locale LOCALE_FR = Locale.FRANCE;
    private static final String LOGO_PATH = "/static/logo-cbao.png";

    private volatile byte[] logoBytes;

    @Override
    public byte[] genererRecapitulatifSimulation(
            SimulationRequestDTO request,
            SimulationResultDTO result,
            String produitNom) {

        log.debug("Génération PDF — pays={}, produit={}", request.codePays(), request.produitCode());

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try {
            Document doc = new Document(PageSize.A4, 36f, 36f, 54f, 36f);
            PdfWriter.getInstance(doc, baos);
            doc.open();

            doc.add(buildEntete(produitNom, request.codePays()));
            doc.add(buildParametres(request));
            doc.add(buildResultats(result));

            if (Boolean.TRUE.equals(result.alerteEndettement())) {
                doc.add(buildAlerteEndettement(result.tauxEndettement()));
            }

            doc.add(buildTableauAmortissement(result.tableauAmortissement()));
            doc.add(buildPiedDePage());

            doc.close();

        } catch (DocumentException e) {
            log.error("Erreur génération PDF récapitulatif simulation", e);
            throw new RuntimeException("Impossible de générer le récapitulatif PDF", e);
        }

        return baos.toByteArray();
    }

    // ===== Sections =====

    private PdfPTable buildEntete(String produitNom, String codePays) throws DocumentException {
        PdfPTable table = new PdfPTable(new float[]{1f, 1f});
        table.setWidthPercentage(100);
        table.setSpacingAfter(12f);

        Font subFont = new Font(Font.HELVETICA, 9, Font.NORMAL, HEADER_SUBTEXT);

        // Cellule gauche : bandeau rouge CBAO avec le logo et le nom du produit
        PdfPCell left = new PdfPCell();
        left.setBackgroundColor(CBAO_RED);
        left.setBorder(Rectangle.NO_BORDER);
        left.setPaddingLeft(12f);
        left.setPaddingTop(10f);
        left.setPaddingBottom(10f);
        left.setPaddingRight(8f);
        left.setVerticalAlignment(Element.ALIGN_MIDDLE);

        Image logo = buildLogoImage();
        if (logo != null) {
            left.addElement(logo);
        }
        Paragraph produit = new Paragraph(produitNom + " — " + codePays, subFont);
        produit.setSpacingBefore(4f);
        left.addElement(produit);
        table.addCell(left);

        Font titleFont = new Font(Font.HELVETICA, 12, Font.BOLD, CBAO_DARK);
        Font dateFont = new Font(Font.HELVETICA, 8, Font.NORMAL, CBAO_DARK);
        // Cellule droite : fond or CBAO avec le titre du document
        PdfPCell right = new PdfPCell();
        right.setBackgroundColor(CBAO_GOLD);
        right.setBorder(Rectangle.NO_BORDER);
        right.setPadding(12f);
        right.setHorizontalAlignment(Element.ALIGN_RIGHT);
        right.setVerticalAlignment(Element.ALIGN_MIDDLE);
        Paragraph title = new Paragraph("Récapitulatif de simulation", titleFont);
        title.setAlignment(Element.ALIGN_RIGHT);
        title.add(new Phrase("\nDate : " + LocalDate.now().format(DATE_FMT), dateFont));
        right.addElement(title);
        table.addCell(right);

        return table;
    }

    private Image buildLogoImage() {
        try {
            if (logoBytes == null) {
                synchronized (this) {
                    if (logoBytes == null) {
                        try (InputStream in = getClass().getResourceAsStream(LOGO_PATH)) {
                            if (in != null) {
                                logoBytes = in.readAllBytes();
                            }
                        }
                    }
                }
            }
            if (logoBytes == null) {
                return null;
            }
            Image img = Image.getInstance(logoBytes);
            img.scaleToFit(180f, 43f);
            return img;
        } catch (Exception e) {
            log.warn("Logo CBAO introuvable — en-tête sans image : {}", e.getMessage());
            return null;
        }
    }

    private PdfPTable buildParametres(SimulationRequestDTO req) throws DocumentException {
        PdfPTable table = new PdfPTable(new float[]{1.2f, 1f});
        table.setWidthPercentage(100);
        table.setSpacingAfter(8f);

        ajouterSousTitre(table, "PARAMÈTRES DE SIMULATION", 2);
        ajouterLigne(table, "Montant emprunté", formatMontant(req.montant()), false);
        ajouterLigne(table, "Durée de remboursement", req.dureeMois() + " mois", true);
        ajouterLigne(table, "Taux nominal annuel (HT)", formatPourcentage(req.taux()), false);

        if (req.salaire() != null) {
            ajouterLigne(table, "Salaire mensuel net", formatMontant(req.salaire()), true);
        }

        return table;
    }

    private PdfPTable buildResultats(SimulationResultDTO result) throws DocumentException {
        PdfPTable table = new PdfPTable(new float[]{1.2f, 1f});
        table.setWidthPercentage(100);
        table.setSpacingAfter(8f);

        ajouterSousTitre(table, "RÉSULTATS DE LA SIMULATION", 2);

        Font accentFont = new Font(Font.HELVETICA, 10, Font.BOLD, CBAO_RED);
        ajouterLigneAccent(table, "Mensualité", formatMontant(result.montantEcheance()), false, accentFont);
        ajouterLigne(table, "Total remboursé", formatMontant(result.montantTotalCredit()), true);
        ajouterLigne(table, "Coût total des intérêts", formatMontant(result.montantTotalInterets()), false);

        if (result.tauxEndettement() != null) {
            ajouterLigne(table, "Taux d'endettement", formatPourcentage(result.tauxEndettement()), true);
        }

        return table;
    }

    private PdfPTable buildAlerteEndettement(BigDecimal tauxEndettement) {
        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(100);
        table.setSpacingAfter(8f);

        Font alertFont = new Font(Font.HELVETICA, 9, Font.BOLD, ALERT_TEXT);
        String message = "ATTENTION — Taux d'endettement de " + formatPourcentage(tauxEndettement)
                + " supérieur au seuil BCEAO de 33 %. Simulation présentée à titre indicatif.";

        PdfPCell cell = new PdfPCell();
        cell.setBackgroundColor(ALERT_BG);
        cell.setBorderColor(ALERT_BORDER);
        cell.setBorderWidth(1f);
        cell.setPadding(8f);
        cell.addElement(new Paragraph(message, alertFont));
        table.addCell(cell);

        return table;
    }

    private PdfPTable buildTableauAmortissement(List<LigneAmortissementDTO> lignes)
            throws DocumentException {
        PdfPTable table = new PdfPTable(new float[]{0.5f, 1.4f, 1.1f, 1.2f, 1.1f, 1.4f});
        table.setWidthPercentage(100);
        table.setSpacingBefore(4f);
        table.setSpacingAfter(8f);
        table.setHeaderRows(2);

        ajouterSousTitre(table, "TABLEAU D'AMORTISSEMENT", 6);

        String[] headers = {"N°", "Capital début", "Intérêts", "Amortissement", "Échéance", "Capital fin"};
        Font hFont = new Font(Font.HELVETICA, 8, Font.BOLD, Color.WHITE);
        for (String h : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(h, hFont));
            cell.setBackgroundColor(CBAO_RED);
            cell.setBorder(Rectangle.NO_BORDER);
            cell.setPaddingTop(5f);
            cell.setPaddingBottom(5f);
            cell.setPaddingLeft(3f);
            cell.setPaddingRight(3f);
            cell.setHorizontalAlignment(Element.ALIGN_CENTER);
            table.addCell(cell);
        }

        Font dataFont = new Font(Font.HELVETICA, 7, Font.NORMAL, CBAO_DARK);
        Font dataFontBold = new Font(Font.HELVETICA, 7, Font.BOLD, CBAO_RED);
        int total = lignes.size();
        boolean alternate = false;

        for (LigneAmortissementDTO ligne : lignes) {
            boolean isLast = ligne.ligne() == total;
            Color bg = alternate ? ROW_ALTERNATE : Color.WHITE;
            Font numFont = isLast ? dataFontBold : dataFont;
            Font echeanceFont = isLast ? dataFontBold : dataFont;

            table.addCell(cellule(String.valueOf(ligne.ligne()), numFont, bg, Element.ALIGN_CENTER));
            table.addCell(cellule(formatMontant(ligne.capitalDebut()), dataFont, bg, Element.ALIGN_RIGHT));
            table.addCell(cellule(formatMontant(ligne.interets()), dataFont, bg, Element.ALIGN_RIGHT));
            table.addCell(cellule(formatMontant(ligne.amortissement()), dataFont, bg, Element.ALIGN_RIGHT));
            table.addCell(cellule(formatMontant(ligne.echeance()), echeanceFont, bg, Element.ALIGN_RIGHT));
            table.addCell(cellule(formatMontant(ligne.capitalFin()), dataFont, bg, Element.ALIGN_RIGHT));

            alternate = !alternate;
        }

        return table;
    }

    private PdfPTable buildPiedDePage() {
        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(100);
        table.setSpacingBefore(4f);

        Font footerFont = new Font(Font.HELVETICA, 7, Font.ITALIC, FOOTER_COLOR);
        String texte = "Document généré le " + LocalDate.now().format(DATE_FMT)
                + " — Simulation à titre purement indicatif, sans valeur contractuelle."
                + " CBAO Groupe — Tous droits réservés.";

        PdfPCell cell = new PdfPCell();
        cell.setBorderWidthTop(0.5f);
        cell.setBorderWidthBottom(0f);
        cell.setBorderWidthLeft(0f);
        cell.setBorderWidthRight(0f);
        cell.setBorderColor(CBAO_RED);
        cell.setPaddingTop(6f);
        cell.addElement(new Paragraph(texte, footerFont));
        table.addCell(cell);

        return table;
    }

    // ===== Helpers de construction de cellules =====

    private void ajouterSousTitre(PdfPTable table, String titre, int colspan) {
        Font sectionFont = new Font(Font.HELVETICA, 9, Font.BOLD, CBAO_DARK);
        PdfPCell cell = new PdfPCell(new Phrase(titre, sectionFont));
        cell.setColspan(colspan);
        cell.setBackgroundColor(CBAO_GOLD);
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setPadding(6f);
        table.addCell(cell);
    }

    private void ajouterLigne(PdfPTable table, String label, String valeur, boolean alternate) {
        ajouterLigneAccent(table, label, valeur, alternate, null);
    }

    private void ajouterLigneAccent(
            PdfPTable table, String label, String valeur, boolean alternate, Font overrideFont) {
        Font labelFont = new Font(Font.HELVETICA, 9, Font.NORMAL, LABEL_COLOR);
        Font valueFont = overrideFont != null
                ? overrideFont
                : new Font(Font.HELVETICA, 9, Font.BOLD, CBAO_DARK);
        Color bg = alternate ? CBAO_RED_LIGHT : Color.WHITE;

        PdfPCell labelCell = new PdfPCell(new Phrase(label, labelFont));
        labelCell.setBackgroundColor(bg);
        labelCell.setBorder(Rectangle.NO_BORDER);
        labelCell.setPadding(5f);
        table.addCell(labelCell);

        PdfPCell valueCell = new PdfPCell(new Phrase(valeur, valueFont));
        valueCell.setBackgroundColor(bg);
        valueCell.setBorder(Rectangle.NO_BORDER);
        valueCell.setPadding(5f);
        valueCell.setHorizontalAlignment(Element.ALIGN_RIGHT);
        table.addCell(valueCell);
    }

    private PdfPCell cellule(String text, Font font, Color bg, int align) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(bg);
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setPaddingTop(3f);
        cell.setPaddingBottom(3f);
        cell.setPaddingLeft(3f);
        cell.setPaddingRight(3f);
        cell.setHorizontalAlignment(align);
        return cell;
    }

    // ===== Formatage =====

    private String formatMontant(BigDecimal value) {
        if (value == null) {
            return "—";
        }
        NumberFormat nf = NumberFormat.getNumberInstance(LOCALE_FR);
        nf.setMaximumFractionDigits(0);
        nf.setMinimumFractionDigits(0);
        return nf.format(value) + " FCFA";
    }

    private String formatPourcentage(BigDecimal value) {
        if (value == null) {
            return "—";
        }
        return String.format("%.2f %%", value);
    }
}
