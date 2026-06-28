package com.zircky.fintechserver.service;

import static com.zircky.fintechserver.service.ServiceSupport.*;

import com.zircky.fintechserver.api.ApiModels.WalletRequest;
import com.zircky.fintechserver.api.ApiModels.WalletResponse;
import com.zircky.fintechserver.entity.WalletEntity;
import com.zircky.fintechserver.repository.WalletRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class WalletService {
  private final WalletRepository repository;
  private final Clock clock;

  @Autowired
  public WalletService(WalletRepository repository) {
    this(repository, Clock.systemUTC());
  }

  WalletService(WalletRepository repository, Clock clock) {
    this.repository = repository;
    this.clock = clock;
  }

  public List<WalletResponse> wallets(boolean includeArchived) {
    var wallets = includeArchived
        ? repository.findAllByOrderByArchivedAscNameAsc()
        : repository.findAllByArchivedFalseOrderByArchivedAscNameAsc();
    return wallets.stream().map(ServiceSupport::walletResponse).toList();
  }

  @Transactional
  public WalletResponse createWallet(WalletRequest request) {
    Instant now = clock.instant();
    BigDecimal initial = money(request.initialBalance());
    WalletEntity wallet = new WalletEntity(
        UUID.randomUUID(), clean(request.name()), request.type(), initial,
        initial, RUB, false, now, now);
    return walletResponse(repository.saveAndFlush(wallet));
  }

  @Transactional
  public WalletResponse updateWallet(UUID id, WalletRequest request) {
    WalletEntity wallet = requireWallet(id);
    wallet.updateDetails(
        clean(request.name()), request.type(), money(request.initialBalance()), clock.instant());
    return walletResponse(wallet);
  }

  @Transactional
  public WalletResponse setWalletArchived(UUID id, boolean archived) {
    WalletEntity wallet = requireWallet(id);
    wallet.setArchived(archived, clock.instant());
    return walletResponse(wallet);
  }

  @Transactional
  public void deleteWallet(UUID id) {
    requireWallet(id);
    if (repository.isUsed(id)) {
      setWalletArchived(id, true);
    } else {
      repository.deleteById(id);
    }
  }

  WalletEntity requireWallet(UUID id) {
    return repository.findById(id).orElseThrow(() -> notFound("Wallet", id));
  }
}
