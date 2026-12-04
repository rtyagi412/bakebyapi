package com.techspree.bakebyapi.common.persistence;

import com.techspree.bakebyapi.common.exception.ResourceNotFoundException;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.NoRepositoryBean;

@NoRepositoryBean
public interface BaseRepository<T extends BaseEntity> extends JpaRepository<T, UUID> {

  default T getRequired(UUID id, String resource) {
    return findById(id).orElseThrow(() -> new ResourceNotFoundException(resource, id));
  }
}
