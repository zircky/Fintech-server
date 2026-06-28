package com.zircky.fintechserver.controller;

import com.zircky.fintechserver.api.ApiModels.CategoryRequest;
import com.zircky.fintechserver.api.ApiModels.CategoryResponse;
import com.zircky.fintechserver.api.ApiModels.CategoryType;
import com.zircky.fintechserver.service.CategoryService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/categories")
public class CategoryController {
  private final CategoryService service;

  public CategoryController(CategoryService service) {
    this.service = service;
  }


  @GetMapping
  List<CategoryResponse> list(
      @RequestParam(defaultValue = "false") boolean includeArchived,
      @RequestParam(required = false) CategoryType type) {
    return service.categories(includeArchived, type);
  }

  @PostMapping
  ResponseEntity<CategoryResponse> create(@Valid @RequestBody CategoryRequest request) {
    CategoryResponse response = service.createCategory(request);
    return ResponseEntity.created(URI.create("/api/v1/categories/" + response.id())).body(response);
  }

  @PutMapping("/{id}")
  CategoryResponse update(@PathVariable UUID id, @Valid @RequestBody CategoryRequest request) {
    return service.updateCategory(id, request);
  }

  @PatchMapping("/{id}/archive")
  CategoryResponse archive(@PathVariable UUID id) {
    return service.setCategoryArchived(id, true);
  }

  @PatchMapping("/{id}/restore")
  CategoryResponse restore(@PathVariable UUID id) {
    return service.setCategoryArchived(id, false);
  }

  @DeleteMapping("/{id}")
  ResponseEntity<Void> delete(@PathVariable UUID id) {
    service.deleteCategory(id);
    return ResponseEntity.noContent().build();
  }
}
