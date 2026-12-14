package com.roms.service.impl;

import com.roms.dto.request.CreateIngredientRequest;
import com.roms.dto.request.UpdateIngredientRequest;
import com.roms.dto.response.IngredientResponse;
import com.roms.entity.Ingredient;
import com.roms.enums.IngredientType;
import com.roms.enums.MenuItemStatus;
import com.roms.enums.UserRole;
import com.roms.exception.BusinessRuleException;
import com.roms.exception.ForbiddenException;
import com.roms.exception.ResourceNotFoundException;
import com.roms.mapper.IngredientMapper;
import com.roms.repository.IngredientRepository;
import com.roms.repository.RecipeItemRepository;
import com.roms.security.SecurityUtils;
import com.roms.service.IngredientService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class IngredientServiceImpl implements IngredientService {

    private final IngredientRepository ingredientRepository;
    private final RecipeItemRepository recipeItemRepository;
    private final IngredientMapper ingredientMapper;

    @Override
    @Transactional(readOnly = true)
    public Page<IngredientResponse> getIngredients(Boolean isActive, Pageable pageable) {
        return getIngredients(isActive, null, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<IngredientResponse> getIngredients(Boolean isActive, IngredientType ingredientType, Pageable pageable) {
        return getIngredients(isActive, ingredientType, null, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<IngredientResponse> getIngredients(Boolean isActive, IngredientType ingredientType, String search,
            Pageable pageable) {
        boolean hasSearch = search != null && !search.trim().isEmpty();
        String searchPattern = hasSearch ? "%" + search.trim().toLowerCase() + "%" : "";
        return ingredientRepository.searchIngredients(isActive, ingredientType, hasSearch, searchPattern, pageable)
                .map(ingredientMapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public IngredientResponse getIngredientById(Long id) {
        Ingredient ingredient = ingredientRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("INGREDIENT_NOT_FOUND",
                        "Ingredient not found with id: " + id));
        return ingredientMapper.toResponse(ingredient);
    }

    @Override
    @Transactional
    public IngredientResponse createIngredient(CreateIngredientRequest request) {
        IngredientType type = request.getIngredientType() != null
                ? request.getIngredientType()
                : IngredientType.RAW;
        validatePreparationWritePermission(type);
        validateExpectedYield(type, request.getExpectedYield());

        String trimmedName = request.getName().trim();
        if (ingredientRepository.existsByNameIgnoreCase(trimmedName)) {
            throw new BusinessRuleException("DUPLICATE_INGREDIENT_NAME",
                    "Ingredient with name '" + trimmedName + "' already exists");
        }

        Ingredient ingredient = ingredientMapper.toEntity(request);
        try {
            Ingredient saved = ingredientRepository.saveAndFlush(ingredient);
            log.info("Created ingredient id={}, name={}, type={}", saved.getId(), saved.getName(),
                    saved.getIngredientType());
            return ingredientMapper.toResponse(saved);
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessRuleException("DUPLICATE_INGREDIENT_NAME",
                    "Ingredient with name '" + trimmedName + "' already exists");
        }
    }

    @Override
    @Transactional
    public List<IngredientResponse> importIngredients(List<CreateIngredientRequest> requests) {
        var names = new HashSet<String>();
        for (var request : requests) {
            if (request.getIngredientType() == IngredientType.PREPARATION || request.getExpectedYield() != null) {
                throw new BusinessRuleException("PREPARATION_EXCEL_IMPORT_NOT_SUPPORTED",
                        "Không hỗ trợ nhập bán thành phẩm qua Excel, vui lòng tạo kèm công thức trên giao diện");
            }
            String name = request.getName().trim();
            if (!names.add(name.toLowerCase(Locale.ROOT))) {
                throw new BusinessRuleException("DUPLICATE_INGREDIENT_NAME",
                        "Tên nguyên liệu bị trùng trong danh sách: " + name);
            }
            var minimumStock = request.getMinimumStock();
            if (minimumStock != null && (minimumStock.signum() < 0
                    || minimumStock.compareTo(new BigDecimal("999999999.999")) > 0
                    || Math.max(0, minimumStock.stripTrailingZeros().scale()) > 3)) {
                throw new BusinessRuleException("INVALID_MINIMUM_STOCK",
                        "Mức tồn tối thiểu của " + name + " phải từ 0 đến 999999999.999, tối đa 3 chữ số thập phân.");
            }
        }
        var existingNames = ingredientRepository.findExistingNamesIgnoreCase(names);
        if (!existingNames.isEmpty()) {
            throw new BusinessRuleException("DUPLICATE_INGREDIENT_NAME",
                    "Nguyên liệu đã tồn tại (kể cả đã ngưng sử dụng): " + String.join(", ", existingNames)
                            + ". Vui lòng bỏ chọn các dòng này rồi xác nhận lại.");
        }
        var ingredients = requests.stream().map(ingredientMapper::toEntity).toList();
        try {
            var saved = ingredientRepository.saveAllAndFlush(ingredients);
            log.info("Imported {} ingredients", saved.size());
            return saved.stream().map(ingredientMapper::toResponse).toList();
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessRuleException("DUPLICATE_INGREDIENT_NAME",
                    "Nguyên liệu đã tồn tại trong hệ thống, vui lòng kiểm tra lại.");
        }
    }

    @Override
    @Transactional
    public IngredientResponse updateIngredient(Long id, UpdateIngredientRequest request) {
        Ingredient ingredient = ingredientRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("INGREDIENT_NOT_FOUND",
                        "Ingredient not found with id: " + id));

        IngredientType type = ingredient.getIngredientType() != null
                ? ingredient.getIngredientType()
                : IngredientType.RAW;
        validatePreparationWritePermission(type);
        validateExpectedYield(type, request.getExpectedYield());

        String trimmedName = request.getName().trim();
        if (ingredientRepository.existsByNameIgnoreCaseAndIdNot(trimmedName, id)) {
            throw new BusinessRuleException("DUPLICATE_INGREDIENT_NAME",
                    "Ingredient with name '" + trimmedName + "' already exists");
        }

        ingredient.setName(trimmedName);
        ingredient.setUnit(request.getUnit().trim());
        ingredient.setMinimumStock(request.getMinimumStock());
        if (type == IngredientType.PREPARATION) {
            ingredient.setExpectedYield(request.getExpectedYield());
        }

        try {
            Ingredient updated = ingredientRepository.saveAndFlush(ingredient);
            log.info("Updated ingredient id={}", updated.getId());
            return ingredientMapper.toResponse(updated);
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessRuleException("DUPLICATE_INGREDIENT_NAME",
                    "Ingredient with name '" + trimmedName + "' already exists");
        }
    }

    private void validatePreparationWritePermission(IngredientType type) {
        if (type == IngredientType.PREPARATION) {
            SecurityUtils.getCurrentUserRole().ifPresent(role -> {
                if (role != UserRole.OWNER) {
                    throw new ForbiddenException("Chỉ OWNER mới được quản lý danh mục bán thành phẩm (Preparation)");
                }
            });
        }
    }

    private void validateExpectedYield(IngredientType type, BigDecimal expectedYield) {
        if (type == IngredientType.PREPARATION) {
            if (expectedYield == null || expectedYield.compareTo(BigDecimal.ZERO) <= 0) {
                throw new BusinessRuleException("INVALID_EXPECTED_YIELD",
                        "Bán thành phẩm (Preparation) phải có sản lượng dự kiến > 0");
            }
        } else if (expectedYield != null) {
            throw new BusinessRuleException("INVALID_EXPECTED_YIELD",
                    "Nguyên liệu thô (RAW) không sử dụng sản lượng dự kiến");
        }
    }

    @Override
    @Transactional
    public IngredientResponse deactivateIngredient(Long id) {
        Ingredient ingredient = ingredientRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("INGREDIENT_NOT_FOUND",
                        "Ingredient not found with id: " + id));

        if (!Boolean.TRUE.equals(ingredient.getIsActive())) {
            return ingredientMapper.toResponse(ingredient);
        }

        // Rule: Do not allow deactivating if used in recipes of non-DISCONTINUED menu
        // items
        boolean inUseInActiveMenuItems = recipeItemRepository.existsByIngredientIdAndMenuItemStatusNot(
                id, MenuItemStatus.DISCONTINUED);
        if (inUseInActiveMenuItems) {
            throw new BusinessRuleException("INGREDIENT_IN_USE",
                    "Cannot deactivate ingredient because it is used in recipes of active menu items");
        }

        ingredient.setIsActive(false);
        Ingredient saved = ingredientRepository.save(ingredient);
        log.info("Deactivated ingredient id={}", saved.getId());
        return ingredientMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public IngredientResponse activateIngredient(Long id) {
        Ingredient ingredient = ingredientRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("INGREDIENT_NOT_FOUND",
                        "Ingredient not found with id: " + id));

        if (Boolean.TRUE.equals(ingredient.getIsActive())) {
            return ingredientMapper.toResponse(ingredient);
        }

        ingredient.setIsActive(true);
        Ingredient saved = ingredientRepository.save(ingredient);
        log.info("Activated ingredient id={}", saved.getId());
        return ingredientMapper.toResponse(saved);
    }
}
