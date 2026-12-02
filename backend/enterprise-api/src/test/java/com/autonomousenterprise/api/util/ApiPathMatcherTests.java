
package com.autonomousenterprise.api.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class ApiPathMatcherTests {

    @Test
    void matchesApiRootPath() {
        MockHttpServletRequest request =
                new MockHttpServletRequest("GET", "/api");

        assertThat(ApiPathMatcher.isApiRequest(request)).isTrue();
    }

    @Test
    void matchesNestedApiPaths() {
        MockHttpServletRequest request =
                new MockHttpServletRequest("GET", "/api/users");

        assertThat(ApiPathMatcher.isApiRequest(request)).isTrue();
    }

    @Test
    void rejectsPathsOutsideApiBoundary() {
        MockHttpServletRequest apixRequest =
                new MockHttpServletRequest("GET", "/apix");

        MockHttpServletRequest apiaryRequest =
                new MockHttpServletRequest("GET", "/apiary");

        MockHttpServletRequest otherRequest =
                new MockHttpServletRequest("GET", "/other");

        assertThat(ApiPathMatcher.isApiRequest(apixRequest)).isFalse();
        assertThat(ApiPathMatcher.isApiRequest(apiaryRequest)).isFalse();
        assertThat(ApiPathMatcher.isApiRequest(otherRequest)).isFalse();
    }

    @Test
    void matchesApiPathAfterRemovingServletContextPath() {
        MockHttpServletRequest request =
                new MockHttpServletRequest("GET", "/app/api/users");

        request.setContextPath("/app");

        assertThat(ApiPathMatcher.isApiRequest(request)).isTrue();
    }
}
