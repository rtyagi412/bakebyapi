package com.techspree.bakebyapi.catalog.repository;

import com.techspree.bakebyapi.catalog.entity.Product;
import com.techspree.bakebyapi.common.persistence.BaseRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * A product is visible when it is active, its category is active and it has at least one active
 * variant.
 *
 * <p>The {@code findVisibleBy...} list methods share their parameters: a null {@code categoryId} or
 * {@code vegetarian} does not filter. {@code pattern} is a case-insensitive {@code like} pattern on
 * the product name with {@code \} as the escape character; it must not be null, and {@code %}
 * matches every name. The order is in the query, so callers must pass an unsorted {@link Pageable}.
 */
public interface ProductRepository extends BaseRepository<Product> {

  // Query text is assembled from these compile-time constants only, never from input.
  String SELECT_VISIBLE =
      "select new com.techspree.bakebyapi.catalog.repository.ProductSummary(p.id, p.name, p.slug,"
          + " p.description, p.imageUrl, p.vegetarian, c.id, c.name, c.slug, min(v.price))"
          + " from ProductVariant v join v.product p join p.category c"
          + " where v.active = true and p.active = true and c.active = true";

  String FILTERS =
      " and (cast(:categoryId as string) is null or c.id = :categoryId)"
          + " and (cast(:vegetarian as Boolean) is null or p.vegetarian = :vegetarian)"
          + " and lower(p.name) like lower(:pattern) escape '\\'";

  String GROUP_BY =
      " group by p.id, p.name, p.slug, p.description, p.imageUrl, p.vegetarian, c.id, c.name,"
          + " c.slug";

  String COUNT_VISIBLE =
      "select count(p) from Product p join p.category c"
          + " where p.active = true and c.active = true and exists"
          + " (select v.id from ProductVariant v where v.product = p and v.active = true)"
          + FILTERS;

  /** One visible product, or empty when it is unknown or hidden. */
  @Query(SELECT_VISIBLE + " and p.id = :productId" + GROUP_BY)
  Optional<ProductSummary> findVisibleById(@Param("productId") UUID productId);

  /** Visible products ordered by name, then id. */
  @Query(
      value = SELECT_VISIBLE + FILTERS + GROUP_BY + " order by p.name, p.id",
      countQuery = COUNT_VISIBLE)
  Page<ProductSummary> findVisibleByNameAsc(
      @Param("categoryId") UUID categoryId,
      @Param("vegetarian") Boolean vegetarian,
      @Param("pattern") String pattern,
      Pageable pageable);

  /** Visible products ordered by name descending, then id. */
  @Query(
      value = SELECT_VISIBLE + FILTERS + GROUP_BY + " order by p.name desc, p.id",
      countQuery = COUNT_VISIBLE)
  Page<ProductSummary> findVisibleByNameDesc(
      @Param("categoryId") UUID categoryId,
      @Param("vegetarian") Boolean vegetarian,
      @Param("pattern") String pattern,
      Pageable pageable);

  /** Visible products ordered by from-price, then name and id. */
  @Query(
      value = SELECT_VISIBLE + FILTERS + GROUP_BY + " order by min(v.price), p.name, p.id",
      countQuery = COUNT_VISIBLE)
  Page<ProductSummary> findVisibleByPriceAsc(
      @Param("categoryId") UUID categoryId,
      @Param("vegetarian") Boolean vegetarian,
      @Param("pattern") String pattern,
      Pageable pageable);

  /** Visible products ordered by from-price descending, then name and id. */
  @Query(
      value = SELECT_VISIBLE + FILTERS + GROUP_BY + " order by min(v.price) desc, p.name, p.id",
      countQuery = COUNT_VISIBLE)
  Page<ProductSummary> findVisibleByPriceDesc(
      @Param("categoryId") UUID categoryId,
      @Param("vegetarian") Boolean vegetarian,
      @Param("pattern") String pattern,
      Pageable pageable);
}
