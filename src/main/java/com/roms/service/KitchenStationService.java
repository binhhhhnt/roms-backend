package com.roms.service;

import com.roms.dto.request.KitchenStationRequest;
import com.roms.dto.response.KitchenStationResponse;
import com.roms.dto.response.StationMenuCategoryNode;

import java.util.List;

public interface KitchenStationService {

    List<KitchenStationResponse> getActiveStations();

    List<KitchenStationResponse> getAllStationsForOwner();

    KitchenStationResponse createStation(KitchenStationRequest request);

    KitchenStationResponse updateStation(Long id, KitchenStationRequest request);

    void deleteStation(Long id);

    List<StationMenuCategoryNode> getMenuAssignmentTree();

    void assignMenuItems(Long stationId, List<Long> menuItemIds);
}
