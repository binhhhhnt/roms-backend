package com.roms.service;

import com.roms.dto.request.UpdatePreparationRecipeRequest;
import com.roms.dto.response.PreparationRecipeResponse;

public interface PreparationRecipeService {

    PreparationRecipeResponse getRecipe(Long preparationId);

    PreparationRecipeResponse replaceRecipe(Long preparationId, UpdatePreparationRecipeRequest request);
}
