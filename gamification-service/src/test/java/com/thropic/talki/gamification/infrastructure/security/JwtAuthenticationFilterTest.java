package com.thropic.talki.gamification.infrastructure.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

/** SB2-03-A: el 401 va en inglés por defecto y en español con Accept-Language: es. */
class JwtAuthenticationFilterTest {

    private static final String SECRET = "test-secret-for-gamification-filter-at-least-32-bytes";

    private final ObjectMapper json = new ObjectMapper();
    private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(json, SECRET);

    private JsonNode rejectWith(String acceptLanguage) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/v1/gamification/anything");
        if (acceptLanguage != null) {
            request.addHeader("Accept-Language", acceptLanguage);
        }
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(401);
        return json.readTree(response.getContentAsString());
    }

    @Test
    void withoutToken_shouldAnswerInEnglishByDefault() throws Exception {
        JsonNode body = rejectWith(null);

        assertThat(body.get("code").asText()).isEqualTo("UNAUTHENTICATED");
        assertThat(body.get("message").asText()).isEqualTo("A valid token is required");
    }

    @ParameterizedTest
    @ValueSource(strings = {"es", "es-419", "es-PE", "es-PE,es;q=0.9,en;q=0.8", "ES-pe"})
    void withoutToken_shouldAnswerInSpanishWhenRequested(String acceptLanguage) throws Exception {
        JsonNode body = rejectWith(acceptLanguage);

        assertThat(body.get("code").asText()).isEqualTo("UNAUTHENTICATED");
        assertThat(body.get("message").asText()).isEqualTo("Se requiere un token válido");
    }

    @ParameterizedTest
    @ValueSource(strings = {"en", "en-US,es;q=0.9", "pt-BR", "estonian", ""})
    void withoutToken_shouldStayInEnglishForOtherLanguages(String acceptLanguage) throws Exception {
        assertThat(rejectWith(acceptLanguage).get("message").asText()).isEqualTo("A valid token is required");
    }
}
