package com.roms.service.impl;

import com.roms.dto.request.PreparationRecipeItemRequest;
import com.roms.dto.request.UpdatePreparationRecipeRequest;
import com.roms.dto.response.PreparationRecipeResponse;
import com.roms.entity.Ingredient;
import com.roms.entity.PreparationRecipeItem;
import com.roms.enums.IngredientType;
import com.roms.exception.BusinessRuleException;
import com.roms.exception.ResourceNotFoundException;
import com.roms.repository.IngredientRepository;
import com.roms.repository.PreparationRecipeItemRepository;
import com.roms.service.PreparationRecipeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PreparationRecipeServiceImpl implements PreparationRecipeService {

    private final IngredientRepository ingredientRepository;
    private final PreparationRecipeItemRepository preparationRecipeItemRepository;

    @Override
    @Transactional(readOnly = true)
    public PreparationRecipeResponse getRecipe(Long preparationId) {
        Ingredient preparation = requirePreparation(preparationId);
        List<PreparationRecipeItem> items = preparationRecipeItemRepository
                .findByPreparationIdWithInputIngredient(preparationId);
        return toResponse(preparation, items);
    }

    @Override
    @Transactional
    public PreparationRecipeResponse replaceRecipe(Long preparationId, UpdatePreparationRecipeRequest request) {
        Ingredient preparation = requirePreparation(preparationId);

        List<PreparationRecipeItemRequest> reqItems = request.getItems();
        if (reqItems.isEmpty()) {
            throw new BusinessRuleException("EMPTY_PREPARATION_RECIPE",
                    "Công thức bán thành phẩm phải có ít nhất 1 nguyên liệu");
        }

        Set<Long> seenInputIds = new LinkedHashSet<>();
        for (PreparationRecipeItemRequest itemReq : reqItems) {
            Long inputId = itemReq.getInputIngredientId();
            if (inputId.equals(preparationId)) {
                throw new BusinessRuleException("CYCLIC_PREPARATION_RECIPE",
                        "Công thức bán thành phẩm không thể tự tham chiếu chính nó");
            }
            if (!seenInputIds.add(inputId)) {
                throw new BusinessRuleException("DUPLICATE_RECIPE_ITEM",
                        "Nguyên liệu bị trùng lặp trong công thức: #" + inputId);
            }
        }

        Map<Long, Ingredient> inputMap = ingredientRepository.findAllById(seenInputIds).stream()
                .collect(Collectors.toMap(Ingredient::getId, Function.identity()));
        if (inputMap.size() != seenInputIds.size()) {
            Long missingId = seenInputIds.stream()
                    .filter(id -> !inputMap.containsKey(id))
                    .findFirst()
                    .orElse(null);
            throw new ResourceNotFoundException("INGREDIENT_NOT_FOUND",
                    "Ingredient not found with id: " + missingId);
        }

        List<Long> nestedPrepIds = new ArrayList<>();
        for (Long inputId : seenInputIds) {
            Ingredient inputIng = inputMap.get(inputId);
            if (!Boolean.TRUE.equals(inputIng.getIsActive())) {
                throw new BusinessRuleException("INACTIVE_INGREDIENT",
                        "Không thể dùng nguyên liệu đã ngưng sử dụng trong công thức: " + inputIng.getName());
            }
            if (inputIng.getIngredientType() == IngredientType.PREPARATION) {
                nestedPrepIds.add(inputId);
            }
        }

        if (!nestedPrepIds.isEmpty()) {
            ensureNoCycle(preparationId, nestedPrepIds);
        }

        preparationRecipeItemRepository.deleteByPreparationId(preparationId);
        preparationRecipeItemRepository.flush();

        List<PreparationRecipeItem> newItems = reqItems.stream()
                .map(itemReq -> PreparationRecipeItem.builder()
                        .preparation(preparation)
                        .inputIngredient(inputMap.get(itemReq.getInputIngredientId()))
                        .quantityRequired(itemReq.getQuantityRequired())
                        .build())
                .toList();

        List<PreparationRecipeItem> saved = preparationRecipeItemRepository.saveAll(newItems);
        log.info("Updated preparation recipe for preparationId={} with {} items", preparationId, saved.size());
        return toResponse(preparation, saved);
    }

    private Ingredient requirePreparation(Long preparationId) {
        Ingredient ingredient = ingredientRepository.findById(preparationId)
                .orElseThrow(() -> new ResourceNotFoundException("INGREDIENT_NOT_FOUND",
                        "Ingredient not found with id: " + preparationId));
        if (ingredient.getIngredientType() != IngredientType.PREPARATION) {
            throw new BusinessRuleException("NOT_A_PREPARATION",
                    "Nguyên liệu '" + ingredient.getName() + "' không phải bán thành phẩm (PREPARATION)");
        }
        return ingredient;
    }

    private void ensureNoCycle(Long preparationId, List<Long> newPrepInputIds) {
        Map<Long, Set<Long>> graph = new HashMap<>();
        for (Object[] edge : preparationRecipeItemRepository.findAllPreparationEdges()) {
            Long fromId = (Long) edge[0];
            Long toId = (Long) edge[1];
            if (!fromId.equals(preparationId)) {
                graph.computeIfAbsent(fromId, k -> new HashSet<>()).add(toId);
            }
        }
        graph.put(preparationId, new HashSet<>(newPrepInputIds));

        Set<Long> visited = new HashSet<>();
        Deque<Long> stack = new ArrayDeque<>(newPrepInputIds);
        while (!stack.isEmpty()) {
            Long current = stack.pop();
            if (current.equals(preparationId)) {
                throw new BusinessRuleException("CYCLIC_PREPARATION_RECIPE",
                        "Công thức bán thành phẩm không được tham chiếu vòng lặp");
            }
            if (visited.add(current)) {
                Set<Long> nextIds = graph.get(current);
                if (nextIds != null) {
                    stack.addAll(nextIds);
                }
            }
        }
    }

    private PreparationRecipeResponse toResponse(Ingredient preparation, List<PreparationRecipeItem> items) {
        List<PreparationRecipeResponse.PreparationRecipeItemDto> itemDtos = items.stream()
                .map(item -> {
                    Ingredient input = item.getInputIngredient();
                    return PreparationRecipeResponse.PreparationRecipeItemDto.builder()
                            .id(item.getId())
                            .inputIngredientId(input.getId())
                            .inputIngredientName(input.getName())
                            .inputIngredientUnit(input.getUnit())
                            .inputIngredientType(input.getIngredientType())
                            .quantityRequired(item.getQuantityRequired())
                            .build();
                })
                .toList();

        return PreparationRecipeResponse.builder()
                .preparationId(preparation.getId())
                .preparationName(preparation.getName())
                .unit(preparation.getUnit())
                .expectedYield(preparation.getExpectedYield())
                .items(itemDtos)
                .build();
    }
}
