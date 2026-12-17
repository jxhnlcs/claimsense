package dev.claimsense.api;

import dev.claimsense.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Ponta a ponta via HTTP, JPA e um PostgreSQL de verdade (Testcontainers). Pulado se o Docker não estiver rodando. */
@Testcontainers(disabledWithoutDocker = true)
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {"claimsense.seed.enabled=false", "claimsense.extraction.provider=regex"})
@AutoConfigureMockMvc
class ClaimApiIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Test
    void submitScoreRouteAndDecide() throws Exception {
        String claim = """
                {"memberId":"NWH771034562","providerNpi":"1093847561","providerName":"St. Augustine Imaging",
                 "serviceDate":"2026-02-03","procedureCode":"73721","diagnosisCode":"F41.1",
                 "billedAmount":3950.00,"inNetwork":false,"priorAuthNumber":null}""";
        String body = mvc.perform(post("/api/claims").contentType(MediaType.APPLICATION_JSON).content(claim))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.memberId").value("********4562"))
                .andExpect(jsonPath("$.riskFactors.length()").value(9))
                .andReturn().getResponse().getContentAsString();
        long id = Long.parseLong(body.replaceAll(".*\"id\":(\\d+).*", "$1"));

        mvc.perform(post("/api/claims/" + id + "/decision").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"DENY\",\"note\":\"Diagnosis does not support MRI of the knee\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DENIED"));

        mvc.perform(post("/api/claims/" + id + "/decision").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"decision\":\"APPROVE\"}"))
                .andExpect(status().isConflict());

        mvc.perform(get("/api/claims"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].topFactor").isNotEmpty());

        mvc.perform(get("/api/claims/" + id + "/events"))
                .andExpect(jsonPath("$.length()").value(4)); // recebido, pontuado, roteado, decisão
    }

    @Test
    void rejectsInvalidCodes() throws Exception {
        mvc.perform(post("/api/claims").contentType(MediaType.APPLICATION_JSON).content("""
                        {"memberId":"M1","providerNpi":"123","providerName":"X","serviceDate":"2026-02-03",
                         "procedureCode":"ABC","diagnosisCode":"??","billedAmount":10,"inNetwork":true}"""))
                .andExpect(status().isBadRequest());
    }
}
