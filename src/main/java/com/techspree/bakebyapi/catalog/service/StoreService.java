package com.techspree.bakebyapi.catalog.service;

import com.techspree.bakebyapi.catalog.dto.OpeningHoursResponse;
import com.techspree.bakebyapi.catalog.dto.StoreDetailResponse;
import com.techspree.bakebyapi.catalog.dto.StoreResponse;
import com.techspree.bakebyapi.catalog.entity.Store;
import com.techspree.bakebyapi.catalog.entity.StoreOperatingHours;
import com.techspree.bakebyapi.catalog.mapper.StoreMapper;
import com.techspree.bakebyapi.catalog.repository.StoreOperatingHoursRepository;
import com.techspree.bakebyapi.catalog.repository.StoreRepository;
import com.techspree.bakebyapi.common.exception.ResourceNotFoundException;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class StoreService {

  private static final Sort ORDER = Sort.by("name", "code");

  private final StoreRepository storeRepository;
  private final StoreOperatingHoursRepository hoursRepository;
  private final StoreMapper storeMapper;

  /**
   * Lists active stores in name order, one page at a time; when a pincode is given, only stores
   * that deliver to it.
   */
  @Transactional(readOnly = true)
  public Page<StoreResponse> listStores(String pincode, int page, int size) {
    if (pincode == null) {
      Page<StoreResponse> result =
          storeRepository
              .findByActiveTrue(PageRequest.of(page, size, ORDER))
              .map(storeMapper::toResponse);
      log.debug("Listed stores page={} size={} count={}", page, size, result.getNumberOfElements());
      return result;
    }
    Page<StoreResponse> result =
        storeRepository
            .findActiveDeliveringTo(pincode, PageRequest.of(page, size))
            .map(storeMapper::toResponse);
    log.debug(
        "Listed stores pincode={} page={} size={} count={}",
        pincode,
        page,
        size,
        result.getNumberOfElements());
    return result;
  }

  /**
   * Gets an active store's contact details and its opening hours for each day of the week.
   *
   * @throws ResourceNotFoundException if no active store has this id
   */
  @Transactional(readOnly = true)
  public StoreDetailResponse getStore(UUID storeId) {
    Store store =
        storeRepository
            .findByIdAndActiveTrue(storeId)
            .orElseThrow(() -> {
              log.debug("Store not found storeId={}", storeId);
              return new ResourceNotFoundException("Store", storeId);
            });
    StoreDetailResponse result = storeMapper.toDetailResponse(store, weekFor(storeId));
    log.debug("Got store storeId={}", storeId);
    return result;
  }

  /**
   * Gets an active store's operating hours for each day of the week, Monday to Sunday.
   *
   * @throws ResourceNotFoundException if no active store has this id
   */
  @Transactional(readOnly = true)
  public List<OpeningHoursResponse> getOperatingHours(UUID storeId) {
    if (!storeRepository.existsByIdAndActiveTrue(storeId)) {
      log.debug("Store not found storeId={}", storeId);
      throw new ResourceNotFoundException("Store", storeId);
    }
    List<OpeningHoursResponse> week = weekFor(storeId);
    log.debug("Got operating hours storeId={}", storeId);
    return week;
  }

  /** Seven entries, Monday to Sunday; a day with no stored row is reported as closed. */
  private List<OpeningHoursResponse> weekFor(UUID storeId) {
    Map<Short, StoreOperatingHours> hoursByDay =
        hoursRepository.findByStoreIdOrderByDayOfWeek(storeId).stream()
            .collect(Collectors.toMap(StoreOperatingHours::getDayOfWeek, Function.identity()));
    List<OpeningHoursResponse> week = new ArrayList<>(DayOfWeek.values().length);
    for (DayOfWeek day : DayOfWeek.values()) {
      StoreOperatingHours row = hoursByDay.get((short) day.getValue());
      week.add(row != null ? storeMapper.toOpeningHoursResponse(row) : storeMapper.closedDay(day));
    }
    return week;
  }
}
