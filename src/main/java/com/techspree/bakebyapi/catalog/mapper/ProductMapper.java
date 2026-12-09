package com.techspree.bakebyapi.catalog.mapper;

import com.techspree.bakebyapi.catalog.dto.AllergenResponse;
import com.techspree.bakebyapi.catalog.dto.ProductCategoryResponse;
import com.techspree.bakebyapi.catalog.dto.ProductDetailResponse;
import com.techspree.bakebyapi.catalog.dto.ProductResponse;
import com.techspree.bakebyapi.catalog.dto.ProductVariantResponse;
import com.techspree.bakebyapi.catalog.entity.Allergen;
import com.techspree.bakebyapi.catalog.entity.ProductVariant;
import com.techspree.bakebyapi.catalog.repository.ProductSummary;
import com.techspree.bakebyapi.common.config.CentralMapperConfig;
import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = CentralMapperConfig.class)
public interface ProductMapper {

  @Mapping(target = "category", source = ".")
  ProductResponse toResponse(ProductSummary summary);

  @Mapping(target = "id", source = "categoryId")
  @Mapping(target = "name", source = "categoryName")
  @Mapping(target = "slug", source = "categorySlug")
  ProductCategoryResponse toCategory(ProductSummary summary);

  ProductVariantResponse toVariantResponse(ProductVariant variant);

  List<ProductVariantResponse> toVariantResponses(List<ProductVariant> variants);

  AllergenResponse toAllergenResponse(Allergen allergen);

  List<AllergenResponse> toAllergenResponses(List<Allergen> allergens);

  @Mapping(target = "category", source = "summary")
  @Mapping(target = "id", source = "summary.id")
  @Mapping(target = "name", source = "summary.name")
  @Mapping(target = "slug", source = "summary.slug")
  @Mapping(target = "description", source = "summary.description")
  @Mapping(target = "imageUrl", source = "summary.imageUrl")
  @Mapping(target = "vegetarian", source = "summary.vegetarian")
  @Mapping(target = "fromPrice", source = "summary.fromPrice")
  ProductDetailResponse toDetailResponse(
      ProductSummary summary,
      List<ProductVariantResponse> variants,
      List<AllergenResponse> allergens);
}
