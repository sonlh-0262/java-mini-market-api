package com.minimarket.service;

import com.minimarket.dto.CategoryResponse;
import com.minimarket.dto.CategoryView;
import com.minimarket.repository.CategoryRepository;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> findAll() {
        return categoryRepository.findAll(Sort.by("name")).stream()
                .map(c -> new CategoryResponse(c.getId(), c.getName()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CategoryView> listWithProductCount() {
        return categoryRepository.findAll().stream()
                .map(c -> new CategoryView(c.getName(), c.getProducts().size()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CategoryView> listWithProductCountJoinFetch() {
        return categoryRepository.findAllWithProducts().stream()
                .map(c -> new CategoryView(c.getName(), c.getProducts().size()))
                .toList();
    }
}
