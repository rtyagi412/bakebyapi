package com.techspree.bakebyapi.common.exception;

import static org.assertj.core.api.Assertions.assertThat;

import com.techspree.bakebyapi.common.config.SecurityConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * Web slice with no application controllers: {@code controllers} names the advice only, so the
 * slice loads {@link GlobalExceptionHandler} and no controller. Every URL is unmatched.
 */
@WebMvcTest(controllers = GlobalExceptionHandler.class)
@Import(SecurityConfig.class)
class GlobalExceptionHandlerTest {

  private static final String UNMATCHED_URL = "/api/v1/nothing-here";

  @Autowired private MockMvcTester mvc;

  @Test
  @WithMockUser
  @DisplayName("AC-14: an authenticated call to an unmatched URL is 404 ErrorDetails NOT_FOUND")
  void unmatchedUrlIs404ErrorDetails() throws Exception {
    // Act
    MvcTestResult result = mvc.get().uri(UNMATCHED_URL).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(404);
    assertThat(result).bodyJson().extractingPath("$.title").isEqualTo("Not Found");
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("NOT_FOUND");
    assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Resource not found");
    assertThat(result).bodyJson().doesNotHavePath("$.errors");
    assertThat(result.getResponse().getContentAsString()).doesNotContain("nothing-here");
  }

  @Test
  @DisplayName("AC-14: default deny is unchanged; an unmatched URL without a token is 401")
  void unmatchedUrlWithoutTokenIsStill401() {
    // Act
    MvcTestResult result = mvc.get().uri(UNMATCHED_URL).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(401);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("UNAUTHENTICATED");
  }
}
