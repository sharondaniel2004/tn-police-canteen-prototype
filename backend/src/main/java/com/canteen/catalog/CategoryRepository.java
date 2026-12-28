package com.canteen.catalog;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Long> {
    List<Category> findByActiveTrueOrderBySortOrderAscNameEnAsc();
    List<Category> findAllByOrderBySortOrderAscNameEnAsc();
    Optional<Category> findByNameEnIgnoreCase(String nameEn);
}
