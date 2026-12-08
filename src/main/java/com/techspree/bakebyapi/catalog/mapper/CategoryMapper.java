package com.techspree.bakebyapi.catalog.mapper;

import com.techspree.bakebyapi.catalog.dto.CategoryResponse;
import com.techspree.bakebyapi.catalog.entity.Category;
import com.techspree.bakebyapi.common.config.CentralMapperConfig;
import java.util.List;
import org.mapstruct.Mapper;

@Mapper(config = CentralMapperConfig.class)
public interface CategoryMapper {

  CategoryResponse toResponse(Category category);

  List<CategoryResponse> toResponses(List<Category> categories);
}
