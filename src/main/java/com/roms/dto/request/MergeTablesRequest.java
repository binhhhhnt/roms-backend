package com.roms.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class MergeTablesRequest {

    @NotEmpty(message = "Danh sách bàn cần gộp không được để trống")
    private List<@NotNull(message = "Table ID không được null") Long> tableIds;
}
