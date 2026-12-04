package com.techspree.bakebyapi.catalog.mapper;

import com.techspree.bakebyapi.catalog.dto.StoreResponse;
import com.techspree.bakebyapi.catalog.entity.Store;
import com.techspree.bakebyapi.common.config.CentralMapperConfig;
import org.mapstruct.Mapper;

@Mapper(config = CentralMapperConfig.class)
public interface StoreMapper {

  StoreResponse toResponse(Store store);
}
