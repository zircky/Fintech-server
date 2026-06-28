package com.zircky.fintechserver.service;

import com.zircky.fintechserver.api.ApiModels.CategoryResponse;
import com.zircky.fintechserver.api.ApiModels.SettingsResponse;
import com.zircky.fintechserver.api.ApiModels.WalletResponse;
import com.zircky.fintechserver.entity.CategoryEntity;
import com.zircky.fintechserver.entity.SettingsEntity;
import com.zircky.fintechserver.entity.WalletEntity;
import com.zircky.fintechserver.error.ApiException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.ZoneId;
import java.util.UUID;
import org.springframework.http.HttpStatus;

final class ServiceSupport {
  static final String RUB = "RUB";

  private ServiceSupport() {
  }

  static BigDecimal money(BigDecimal value) {
    if (value == null) throw badRequest("Money value is required");
    try {
      return value.setScale(2, RoundingMode.UNNECESSARY);
    } catch (ArithmeticException exception) {
      throw badRequest("Money values support at most two decimal places");
    }
  }

  static String clean(String value) {
    String result = value == null ? "" : value.trim();
    if (result.isEmpty()) throw badRequest("Name must not be blank");
    return result;
  }

  static String cleanNullable(String value) {
    if (value == null) return null;
    String result = value.trim();
    return result.isEmpty() ? null : result;
  }

  static ZoneId zone(String value) {
    try {
      return ZoneId.of(value);
    } catch (Exception exception) {
      throw badRequest("Unknown time zone: " + value);
    }
  }

  static WalletResponse walletResponse(WalletEntity value) {
    return new WalletResponse(value.id(), value.name(), value.type(), value.initialBalance(),
        value.currentBalance(), value.currency(), value.archived(), value.createdAt(), value.updatedAt());
  }

  static CategoryResponse categoryResponse(CategoryEntity value) {
    return new CategoryResponse(value.id(), value.name(), value.type(), value.color(),
        value.archived(), value.createdAt(), value.updatedAt());
  }

  static SettingsResponse settingsResponse(SettingsEntity value) {
    return new SettingsResponse(value.currency(), value.theme(), value.timeZone(), value.updatedAt());
  }

  static ApiException badRequest(String message) {
    return new ApiException(HttpStatus.BAD_REQUEST, message);
  }

  static ApiException conflict(String message) {
    return new ApiException(HttpStatus.CONFLICT, message);
  }

  static ApiException notFound(String entity, UUID id) {
    return new ApiException(HttpStatus.NOT_FOUND, entity + " " + id + " was not found");
  }
}
