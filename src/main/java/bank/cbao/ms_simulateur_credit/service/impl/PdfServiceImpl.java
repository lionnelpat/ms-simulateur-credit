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
import java.util.concurrent.ThreadLocalRandom;

/**
 * Génération du récapitulatif PDF de simulation via la bibliothèque OpenPDF.
 * Layout conforme à la maquette validée par le métier CBAO.
 */
@Slf4j
@Service
public class PdfServiceImpl implements PdfService {

    // ── Charte graphique CBAO ───────────────────────────────────
    private static final Color CBAO_RED      = new Color(231, 85, 64);    // #E75540
    private static final Color CBAO_GOLD     = new Color(247, 182, 26);   // #F7B61A
    private static final Color CBAO_DARK     = new Color(30, 24, 26);     // #1E181A
    private static final Color BORDER_GRAY   = new Color(224, 224, 224);  // #E0E0E0
    private static final Color BG_LIGHT      = new Color(247, 247, 247);  // #F7F7F7
    private static final Color LABEL_GRAY    = new Color(153, 153, 153);  // #999999
    private static final Color TEXT_GRAY     = new Color(102, 102, 102);  // #666666
    private static final Color ALERT_BG      = new Color(254, 243, 205);  // #FEF3CD
    private static final Color ALERT_TEXT    = new Color(150, 40, 20);    // #962814
    private static final Color DISCLAIMER_BG = new Color(254, 249, 240);  // #FEF9F0
    private static final Color ROW_ALT       = new Color(248, 248, 248);  // #F8F8F8

    private static final DateTimeFormatter DATE_FMT     = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter REF_DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final Locale            LOCALE_FR    = Locale.FRANCE;
    private static final String            LOGO_PATH    = "/static/logo-cbao.png";

    private volatile byte[] logoBytes;

    // =========================================================
    // Point d'entrée public
    // =========================================================

    @Override
    public byte[] genererRecapitulatifSimulation(
            SimulationRequestDTO request,
            SimulationResultDTO result,
            String produitNom) {

        log.debug("Génération PDF — pays={}, produit={}", request.codePays(), request.produitCode());

        LocalDate today  = LocalDate.now();
        String date      = today.format(DATE_FMT);
        String reference = "SIM-" + today.format(REF_DATE_FMT)
                + "-" + String.format("%03d", ThreadLocalRandom.current().nextInt(1, 1000));

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try {
            Document doc = new Document(PageSize.A4, 40f, 40f, 50f, 40f);
            PdfWriter.getInstance(doc, baos);
            doc.open();

            doc.add(buildEntete(reference, date));
            doc.add(spacer(6f));
            doc.add(buildSalutation(date));
            doc.add(spacer(4f));
            doc.add(buildDisclaimer());
            doc.add(spacer(4f));
//            doc.add(buildSectionTitre("Résultats de votre simulation"));
//            doc.add(buildCarteHero(result));
//            doc.add(spacer(4f));
            doc.add(buildTroisMetriques(request, result));

            if (result.tauxEndettement() != null) {
                doc.add(spacer(4f));
                doc.add(buildCarteTauxEndettement(result));
            }

            if (Boolean.TRUE.equals(result.alerteEndettement())) {
                doc.add(spacer(4f));
                doc.add(buildAlerteEndettement(result.tauxEndettement()));
            }

            doc.add(spacer(8f));
            doc.add(buildSectionTitre("Prochaines étapes"));
            doc.add(buildCarteProchainEtape(
                    "Vous êtes déjà client CBAO ?",
                    "Prenez contact avec votre conseiller pour concrétiser votre projet."));
            doc.add(spacer(4f));
            doc.add(buildCarteProchainEtape(
                    "Pas encore client ?",
                    "Ouvrez votre compte en ligne rapidement et bénéficiez de nos offres de crédit."
                    + " Rendez-vous sur www.cbao.sn"));
            doc.add(spacer(8f));
            doc.add(buildSignature());
            doc.add(spacer(6f));
            doc.add(buildTableauAmortissement(result.tableauAmortissement()));
            doc.add(buildPiedDePage(date));

            doc.close();

        } catch (DocumentException e) {
            log.error("Erreur génération PDF récapitulatif simulation", e);
            throw new RuntimeException("Impossible de générer le récapitulatif PDF", e);
        }

        return baos.toByteArray();
    }

    // =========================================================
    // Sections — en-tête
    // =========================================================

    private PdfPTable buildEntete(String reference, String date) throws DocumentException {
        PdfPTable table = new PdfPTable(new float[]{1f, 1f});
        table.setWidthPercentage(100);
        table.setSpacingAfter(0f);

        // Cellule gauche : logo CBAO + sous-titre
        PdfPCell left = new PdfPCell();
        left.setBorder(Rectangle.BOTTOM);
        left.setBorderColor(BORDER_GRAY);
        left.setBorderWidth(0.5f);
        left.setPadding(12f);
        left.setVerticalAlignment(Element.ALIGN_MIDDLE);

        Image logo = buildLogoImage();
        if (logo != null) {
            left.addElement(logo);
        } else {
            Font logoFont = new Font(Font.HELVETICA, 16, Font.BOLD, CBAO_RED);
            Paragraph logoText = new Paragraph("CBAO", logoFont);
            left.addElement(logoText);
        }
        Font subFont = new Font(Font.HELVETICA, 8, Font.NORMAL, LABEL_GRAY);
        Paragraph sub = new Paragraph("Groupe Attijariwafa bank", subFont);
        sub.setSpacingBefore(2f);
        left.addElement(sub);
        table.addCell(left);

        // Cellule droite : référence + date
        Font refFont  = new Font(Font.HELVETICA, 10, Font.BOLD, CBAO_DARK);
        Font dateFont = new Font(Font.HELVETICA, 8, Font.NORMAL, LABEL_GRAY);

        PdfPCell right = new PdfPCell();
        right.setBorder(Rectangle.BOTTOM);
        right.setBorderColor(BORDER_GRAY);
        right.setBorderWidth(0.5f);
        right.setPadding(12f);
        right.setHorizontalAlignment(Element.ALIGN_RIGHT);
        right.setVerticalAlignment(Element.ALIGN_MIDDLE);

        Paragraph refPara = new Paragraph("RÉF. " + reference, refFont);
        refPara.setAlignment(Element.ALIGN_RIGHT);
        right.addElement(refPara);

        Paragraph datePara = new Paragraph("Émis le " + date, dateFont);
        datePara.setAlignment(Element.ALIGN_RIGHT);
        datePara.setSpacingBefore(3f);
        right.addElement(datePara);
        table.addCell(right);

        return table;
    }

    private PdfPTable buildSalutation(String date) {
        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(100);

        Font greeFont = new Font(Font.HELVETICA, 14, Font.NORMAL, CBAO_DARK);
        Font subFont  = new Font(Font.HELVETICA, 10, Font.NORMAL, TEXT_GRAY);

        PdfPCell cell = new PdfPCell();
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setPadding(4f);

        Paragraph greet = new Paragraph("Madame, Monsieur,", greeFont);
        cell.addElement(greet);

        Paragraph detail = new Paragraph(
                "Voici le détail des résultats de la simulation effectuée le " + date + ".", subFont);
        detail.setSpacingBefore(4f);
        cell.addElement(detail);
        table.addCell(cell);

        return table;
    }

    // =========================================================
    // Sections — blocs
    // =========================================================

    private PdfPTable buildDisclaimer() {
        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(100);

        Font font = new Font(Font.HELVETICA, 9, Font.NORMAL, TEXT_GRAY);
        String text = "Cette simulation est fournie à titre indicatif et ne constitue pas une offre "
                + "de crédit. Les conditions définitives seront précisées après étude de votre dossier.";

        PdfPCell cell = new PdfPCell();
        cell.setBackgroundColor(DISCLAIMER_BG);
        cell.setBorderWidthLeft(3f);
        cell.setBorderColorLeft(CBAO_GOLD);
        cell.setBorderWidthTop(0f);
        cell.setBorderWidthRight(0f);
        cell.setBorderWidthBottom(0f);
        cell.setPadding(10f);
        cell.addElement(new Paragraph(text, font));
        table.addCell(cell);

        return table;
    }

    private PdfPTable buildSectionTitre(String titre) {
        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(100);
        table.setSpacingAfter(6f);

        Font font = new Font(Font.HELVETICA, 12, Font.BOLD, CBAO_DARK);

        PdfPCell cell = new PdfPCell();
        cell.setBorderWidthLeft(3f);
        cell.setBorderColorLeft(CBAO_RED);
        cell.setBorderWidthTop(0f);
        cell.setBorderWidthRight(0f);
        cell.setBorderWidthBottom(0f);
        cell.setPaddingLeft(8f);
        cell.setPaddingTop(3f);
        cell.setPaddingBottom(3f);
        cell.addElement(new Paragraph(titre, font));
        table.addCell(cell);

        return table;
    }

    /** Carte hero : montant total à rembourser */
    private PdfPTable buildCarteHero(SimulationResultDTO result) throws DocumentException {
        PdfPTable table = new PdfPTable(new float[]{1.4f, 1f});
        table.setWidthPercentage(100);

        Font labelFont = new Font(Font.HELVETICA, 8, Font.BOLD, CBAO_RED);
        Font subFont   = new Font(Font.HELVETICA, 8, Font.NORMAL, LABEL_GRAY);
        Font valueFont = new Font(Font.HELVETICA, 18, Font.BOLD, CBAO_DARK);
        Font unitFont  = new Font(Font.HELVETICA, 10, Font.NORMAL, TEXT_GRAY);

        // Cellule gauche
        PdfPCell left = borderedCell();
        left.setPaddingRight(4f);
        left.addElement(new Paragraph("MONTANT TOTAL À REMBOURSER", labelFont));
        Paragraph subPara = new Paragraph(
                "Capital emprunté + intérêts sur toute la durée", subFont);
        subPara.setSpacingBefore(3f);
        left.addElement(subPara);
        table.addCell(left);

        // Cellule droite : montant
        PdfPCell right = borderedCell();
        right.setHorizontalAlignment(Element.ALIGN_RIGHT);
        right.setVerticalAlignment(Element.ALIGN_MIDDLE);
        Phrase valuePh = new Phrase();
        valuePh.add(new Phrase(formatMontant(result.montantTotalCredit()) + " ", valueFont));
        valuePh.add(new Phrase("FCFA", unitFont));
        Paragraph valuePara = new Paragraph(valuePh);
        valuePara.setAlignment(Element.ALIGN_RIGHT);
        right.addElement(valuePara);
        table.addCell(right);

        return table;
    }

    /** 3 cartes métriques : durée / mensualité / montant demandé */
    private PdfPTable buildTroisMetriques(
            SimulationRequestDTO request, SimulationResultDTO result) throws DocumentException {

        PdfPTable table = new PdfPTable(3);
        table.setWidthPercentage(100);

        table.addCell(carteMetrique("DURÉE DU CRÉDIT",
                String.valueOf(request.dureeMois()), "mois"));
        table.addCell(carteMetrique("MENSUALITÉ",
                formatMontant(result.montantEcheance()), "FCFA"));
        table.addCell(carteMetrique("MONTANT DEMANDÉ",
                formatMontant(request.montant()), "FCFA"));

        return table;
    }

    private PdfPCell carteMetrique(String label, String valeur, String unite) {
        Font labelFont = new Font(Font.HELVETICA, 7, Font.BOLD, LABEL_GRAY);
        Font valueFont = new Font(Font.HELVETICA, 16, Font.BOLD, CBAO_DARK);
        Font unitFont  = new Font(Font.HELVETICA, 8, Font.NORMAL, TEXT_GRAY);

        PdfPCell cell = borderedCell();
        cell.addElement(new Paragraph(label, labelFont));

        Phrase valuePh = new Phrase();
        valuePh.add(new Phrase(valeur + " ", valueFont));
        valuePh.add(new Phrase(unite, unitFont));
        Paragraph valuePara = new Paragraph(valuePh);
        valuePara.setSpacingBefore(4f);
        cell.addElement(valuePara);

        return cell;
    }

    /** Carte taux d'endettement */
    private PdfPTable buildCarteTauxEndettement(SimulationResultDTO result) throws DocumentException {
        PdfPTable table = new PdfPTable(new float[]{1.4f, 1f});
        table.setWidthPercentage(100);

        Font labelFont = new Font(Font.HELVETICA, 8, Font.BOLD, LABEL_GRAY);
        Font valueFont = new Font(Font.HELVETICA, 16, Font.BOLD, CBAO_DARK);
        Font unitFont  = new Font(Font.HELVETICA, 8, Font.NORMAL, TEXT_GRAY);

        PdfPCell left = borderedCell();
        left.addElement(new Paragraph("TAUX D'ENDETTEMENT", labelFont));
        table.addCell(left);

        PdfPCell right = borderedCell();
        right.setHorizontalAlignment(Element.ALIGN_RIGHT);
        right.setVerticalAlignment(Element.ALIGN_MIDDLE);
        String taux = String.format(Locale.FRENCH, "%.2f", result.tauxEndettement());
        Phrase valuePh = new Phrase();
        valuePh.add(new Phrase(taux + " ", valueFont));
        valuePh.add(new Phrase("%", unitFont));
        Paragraph valuePara = new Paragraph(valuePh);
        valuePara.setAlignment(Element.ALIGN_RIGHT);
        right.addElement(valuePara);
        table.addCell(right);

        return table;
    }

    /** Boîte d'alerte endettement */
    private PdfPTable buildAlerteEndettement(BigDecimal tauxEndettement) {
        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(100);

        Font font = new Font(Font.HELVETICA, 9, Font.BOLD, ALERT_TEXT);
        String msg = "ATTENTION — Taux d'endettement de "
                + String.format(Locale.FRENCH, "%.2f %%", tauxEndettement)
                + " supérieur au seuil BCEAO de 33 %. Simulation présentée à titre indicatif.";

        PdfPCell cell = new PdfPCell();
        cell.setBackgroundColor(ALERT_BG);
        cell.setBorderColor(CBAO_RED);
        cell.setBorderWidth(1f);
        cell.setPadding(10f);
        cell.addElement(new Paragraph(msg, font));
        table.addCell(cell);

        return table;
    }

    /** Carte "Prochaines étapes" */
    private PdfPTable buildCarteProchainEtape(String titre, String texte) {
        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(100);

        Font titreFont = new Font(Font.HELVETICA, 10, Font.BOLD, CBAO_DARK);
        Font texteFont = new Font(Font.HELVETICA, 9, Font.NORMAL, TEXT_GRAY);

        PdfPCell cell = borderedCell();
        cell.addElement(new Paragraph(titre, titreFont));
        Paragraph p = new Paragraph(texte, texteFont);
        p.setSpacingBefore(4f);
        cell.addElement(p);
        table.addCell(cell);

        return table;
    }

    private PdfPTable buildSignature() {
        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(100);

        Font grayFont = new Font(Font.HELVETICA, 9, Font.NORMAL, TEXT_GRAY);
        Font boldFont = new Font(Font.HELVETICA, 9, Font.BOLD, CBAO_DARK);

        PdfPCell cell = new PdfPCell();
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setPadding(4f);
        cell.addElement(new Paragraph("Cordialement,", grayFont));
        Paragraph equipe = new Paragraph("L'équipe CBAO", boldFont);
        equipe.setSpacingBefore(3f);
        cell.addElement(equipe);
        table.addCell(cell);

        return table;
    }

    // =========================================================
    // Tableau d'amortissement
    // =========================================================

    private PdfPTable buildTableauAmortissement(List<LigneAmortissementDTO> lignes)
            throws DocumentException {

        PdfPTable table = new PdfPTable(new float[]{0.5f, 1.4f, 1.1f, 1.2f, 1.1f, 1.4f});
        table.setWidthPercentage(100);
        table.setSpacingBefore(8f);
        table.setSpacingAfter(8f);
        table.setHeaderRows(2);

        // Titre section
        Font titreFont = new Font(Font.HELVETICA, 10, Font.BOLD, CBAO_DARK);
        PdfPCell titreCel = new PdfPCell(new Phrase("TABLEAU D'AMORTISSEMENT", titreFont));
        titreCel.setColspan(6);
        titreCel.setBorderWidthLeft(3f);
        titreCel.setBorderColorLeft(CBAO_RED);
        titreCel.setBorderWidthTop(0f);
        titreCel.setBorderWidthRight(0f);
        titreCel.setBorderWidthBottom(0f);
        titreCel.setPaddingLeft(8f);
        titreCel.setPaddingTop(4f);
        titreCel.setPaddingBottom(8f);
        table.addCell(titreCel);

        // En-têtes colonnes
        String[] headers = {"N°", "Capital début", "Intérêts", "Amortissement", "Échéance", "Capital fin"};
        Font hFont = new Font(Font.HELVETICA, 8, Font.BOLD, Color.WHITE);
        for (String h : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(h, hFont));
            cell.setBackgroundColor(CBAO_RED);
            cell.setBorder(Rectangle.NO_BORDER);
            cell.setPadding(6f);
            cell.setHorizontalAlignment(Element.ALIGN_CENTER);
            table.addCell(cell);
        }

        // Lignes de données
        Font dataFont     = new Font(Font.HELVETICA, 7, Font.NORMAL, CBAO_DARK);
        Font dataFontBold = new Font(Font.HELVETICA, 7, Font.BOLD, CBAO_RED);
        int total = lignes.size();
        boolean alt = false;

        for (LigneAmortissementDTO ligne : lignes) {
            boolean isLast = ligne.ligne() == total;
            Color bg = alt ? ROW_ALT : Color.WHITE;
            Font nFont = isLast ? dataFontBold : dataFont;
            Font eFont = isLast ? dataFontBold : dataFont;

            table.addCell(cellule(String.valueOf(ligne.ligne()), nFont, bg, Element.ALIGN_CENTER));
            table.addCell(cellule(formatMontant(ligne.capitalDebut()), dataFont, bg, Element.ALIGN_RIGHT));
            table.addCell(cellule(formatMontant(ligne.interets()), dataFont, bg, Element.ALIGN_RIGHT));
            table.addCell(cellule(formatMontant(ligne.amortissement()), dataFont, bg, Element.ALIGN_RIGHT));
            table.addCell(cellule(formatMontant(ligne.echeance()), eFont, bg, Element.ALIGN_RIGHT));
            table.addCell(cellule(formatMontant(ligne.capitalFin()), dataFont, bg, Element.ALIGN_RIGHT));

            alt = !alt;
        }

        return table;
    }

    // =========================================================
    // Pied de page
    // =========================================================

    private PdfPTable buildPiedDePage(String date) {
        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(100);
        table.setSpacingBefore(8f);

        Font boldFont = new Font(Font.HELVETICA, 8, Font.BOLD, CBAO_DARK);
        Font normFont = new Font(Font.HELVETICA, 7, Font.NORMAL, LABEL_GRAY);
        Font italFont = new Font(Font.HELVETICA, 7, Font.ITALIC, LABEL_GRAY);

        PdfPCell cell = new PdfPCell();
        cell.setBackgroundColor(BG_LIGHT);
        cell.setBorder(Rectangle.TOP);
        cell.setBorderColor(BORDER_GRAY);
        cell.setBorderWidth(0.5f);
        cell.setPadding(10f);

        Paragraph name = new Paragraph("CBAO — GROUPE ATTIJARIWAFA BANK", boldFont);
        name.setAlignment(Element.ALIGN_CENTER);
        cell.addElement(name);

        Paragraph addr = new Paragraph(
                "Siège social : 1, Place de l'Indépendance — BP 129, Dakar, Sénégal", normFont);
        addr.setAlignment(Element.ALIGN_CENTER);
        addr.setSpacingBefore(3f);
        cell.addElement(addr);

        Paragraph capital = new Paragraph(
                "Capital : 11 500 000 000 FCFA  ·  www.cbao.sn", normFont);
        capital.setAlignment(Element.ALIGN_CENTER);
        cell.addElement(capital);

        Paragraph disclaimer = new Paragraph(
                "Document généré le " + date
                        + " — Simulation à titre purement indicatif, sans valeur contractuelle.", italFont);
        disclaimer.setAlignment(Element.ALIGN_CENTER);
        disclaimer.setSpacingBefore(6f);
        cell.addElement(disclaimer);

        Paragraph contacts = new Paragraph(
                "+221 33 839 96 96   |   contact@cbao.sn   |   www.cbao.sn", normFont);
        contacts.setAlignment(Element.ALIGN_CENTER);
        contacts.setSpacingBefore(4f);
        cell.addElement(contacts);

        table.addCell(cell);
        return table;
    }

    // =========================================================
    // Helpers de construction
    // =========================================================

    private PdfPCell borderedCell() {
        PdfPCell cell = new PdfPCell();
        cell.setBorderColor(BORDER_GRAY);
        cell.setBorderWidth(0.5f);
        cell.setPadding(10f);
        return cell;
    }

    private PdfPCell cellule(String text, Font font, Color bg, int align) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(bg);
        cell.setBorder(Rectangle.NO_BORDER);
        cell.setPadding(4f);
        cell.setHorizontalAlignment(align);
        return cell;
    }

    private Paragraph spacer(float height) {
        Paragraph p = new Paragraph(" ");
        p.setSpacingAfter(height);
        return p;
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
            img.scaleToFit(160f, 40f);
            return img;
        } catch (Exception e) {
            log.warn("Logo CBAO introuvable — en-tête sans image : {}", e.getMessage());
            return null;
        }
    }

    // =========================================================
    // Formatage
    // =========================================================

    private String formatMontant(BigDecimal value) {
        if (value == null) {
            return "—";
        }
        NumberFormat nf = NumberFormat.getNumberInstance(LOCALE_FR);
        nf.setMaximumFractionDigits(0);
        nf.setMinimumFractionDigits(0);
        return nf.format(value);
    }
}
