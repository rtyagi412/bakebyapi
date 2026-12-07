package com.techspree.bakebyapi.catalog.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.techspree.bakebyapi.catalog.dto.DeliveryZoneResponse;
import com.techspree.bakebyapi.catalog.dto.OpeningHoursResponse;
import com.techspree.bakebyapi.catalog.dto.StoreDetailResponse;
import com.techspree.bakebyapi.catalog.dto.StoreResponse;
import com.techspree.bakebyapi.catalog.service.StoreService;
import com.techspree.bakebyapi.common.config.SecurityConfig;
import com.techspree.bakebyapi.common.exception.ResourceNotFoundException;
import java.math.BigDecimal;
import java.net.URI;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@WebMvcTest(StoreController.class)
@Import(SecurityConfig.class)
class StoreControllerTest {

  @Autowired private MockMvcTester mvc;

  @MockitoBean private StoreService storeService;

  @Test
  @DisplayName("AC-14: GET /api/v1/stores?size=100 is accepted with 200")
  void sizeHundredIsAccepted() {
    // Arrange
    StoreResponse store =
        new StoreResponse(
            UUID.fromString("0193a1b2-0000-7000-8000-000000000001"),
            "Bakeby Ballabgarh",
            "ballabgarh",
            "45 Main Bazaar Road",
            null,
            "Faridabad",
            "Haryana",
            "121004",
            "+91 129 4000 1004");
    given(storeService.listStores(null, 0, 100))
        .willReturn(new PageImpl<>(List.of(store), PageRequest.of(0, 100), 1));

    // Act
    MvcTestResult result = mvc.get().uri("/api/v1/stores?size=100").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.data[0].code").isEqualTo("ballabgarh");
    assertThat(result).bodyJson().extractingPath("$.page.number").isEqualTo(0);
    assertThat(result).bodyJson().extractingPath("$.page.size").isEqualTo(100);
    assertThat(result).bodyJson().extractingPath("$.page.totalElements").isEqualTo(1);
    assertThat(result).bodyJson().extractingPath("$.page.totalPages").isEqualTo(1);
    verify(storeService).listStores(null, 0, 100);
  }

  @Test
  @DisplayName("AC-15: GET /api/v1/stores?size=101 is 400 VALIDATION_FAILED with an error for size")
  void sizeAboveHundredIs400() {
    // Act
    MvcTestResult result = mvc.get().uri("/api/v1/stores?size=101").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(400);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
    assertThat(result).bodyJson().extractingPath("$.errors").asArray().hasSize(1);
    assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo("size");
    verifyNoInteractions(storeService);
  }

  static Stream<Arguments> invalidPaging() {
    return Stream.of(
        Arguments.of("size=0", "size"),
        Arguments.of("page=-1", "page"),
        Arguments.of("page=abc", "page"));
  }

  @ParameterizedTest(name = "[{index}] ?{0} is rejected for {1}")
  @MethodSource("invalidPaging")
  @DisplayName("AC-16: invalid paging is 400 VALIDATION_FAILED naming the bad parameter")
  void invalidPagingIs400(String query, String field) {
    // Act
    MvcTestResult result = mvc.get().uri("/api/v1/stores?" + query).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(400);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
    assertThat(result).bodyJson().extractingPath("$.errors").asArray().hasSize(1);
    assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo(field);
    verifyNoInteractions(storeService);
  }

  @Test
  @DisplayName("AC-16: a non-integer page is rejected without echoing the value")
  void nonIntegerPageIsNotEchoed() {
    // Act
    MvcTestResult result = mvc.get().uri("/api/v1/stores?page=abcxyz").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.errors[0].message")
        .isEqualTo("must be a valid integer");
    assertThat(result).bodyText().doesNotContain("abcxyz");
  }

  @ParameterizedTest(name = "[{index}] sort=\"{0}\" is rejected")
  @ValueSource(strings = {"name", "name,desc", ""})
  @DisplayName("AC-18: any sort parameter is 400 VALIDATION_FAILED with an error for sort")
  void sortParameterIs400(String sort) {
    // Act
    MvcTestResult result = mvc.get().uri("/api/v1/stores").param("sort", sort).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
    assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo("sort");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.errors[0].message")
        .isEqualTo("sorting is not supported");
    verifyNoInteractions(storeService);
  }

  @ParameterizedTest(name = "[{index}] pincode=\"{0}\" is rejected")
  @ValueSource(strings = {"12345", "1234567", "12345a", "<script>"})
  @DisplayName("AC-17: a malformed pincode is 400 VALIDATION_FAILED with one error for pincode")
  void malformedPincodeIs400(String pincode) {
    // Act
    MvcTestResult result = mvc.get().uri("/api/v1/stores").param("pincode", pincode).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(400);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
    assertThat(result).bodyJson().extractingPath("$.errors").asArray().hasSize(1);
    assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo("pincode");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.errors[0].message")
        .isEqualTo("must be exactly 6 digits");
    assertThat(result).bodyText().doesNotContain("<script>").doesNotContain(pincode);
    verifyNoInteractions(storeService);
  }

  @Test
  @DisplayName("AC-7: a valid pincode is passed through to the service and its stores returned")
  void validPincodeIsPassedToService() {
    // Arrange
    StoreResponse store =
        new StoreResponse(
            UUID.fromString("0193a1b2-0000-7000-8000-000000000002"),
            "Bakeby Sector 15",
            "sector-15",
            "Shop 12, Sector 15 Market",
            "Near Ajronda Chowk",
            "Faridabad",
            "Haryana",
            "121007",
            "+91 129 4000 1001");
    given(storeService.listStores("121007", 0, 20))
        .willReturn(new PageImpl<>(List.of(store), PageRequest.of(0, 20), 1));

    // Act
    MvcTestResult result = mvc.get().uri("/api/v1/stores?pincode=121007").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).bodyJson().extractingPath("$.data").asArray().hasSize(1);
    assertThat(result).bodyJson().extractingPath("$.data[0].code").isEqualTo("sector-15");
    assertThat(result).bodyJson().extractingPath("$.page.totalElements").isEqualTo(1);
    verify(storeService).listStores("121007", 0, 20);
  }

  @Test
  @DisplayName("AC-2: GET /api/v1/stores/{storeId} wraps the service result in data with no page")
  void getStoreReturnsServiceResult() {
    // Arrange
    UUID storeId = UUID.fromString("0193a1b2-0000-7000-8000-000000000002");
    StoreDetailResponse store =
        new StoreDetailResponse(
            storeId,
            "Bakeby Sector 15",
            "sector-15",
            "Shop 12, Sector 15 Market",
            "Near Ajronda Chowk",
            "Faridabad",
            "Haryana",
            "121007",
            "+91 129 4000 1001",
            List.of(
                new OpeningHoursResponse(
                    DayOfWeek.MONDAY, false, LocalTime.of(9, 0), LocalTime.of(21, 0)),
                new OpeningHoursResponse(DayOfWeek.SUNDAY, true, null, null)));
    given(storeService.getStore(storeId)).willReturn(store);

    // Act
    MvcTestResult result = mvc.get().uri("/api/v1/stores/{storeId}", storeId).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.data.id").isEqualTo(storeId.toString());
    assertThat(result).bodyJson().extractingPath("$.data.code").isEqualTo("sector-15");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data.openingHours[0].dayOfWeek")
        .isEqualTo("MONDAY");
    assertThat(result).bodyJson().extractingPath("$.data.openingHours[0].closed").isEqualTo(false);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data.openingHours[0].opensAt")
        .isEqualTo("09:00");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data.openingHours[0].closesAt")
        .isEqualTo("21:00");
    assertThat(result).bodyJson().extractingPath("$.data.openingHours[1].closed").isEqualTo(true);
    assertThat(result).bodyJson().hasPath("$.data.openingHours[1].opensAt");
    assertThat(result).bodyJson().extractingPath("$.data.openingHours[1].opensAt").isNull();
    assertThat(result).bodyJson().hasPath("$.data.openingHours[1].closesAt");
    assertThat(result).bodyJson().extractingPath("$.data.openingHours[1].closesAt").isNull();
    assertThat(result).bodyJson().doesNotHavePath("$.page");
    verify(storeService).getStore(storeId);
  }

  @Test
  @DisplayName(
      "AC-10: a store the service cannot find is 404 NOT_FOUND ErrorDetails, id not echoed")
  void getStoreNotFoundIsErrorDetails() {
    // Arrange
    UUID storeId = UUID.fromString("0193a1b2-0000-7000-8000-0000000000ff");
    given(storeService.getStore(storeId))
        .willThrow(new ResourceNotFoundException("Store", storeId));

    // Act
    MvcTestResult result = mvc.get().uri("/api/v1/stores/{storeId}", storeId).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(404);
    assertThat(result).bodyJson().extractingPath("$.title").isEqualTo("Not Found");
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("NOT_FOUND");
    assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Store not found");
    assertThat(result).bodyJson().doesNotHavePath("$.errors");
    assertThat(result).bodyText().doesNotContain(storeId.toString());
  }

  static Stream<Arguments> malformedStoreIds() {
    return Stream.of(
        Arguments.of("abc", "abc"),
        Arguments.of("123", "123"),
        Arguments.of("%3Cscript%3E", "script"));
  }

  @ParameterizedTest(name = "[{index}] /api/v1/stores/{0} is rejected")
  @MethodSource("malformedStoreIds")
  @DisplayName("AC-12: a storeId that is not a UUID is 400 VALIDATION_FAILED, value not echoed")
  void malformedStoreIdIs400(String rawPathSegment, String echoFragment) {
    // Act
    MvcTestResult result = mvc.get().uri(URI.create("/api/v1/stores/" + rawPathSegment)).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(400);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
    assertThat(result).bodyJson().extractingPath("$.errors").asArray().hasSize(1);
    assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo("storeId");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.errors[0].message")
        .isEqualTo("must be a valid UUID");
    assertThat(result).bodyText().doesNotContain(echoFragment).doesNotContain("<");
    verify(storeService, never()).getStore(any());
  }

  @Test
  @DisplayName("AC-1/AC-3: GET operating-hours wraps the service list in data with no page")
  void getOperatingHoursReturnsServiceResult() {
    // Arrange
    UUID storeId = UUID.fromString("0193a1b2-0000-7000-8000-000000000002");
    given(storeService.getOperatingHours(storeId))
        .willReturn(
            List.of(
                new OpeningHoursResponse(
                    DayOfWeek.MONDAY, false, LocalTime.of(9, 0), LocalTime.of(21, 0)),
                new OpeningHoursResponse(DayOfWeek.SUNDAY, true, null, null)));

    // Act
    MvcTestResult result =
        mvc.get().uri("/api/v1/stores/{storeId}/operating-hours", storeId).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.data").asArray().hasSize(2);
    assertThat(result).bodyJson().extractingPath("$.data[0].dayOfWeek").isEqualTo("MONDAY");
    assertThat(result).bodyJson().extractingPath("$.data[0].closed").isEqualTo(false);
    assertThat(result).bodyJson().extractingPath("$.data[0].opensAt").isEqualTo("09:00");
    assertThat(result).bodyJson().extractingPath("$.data[0].closesAt").isEqualTo("21:00");
    assertThat(result).bodyJson().extractingPath("$.data[1].closed").isEqualTo(true);
    assertThat(result).bodyJson().hasPath("$.data[1].opensAt");
    assertThat(result).bodyJson().extractingPath("$.data[1].opensAt").isNull();
    assertThat(result).bodyJson().hasPath("$.data[1].closesAt");
    assertThat(result).bodyJson().extractingPath("$.data[1].closesAt").isNull();
    assertThat(result).bodyJson().doesNotHavePath("$.page");
    verify(storeService).getOperatingHours(storeId);
  }

  @Test
  @DisplayName("AC-7: operating hours of a store the service cannot find is 404 NOT_FOUND")
  void getOperatingHoursNotFoundIsErrorDetails() {
    // Arrange
    UUID storeId = UUID.fromString("0193a1b2-0000-7000-8000-0000000000ff");
    given(storeService.getOperatingHours(storeId))
        .willThrow(new ResourceNotFoundException("Store", storeId));

    // Act
    MvcTestResult result =
        mvc.get().uri("/api/v1/stores/{storeId}/operating-hours", storeId).exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(404);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("NOT_FOUND");
    assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Store not found");
    assertThat(result).bodyJson().doesNotHavePath("$.errors");
    assertThat(result).bodyText().doesNotContain(storeId.toString());
  }

  @ParameterizedTest(name = "[{index}] /api/v1/stores/{0}/operating-hours is rejected")
  @MethodSource("malformedStoreIds")
  @DisplayName("AC-11: a non-UUID storeId on operating-hours is 400 and the service is not called")
  void getOperatingHoursMalformedIdIs400(String rawPathSegment, String echoFragment) {
    // Act
    MvcTestResult result =
        mvc.get()
            .uri(URI.create("/api/v1/stores/" + rawPathSegment + "/operating-hours"))
            .exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
    assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo("storeId");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.errors[0].message")
        .isEqualTo("must be a valid UUID");
    assertThat(result).bodyText().doesNotContain(echoFragment).doesNotContain("<");
    verify(storeService, never()).getOperatingHours(any());
  }

  private static final String ZONE_URL = "/api/v1/stores/{storeId}/delivery-zones/{pinCode}";

  @Test
  @DisplayName("AC-2/AC-4: GET delivery-zone wraps the service result in data with no page")
  void getDeliveryZoneReturnsServiceResult() {
    // Arrange
    UUID storeId = UUID.fromString("0193a1b2-0000-7000-8000-000000000002");
    given(storeService.getDeliveryZone(storeId, "121006"))
        .willReturn(
            new DeliveryZoneResponse("121006", new BigDecimal("40.00"), new BigDecimal("499.00")));

    // Act
    MvcTestResult result = mvc.get().uri(ZONE_URL, storeId, "121006").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.OK);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.data.pincode").isEqualTo("121006");
    assertThat(result).bodyJson().extractingPath("$.data.deliveryFee").isInstanceOf(Number.class);
    assertThat(result)
        .bodyJson()
        .extractingPath("$.data.minimumOrderAmount")
        .isInstanceOf(Number.class);
    assertThat(result)
        .bodyText()
        .contains("\"deliveryFee\":40.00", "\"minimumOrderAmount\":499.00");
    assertThat(result).bodyJson().doesNotHavePath("$.page");
    verify(storeService).getDeliveryZone(storeId, "121006");
  }

  @Test
  @DisplayName("AC-6: a zone the service cannot find is 404 NOT_FOUND ErrorDetails, id not echoed")
  void getDeliveryZoneNotFoundIsErrorDetails() {
    // Arrange
    UUID storeId = UUID.fromString("0193a1b2-0000-7000-8000-0000000000ff");
    given(storeService.getDeliveryZone(storeId, "121006"))
        .willThrow(new ResourceNotFoundException("Delivery zone", storeId));

    // Act
    MvcTestResult result = mvc.get().uri(ZONE_URL, storeId, "121006").exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(404);
    assertThat(result).bodyJson().extractingPath("$.title").isEqualTo("Not Found");
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("NOT_FOUND");
    assertThat(result).bodyJson().extractingPath("$.detail").isEqualTo("Delivery zone not found");
    assertThat(result).bodyJson().doesNotHavePath("$.errors");
    assertThat(result).bodyText().doesNotContain(storeId.toString(), "121006");
  }

  static Stream<Arguments> badPinCodes() {
    return Stream.of(
        Arguments.of("12100", "12100"),
        Arguments.of("1210066", "1210066"),
        Arguments.of("12100a", "12100a"),
        Arguments.of("%3Cscript%3E", "script"));
  }

  @ParameterizedTest(name = "[{index}] pinCode {0} is rejected")
  @MethodSource("badPinCodes")
  @DisplayName("AC-11: a pinCode that is not 6 digits is 400, field pinCode, service not called")
  void getDeliveryZoneBadPinCodeIs400(String rawPathSegment, String echoFragment) {
    // Arrange
    UUID storeId = UUID.fromString("0193a1b2-0000-7000-8000-000000000002");

    // Act
    MvcTestResult result =
        mvc.get()
            .uri(URI.create("/api/v1/stores/" + storeId + "/delivery-zones/" + rawPathSegment))
            .exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(400);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
    assertThat(result).bodyJson().extractingPath("$.errors").asArray().hasSize(1);
    assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo("pinCode");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.errors[0].message")
        .isEqualTo("must be exactly 6 digits");
    assertThat(result).bodyText().doesNotContain(echoFragment).doesNotContain("<");
    verify(storeService, never()).getDeliveryZone(any(), any());
  }

  @ParameterizedTest(name = "[{index}] /api/v1/stores/{0}/delivery-zones/121006 is rejected")
  @MethodSource("malformedStoreIds")
  @DisplayName("AC-12: a non-UUID storeId on delivery-zones is 400 and the service is not called")
  void getDeliveryZoneMalformedStoreIdIs400(String rawPathSegment, String echoFragment) {
    // Act
    MvcTestResult result =
        mvc.get()
            .uri(URI.create("/api/v1/stores/" + rawPathSegment + "/delivery-zones/121006"))
            .exchange();

    // Assert
    assertThat(result).hasStatus(HttpStatus.BAD_REQUEST);
    assertThat(result).hasContentTypeCompatibleWith(MediaType.APPLICATION_JSON);
    assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("VALIDATION_FAILED");
    assertThat(result).bodyJson().extractingPath("$.errors[0].field").isEqualTo("storeId");
    assertThat(result)
        .bodyJson()
        .extractingPath("$.errors[0].message")
        .isEqualTo("must be a valid UUID");
    assertThat(result).bodyText().doesNotContain(echoFragment).doesNotContain("<");
    verify(storeService, never()).getDeliveryZone(any(), any());
  }
}
