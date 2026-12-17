package dev.claimsense.extraction;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PhiRedactorTest {

    private final PhiRedactor redactor = new PhiRedactor();

    @Test
    void removesIdentifiersAndKeepsAReversibleMemberToken() {
        String doc = """
                Patient Name: Maria Delgado
                DOB: 04/12/1981
                Member ID: NWH448210937
                SSN: 512-44-8890
                Phone: (813) 555-0142
                NPI: 1457382910
                CPT: 99214
                """;
        PhiRedactor.Redaction r = redactor.redact(doc);

        assertThat(r.text()).doesNotContain("Maria", "Delgado", "04/12/1981", "512-44-8890", "555-0142", "NWH448210937");
        assertThat(r.text()).contains("[MEMBER_ID_1]", "NPI: 1457382910", "CPT: 99214");
        assertThat(r.restore("[MEMBER_ID_1]")).isEqualTo("NWH448210937");
    }

    @Test
    void toleratesOcrLetterSwaps() {
        PhiRedactor.Redaction r = redactor.redact("Patlent Name : Daniel Kim\nMember ld: NWH33O918274\n");
        assertThat(r.text()).doesNotContain("Daniel", "NWH33O918274");
    }
}
