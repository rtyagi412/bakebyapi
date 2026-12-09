package com.techspree.bakebyapi.catalog.mapper;

import com.techspree.bakebyapi.catalog.dto.ProductCategoryResponse;
import com.techspree.bakebyapi.catalog.dto.ProductResponse;
import com.techspree.bakebyapi.catalog.repository.ProductSummary;
import com.techspree.bakebyapi.common.config.CentralMapperConfig;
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
}
