package com.techspree.bakebyapi.catalog.service;

import com.techspree.bakebyapi.catalog.dto.StoreResponse;
import com.techspree.bakebyapi.catalog.mapper.StoreMapper;
import com.techspree.bakebyapi.catalog.repository.StoreRepository;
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
}
