package com.zircky.fintechserver.service;

import static com.zircky.fintechserver.service.ServiceSupport.*;

import com.zircky.fintechserver.api.ApiModels.SettingsRequest;
import com.zircky.fintechserver.api.ApiModels.SettingsResponse;
import com.zircky.fintechserver.entity.SettingsEntity;
import com.zircky.fintechserver.repository.SettingsRepository;
import com.zircky.fintechserver.repository.TransactionRepository;
import com.zircky.fintechserver.repository.WalletRepository;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SettingsService {
  private final SettingsRepository settingsRepository;
  private final WalletRepository walletRepository;
  private final TransactionRepository transactionRepository;
  private final Clock clock;

  @Autowired
  public SettingsService(
      SettingsRepository settingsRepository,
      WalletRepository walletRepository,
      TransactionRepository transactionRepository) {
    this(settingsRepository, walletRepository, transactionRepository, Clock.systemUTC());
  }

  SettingsService(
      SettingsRepository settingsRepository,
      WalletRepository walletRepository,
      TransactionRepository transactionRepository,
      Clock clock) {
    this.settingsRepository = settingsRepository;
    this.walletRepository = walletRepository;
    this.transactionRepository = transactionRepository;
    this.clock = clock;
  }

  public SettingsResponse settings() {
    return settingsResponse(settingsRepository.get());
  }

  @Transactional
  public SettingsResponse updateSettings(SettingsRequest request) {
    SettingsEntity current = settingsRepository.get();
    String currency = request.currency() == null
        ? current.currency() : request.currency().toUpperCase();
    if (!RUB.equals(currency)) throw badRequest("Only RUB is supported");
    if (!currency.equals(current.currency())
        && (walletRepository.count() > 0 || transactionRepository.countBy() > 0)) {
      throw conflict("Currency cannot be changed while financial data exists");
    }
    current.update(
        currency, request.theme(), zone(request.timeZone()).getId(), clock.instant());
    return settingsResponse(current);
  }
}
