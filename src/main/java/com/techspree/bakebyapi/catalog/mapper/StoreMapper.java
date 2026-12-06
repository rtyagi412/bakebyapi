package com.techspree.bakebyapi.catalog.mapper;

import com.techspree.bakebyapi.catalog.dto.OpeningHoursResponse;
import com.techspree.bakebyapi.catalog.dto.StoreDetailResponse;
import com.techspree.bakebyapi.catalog.dto.StoreResponse;
import com.techspree.bakebyapi.catalog.entity.Store;
import com.techspree.bakebyapi.catalog.entity.StoreOperatingHours;
import com.techspree.bakebyapi.common.config.CentralMapperConfig;
import java.time.DayOfWeek;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = CentralMapperConfig.class)
public interface StoreMapper {

  StoreResponse toResponse(Store store);

  @Mapping(target = "opensAt", source = "openingTime")
  @Mapping(target = "closesAt", source = "closingTime")
  OpeningHoursResponse toOpeningHoursResponse(StoreOperatingHours hours);

  /** Converts an ISO 8601 day number (1 = Monday ... 7 = Sunday) to a {@link DayOfWeek}. */
  default DayOfWeek toDayOfWeek(short isoDay) {
    return DayOfWeek.of(isoDay);
  }

  /** A closed day with no times, used for a day that has no opening-hours row. */
  @Mapping(target = "dayOfWeek", source = "dayOfWeek")
  @Mapping(target = "closed", constant = "true")
  @Mapping(target = "opensAt", ignore = true)
  @Mapping(target = "closesAt", ignore = true)
  OpeningHoursResponse closedDay(DayOfWeek dayOfWeek);

  @Mapping(target = "openingHours", source = "openingHours")
  StoreDetailResponse toDetailResponse(Store store, List<OpeningHoursResponse> openingHours);
}
