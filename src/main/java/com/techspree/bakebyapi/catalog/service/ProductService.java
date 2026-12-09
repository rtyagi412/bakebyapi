package com.techspree.bakebyapi.catalog.service;

import com.techspree.bakebyapi.catalog.dto.ProductQuery;
import com.techspree.bakebyapi.catalog.dto.ProductResponse;
import com.techspree.bakebyapi.catalog.mapper.ProductMapper;
import com.techspree.bakebyapi.catalog.repository.ProductRepository;
import com.techspree.bakebyapi.catalog.repository.ProductSummary;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProductService {

  private final ProductRepository productRepository;
  private final ProductMapper productMapper;

  /**
   * Lists the products customers can buy, one page at a time, optionally filtered by category,
   * vegetarian flag and part of the name, sorted by name or lowest price.
   */
  @Transactional(readOnly = true)
  public Page<ProductResponse> listProducts(ProductQuery query) {
    String pattern = toPattern(query.search());
    Pageable pageable = PageRequest.of(query.page(), query.size());
    Page<ProductSummary> found =
        switch (query.sort()) {
          case NAME_ASC ->
              productRepository.findVisibleByNameAsc(
                  query.categoryId(), query.vegetarian(), pattern, pageable);
          case NAME_DESC ->
              productRepository.findVisibleByNameDesc(
                  query.categoryId(), query.vegetarian(), pattern, pageable);
          case PRICE_ASC ->
              productRepository.findVisibleByPriceAsc(
                  query.categoryId(), query.vegetarian(), pattern, pageable);
          case PRICE_DESC ->
              productRepository.findVisibleByPriceDesc(
                  query.categoryId(), query.vegetarian(), pattern, pageable);
        };
    Page<ProductResponse> result = found.map(productMapper::toResponse);
    log.debug(
        "Listed products page={} size={} count={}",
        query.page(),
        query.size(),
        result.getNumberOfElements());
    return result;
  }

  /** Strips the term, escapes like wildcards and wraps it; blank or null matches every name. */
  private static String toPattern(String search) {
    if (search == null || search.isBlank()) {
      return "%";
    }
    String escaped = search.strip().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    return "%" + escaped + "%";
  }
}
