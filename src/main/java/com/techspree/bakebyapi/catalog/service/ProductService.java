package com.techspree.bakebyapi.catalog.service;

import com.techspree.bakebyapi.catalog.dto.AllergenResponse;
import com.techspree.bakebyapi.catalog.dto.ProductDetailResponse;
import com.techspree.bakebyapi.catalog.dto.ProductQuery;
import com.techspree.bakebyapi.catalog.dto.ProductResponse;
import com.techspree.bakebyapi.catalog.dto.ProductVariantResponse;
import com.techspree.bakebyapi.catalog.mapper.ProductMapper;
import com.techspree.bakebyapi.catalog.repository.AllergenRepository;
import com.techspree.bakebyapi.catalog.repository.ProductRepository;
import com.techspree.bakebyapi.catalog.repository.ProductSummary;
import com.techspree.bakebyapi.catalog.repository.ProductVariantRepository;
import com.techspree.bakebyapi.common.exception.ResourceNotFoundException;
import java.util.List;
import java.util.UUID;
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
  private final ProductVariantRepository productVariantRepository;
  private final AllergenRepository allergenRepository;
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

  /**
   * Gets a product's description, category, available sizes with prices, and recorded allergens.
   *
   * @throws ResourceNotFoundException if no visible product has this id
   */
  @Transactional(readOnly = true)
  public ProductDetailResponse getProduct(UUID productId) {
    ProductSummary summary =
        productRepository
            .findVisibleById(productId)
            .orElseThrow(() -> {
              log.debug("Product not found or hidden productId={}", productId);
              return new ResourceNotFoundException("Product", productId);
            });
    List<ProductVariantResponse> variants =
        productMapper.toVariantResponses(
            productVariantRepository.findByProductIdAndActiveTrueOrderByPriceAscNameAsc(productId));
    List<AllergenResponse> allergens =
        productMapper.toAllergenResponses(allergenRepository.findByProductId(productId));
    log.debug(
        "Got product productId={} variants={} allergens={}",
        productId,
        variants.size(),
        allergens.size());
    return productMapper.toDetailResponse(summary, variants, allergens);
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
