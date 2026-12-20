package com.roms.repository;

import com.roms.entity.MenuItem;
import com.roms.enums.MenuItemStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Repository truy xuất dữ liệu món ăn trong thực đơn (menu_items).
 */
@Repository
public interface MenuItemRepository extends JpaRepository<MenuItem, Long> {

    boolean existsByCategoryId(Long categoryId);

    boolean existsByCategoryIdAndIsDeletedFalse(Long categoryId);

    @EntityGraph(attributePaths = {"category", "taxCategory", "station"})
    @Query("select m from MenuItem m where m.isDeleted = false and m.category.isDeleted = false "
            + "and (:categoryId is null or m.category.id = :categoryId) "
            + "and m.status in :statuses "
            + "and (:search is null or lower(m.name) like lower(concat('%', cast(:search as string), '%'))) "
            + "and (:onlyActiveCategories = false or m.category.isActive = true) "
            + "and (:requireBom = false or exists (select 1 from RecipeItem r where r.menuItem = m))")
    Page<MenuItem> findCatalog(@Param("categoryId") Long categoryId,
                             @Param("statuses") Collection<MenuItemStatus> statuses,
                             @Param("search") String search,
                             @Param("onlyActiveCategories") boolean onlyActiveCategories,
                             @Param("requireBom") boolean requireBom,
                             Pageable pageable);

    default Page<MenuItem> findCatalog(Long categoryId,
                                     Collection<MenuItemStatus> statuses,
                                     boolean onlyActiveCategories,
                                     boolean requireBom,
                                     Pageable pageable) {
        return findCatalog(categoryId, statuses, null, onlyActiveCategories, requireBom, pageable);
    }

    @EntityGraph(attributePaths = {"category", "taxCategory", "station"})
    @Query("select m from MenuItem m where m.id = :id and m.isDeleted = false and m.category.isDeleted = false")
    Optional<MenuItem> findCatalogById(@Param("id") Long id);

    @EntityGraph(attributePaths = {"category", "taxCategory", "station"})
    @Query("select m from MenuItem m where m.id in :ids and m.isDeleted = false")
    List<MenuItem> findAllByIdInAndIsDeletedFalseWithStation(@Param("ids") Collection<Long> ids);

    @Query("SELECT m FROM MenuItem m JOIN FETCH m.category c LEFT JOIN FETCH m.station s " +
           "WHERE m.isDeleted = false AND c.isDeleted = false " +
           "ORDER BY c.displayOrder ASC, c.id ASC, m.id ASC")
    List<MenuItem> findAllForStationAssignment();

    Optional<MenuItem> findByName(String name);

    List<MenuItem> findAllByIsDeletedFalse();

    Optional<MenuItem> findByNameAndIsDeletedFalse(String name);

    /**
     * Tìm danh sách món ăn theo trạng thái kinh doanh.
     *
     * @param status Trạng thái món (AVAILABLE, TEMPORARILY_UNAVAILABLE, DISCONTINUED)
     * @return Danh sách món ăn
     */
    List<MenuItem> findByStatus(MenuItemStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from MenuItem m where m.id = :id and m.isDeleted = false")
    Optional<MenuItem> findByIdForUpdate(@Param("id") Long id);

    Optional<MenuItem> findByIdAndIsDeletedFalse(Long id);

    /**
     * Lấy danh sách món ăn loại trừ trạng thái chỉ định (thường dùng để loại DISCONTINUED),
     * đồng thời eager fetch Category để tránh lỗi N+1 query.
     *
     * @param status Trạng thái cần loại trừ
     * @return Danh sách món ăn kèm Category
     */
    @Query("SELECT m FROM MenuItem m JOIN FETCH m.category WHERE m.isDeleted = false AND m.category.isDeleted = false AND m.status != :status")
    List<MenuItem> findByStatusNotWithCategory(@Param("status") MenuItemStatus status);

    /**
     * Tìm các món ăn theo danh sách ID kèm Category.
     *
     * @param ids Tập hợp ID món ăn
     * @return Danh sách món ăn kèm Category
     */
    @Query("SELECT m FROM MenuItem m JOIN FETCH m.category WHERE m.id IN :ids")
    List<MenuItem> findByIdInWithCategory(@Param("ids") Collection<Long> ids);

    /**
     * Tìm các món ăn nổi bật (isFeatured = true) và đang mở bán (AVAILABLE) để dùng khi gợi ý mặc định.
     *
     * @return Danh sách món ăn nổi bật kèm Category
     */
    @Query("SELECT m FROM MenuItem m JOIN FETCH m.category WHERE m.isDeleted = false AND m.category.isDeleted = false AND m.isFeatured = true AND m.status = 'AVAILABLE'")
    List<MenuItem> findFeaturedAvailableWithCategory();

    /**
     * Truy xuất toàn bộ danh mục món ăn kèm danh mục và phân loại thuế để xuất Excel, tránh N+1.
     */
    @Query("SELECT m FROM MenuItem m LEFT JOIN FETCH m.category LEFT JOIN FETCH m.taxCategory WHERE m.isDeleted = false ORDER BY m.id ASC")
    List<MenuItem> findAllWithCategoryAndTaxCategory();
}
