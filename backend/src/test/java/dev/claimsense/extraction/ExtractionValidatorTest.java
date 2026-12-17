package dev.claimsense.extraction;

import dev.claimsense.extraction.FieldResult.Confidence;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ExtractionValidatorTest {

    private static final String DOC = "Date of Service: 03/14/2026\nCPT: 99214\nICD-10: E11.9\nTotal Charges: $1,185.00";
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 16);

    private static ExtractedClaim claim(String cpt, String cptQuote, String date) {
        return new ExtractedClaim("M1", "Clinic", "1457382910", date, cpt, "E11.9", 1185.0, "", "",
                List.of(new ExtractedClaim.Evidence("procedureCode", cptQuote),
                        new ExtractedClaim.Evidence("serviceDate", "Date of Service: 03/14/2026"),
                        new ExtractedClaim.Evidence("billedAmount", "Total Charges: $1,185.00")));
    }

    @Test
    void groundedValuesAreHighConfidence() {
        var fields = ExtractionValidator.validate(claim("99214", "CPT: 99214", "2026-03-14"), DOC, TODAY);
        assertThat(fields.get("procedureCode").confidence()).isEqualTo(Confidence.HIGH);
        assertThat(fields.get("serviceDate").confidence()).isEqualTo(Confidence.HIGH); // data reescrita ainda confere
        assertThat(fields.get("billedAmount").confidence()).isEqualTo(Confidence.HIGH);
    }

    @Test
    void hallucinatedEvidenceIsLowConfidence() {
        var fields = ExtractionValidator.validate(claim("99215", "CPT: 99215", "2026-03-14"), DOC, TODAY);
        assertThat(fields.get("procedureCode").confidence()).isEqualTo(Confidence.LOW);
        assertThat(fields.get("procedureCode").issues()).contains("Citação de evidência não encontrada no documento");
    }

    @Test
    void groundedQuoteButDifferentValueIsFlagged() {
        var fields = ExtractionValidator.validate(claim("99215", "CPT: 99214", "2026-03-14"), DOC, TODAY);
        assertThat(fields.get("procedureCode").confidence()).isEqualTo(Confidence.MEDIUM);
    }

    @Test
    void futureDatesAndMissingRequiredFieldsAreLow() {
        var fields = ExtractionValidator.validate(claim("", "", "2027-01-01"), DOC, TODAY);
        assertThat(fields.get("serviceDate").confidence()).isEqualTo(Confidence.LOW);
        assertThat(fields.get("procedureCode").confidence()).isEqualTo(Confidence.LOW);
    }
}
