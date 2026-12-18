package com.coursehub.courses.controller;

import com.coursehub.courses.dto.CategoryResponse;
import com.coursehub.courses.service.CategoryService;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/courses/categories")
@Tag(name = "Courses - Categories", description = "Danh mục khóa học công khai")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public List<CategoryResponse> listCategories() {
        return categoryService.listAll();
    }
}