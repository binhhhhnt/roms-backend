package com.roms.dto.response;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class StationMenuCategoryNode {
    private Long id;
    private String name;
    private List<StationMenuItemNode> items;

    @Getter
    @Builder
    public static class StationMenuItemNode {
        private Long id;
        private String name;
        private Long effectiveStationId;
        private String effectiveStationName;
    }
}
