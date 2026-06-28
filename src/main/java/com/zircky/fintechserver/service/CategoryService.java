package com.zircky.fintechserver.service;

import static com.zircky.fintechserver.service.ServiceSupport.*;

import com.zircky.fintechserver.api.ApiModels.CategoryRequest;
import com.zircky.fintechserver.api.ApiModels.CategoryResponse;
import com.zircky.fintechserver.api.ApiModels.CategoryType;
import com.zircky.fintechserver.entity.CategoryEntity;
import com.zircky.fintechserver.repository.CategoryRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CategoryService {
  private final CategoryRepository repository;
  private final Clock clock;

  @Autowired
  public CategoryService(CategoryRepository repository) {
    this(repository, Clock.systemUTC());
  }

  CategoryService(CategoryRepository repository, Clock clock) {
    this.repository = repository;
    this.clock = clock;
  }

  public List<CategoryResponse> categories(boolean includeArchived, CategoryType type) {
    List<CategoryEntity> categories;
    if (type == null) {
      categories = includeArchived
          ? repository.findAllByOrderByTypeAscNameAsc()
          : repository.findAllByArchivedFalseOrderByTypeAscNameAsc();
    } else {
      categories = includeArchived
          ? repository.findAllByTypeOrderByNameAsc(type)
          : repository.findAllByTypeAndArchivedFalseOrderByNameAsc(type);
    }
    return categories.stream().map(ServiceSupport::categoryResponse).toList();
  }

  @Transactional
  public CategoryResponse createCategory(CategoryRequest request) {
    Instant now = clock.instant();
    CategoryEntity category = new CategoryEntity(
        UUID.randomUUID(), clean(request.name()), request.type(),
        request.color().toUpperCase(), false, now, now);
    return categoryResponse(repository.saveAndFlush(category));
  }

  @Transactional
  public CategoryResponse updateCategory(UUID id, CategoryRequest request) {
    CategoryEntity current = requireCategory(id);
    if (repository.isUsed(id) && current.type() != request.type()) {
      throw conflict("The type of a category used by transactions cannot be changed");
    }
    current.update(clean(request.name()), request.type(), request.color().toUpperCase(),
        current.archived(), clock.instant());
    return categoryResponse(current);
  }

  @Transactional
  public CategoryResponse setCategoryArchived(UUID id, boolean archived) {
    CategoryEntity current = requireCategory(id);
    current.update(current.name(), current.type(), current.color(), archived, clock.instant());
    return categoryResponse(current);
  }

  @Transactional
  public void deleteCategory(UUID id) {
    requireCategory(id);
    if (repository.isUsed(id)) {
      setCategoryArchived(id, true);
    } else {
      repository.deleteById(id);
    }
  }

  CategoryEntity requireCategory(UUID id) {
    return repository.findById(id).orElseThrow(() -> notFound("Category", id));
  }
}
