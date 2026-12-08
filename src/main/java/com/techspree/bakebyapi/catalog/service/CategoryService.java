package com.techspree.bakebyapi.catalog.service;

import com.techspree.bakebyapi.catalog.dto.CategoryResponse;
import com.techspree.bakebyapi.catalog.entity.Category;
import com.techspree.bakebyapi.catalog.mapper.CategoryMapper;
import com.techspree.bakebyapi.catalog.repository.CategoryRepository;
import com.techspree.bakebyapi.common.exception.ResourceNotFoundException;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class CategoryService {

  private final CategoryRepository categoryRepository;
  private final CategoryMapper categoryMapper;

  /** Lists the categories of baked goods customers can browse, in display order. */
  @Transactional(readOnly = true)
  public List<CategoryResponse> listCategories() {
    List<CategoryResponse> result =
        categoryMapper.toResponses(
            categoryRepository.findByActiveTrueOrderByDisplayOrderAscNameAsc());
    log.debug("Listed categories count={}", result.size());
    return result;
  }

  /**
   * Gets an active category's name, slug, description and image.
   *
   * @throws ResourceNotFoundException if no active category has this id
   */
  @Transactional(readOnly = true)
  public CategoryResponse getCategory(UUID categoryId) {
    Category category =
        categoryRepository
            .findByIdAndActiveTrue(categoryId)
            .orElseThrow(() -> {
              log.debug("Category not found categoryId={}", categoryId);
              return new ResourceNotFoundException("Category", categoryId);
            });
    CategoryResponse result = categoryMapper.toResponse(category);
    log.debug("Got category categoryId={}", categoryId);
    return result;
  }
}
