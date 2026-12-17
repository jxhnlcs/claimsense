package dev.claimsense.extraction;

import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ExtractionConfig {

    private static final Logger log = LoggerFactory.getLogger(ExtractionConfig.class);

    @Bean
    DocumentExtractor documentExtractor(@Value("${claimsense.extraction.provider}") String provider,
                                        @Value("${claimsense.extraction.model}") String model) {
        boolean hasKey = isSet("ANTHROPIC_API_KEY") || isSet("ANTHROPIC_AUTH_TOKEN");
        boolean useClaude = provider.equals("claude") || (provider.equals("auto") && hasKey);
        if (useClaude) {
            log.info("Extração de documentos: Claude ({})", model);
            return new ClaudeDocumentExtractor(AnthropicOkHttpClient.fromEnv(), model);
        }
        log.info("Extração de documentos: regex (defina ANTHROPIC_API_KEY para usar o Claude)");
        return new RegexDocumentExtractor();
    }

    /** O docker compose passa variáveis não definidas como texto vazio, então vazio conta como ausente. */
    private static boolean isSet(String name) {
        String v = System.getenv(name);
        return v != null && !v.isBlank();
    }
}
