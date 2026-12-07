package com.techspree.bakebyapi.catalog.mapper;

import com.techspree.bakebyapi.catalog.dto.DeliveryZoneResponse;
import com.techspree.bakebyapi.catalog.entity.StoreDeliveryZone;
import com.techspree.bakebyapi.common.config.CentralMapperConfig;
import org.mapstruct.Mapper;

@Mapper(config = CentralMapperConfig.class)
public interface StoreDeliveryZoneMapper {

  DeliveryZoneResponse toResponse(StoreDeliveryZone zone);
}
