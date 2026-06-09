package com.zircky.fintechserver.service;

import static com.zircky.fintechserver.api.ApiModels.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.zircky.fintechserver.domain.Records.Category;
import com.zircky.fintechserver.domain.Records.Transaction;
import com.zircky.fintechserver.domain.Records.Wallet;
import com.zircky.fintechserver.repository.FinanceRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class FinanceServiceTest {
  private static final Instant NOW = Instant.parse("2026-06-08T12:00:00Z");
  private static final UUID CASH_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
  private static final UUID CARD_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
  private static final UUID EXPENSE_CATEGORY_ID =
      UUID.fromString("00000000-0000-0000-0000-000000000003");
  private static final UUID INCOME_CATEGORY_ID =
      UUID.fromString("00000000-0000-0000-0000-000000000004");

  @Mock
  private FinanceRepository repository;
  private FinanceService service;
  private Wallet cash;
  private Wallet card;

  @BeforeEach
  void setUp() {
    service = new FinanceService(repository, Clock.fixed(NOW, ZoneOffset.UTC));
    cash = wallet(CASH_ID, "Cash", WalletType.CASH, "100.00");
    card = wallet(CARD_ID, "Card", WalletType.CARD, "500.00");
    when(repository.wallet(CASH_ID)).thenReturn(Optional.of(cash));
    when(repository.wallet(CARD_ID)).thenReturn(Optional.of(card));
    when(repository.lockWallet(CASH_ID)).thenReturn(cash);
    when(repository.lockWallet(CARD_ID)).thenReturn(card);
    when(repository.category(EXPENSE_CATEGORY_ID)).thenReturn(Optional.of(
        category(EXPENSE_CATEGORY_ID, CategoryType.EXPENSE)));
    when(repository.category(INCOME_CATEGORY_ID)).thenReturn(Optional.of(
        category(INCOME_CATEGORY_ID, CategoryType.INCOME)));
  }

  @Test
  void incomeIncreasesTargetWallet() {
    service.createTransaction(request(TransactionType.INCOME, "75.00", INCOME_CATEGORY_ID,
        null, CASH_ID, PaymentMethod.CASH));

    verifyBalance(CASH_ID, "175.00");
  }

  @Test
  void expenseDecreasesSourceWalletAndAllowsNegativeBalance() {
    service.createTransaction(request(TransactionType.EXPENSE, "125.00", EXPENSE_CATEGORY_ID,
        CASH_ID, null, PaymentMethod.CASH));

    verifyBalance(CASH_ID, "-25.00");
  }

  @Test
  void transferMovesMoneyWithoutChangingCombinedBalance() {
    service.createTransaction(request(TransactionType.TRANSFER, "40.00", null,
        CASH_ID, CARD_ID, null));

    ArgumentCaptor<BigDecimal> balance = ArgumentCaptor.forClass(BigDecimal.class);
    ArgumentCaptor<UUID> walletId = ArgumentCaptor.forClass(UUID.class);
    verify(repository, org.mockito.Mockito.times(2))
        .updateBalance(walletId.capture(), balance.capture(), any());
    assertThat(zip(walletId, balance)).containsEntry(CASH_ID, new BigDecimal("60.00"))
        .containsEntry(CARD_ID, new BigDecimal("540.00"));
  }

  @Test
  void updateRevertsOldExpenseBeforeApplyingNewIncome() {
    UUID transactionId = UUID.randomUUID();
    Transaction old = new Transaction(transactionId, TransactionType.EXPENSE,
        new BigDecimal("20.00"), EXPENSE_CATEGORY_ID, CASH_ID, null, PaymentMethod.CASH,
        null, NOW.minusSeconds(60), NOW.minusSeconds(60), NOW.minusSeconds(60));
    when(repository.transaction(transactionId)).thenReturn(Optional.of(old));

    service.updateTransaction(transactionId, request(TransactionType.INCOME, "30.00",
        INCOME_CATEGORY_ID, null, CARD_ID, PaymentMethod.CARD));

    ArgumentCaptor<BigDecimal> balance = ArgumentCaptor.forClass(BigDecimal.class);
    ArgumentCaptor<UUID> walletId = ArgumentCaptor.forClass(UUID.class);
    verify(repository, org.mockito.Mockito.times(2))
        .updateBalance(walletId.capture(), balance.capture(), any());
    assertThat(zip(walletId, balance)).containsEntry(CASH_ID, new BigDecimal("120.00"))
        .containsEntry(CARD_ID, new BigDecimal("530.00"));
  }

  @Test
  void deleteRevertsTransactionImpact() {
    UUID transactionId = UUID.randomUUID();
    Transaction old = new Transaction(transactionId, TransactionType.INCOME,
        new BigDecimal("45.00"), INCOME_CATEGORY_ID, null, CASH_ID, PaymentMethod.CASH,
        null, NOW.minusSeconds(60), NOW.minusSeconds(60), NOW.minusSeconds(60));
    when(repository.transaction(transactionId)).thenReturn(Optional.of(old));

    service.deleteTransaction(transactionId);

    verifyBalance(CASH_ID, "55.00");
    verify(repository).deleteTransaction(transactionId);
  }

  private void verifyBalance(UUID id, String expected) {
    verify(repository).updateBalance(
        org.mockito.ArgumentMatchers.eq(id),
        org.mockito.ArgumentMatchers.eq(new BigDecimal(expected)),
        any());
  }

  private java.util.Map<UUID, BigDecimal> zip(
      ArgumentCaptor<UUID> ids, ArgumentCaptor<BigDecimal> balances) {
    java.util.Map<UUID, BigDecimal> result = new java.util.HashMap<>();
    for (int index = 0; index < ids.getAllValues().size(); index++) {
      result.put(ids.getAllValues().get(index), balances.getAllValues().get(index));
    }
    return result;
  }

  private TransactionRequest request(
      TransactionType type, String amount, UUID category, UUID source, UUID target,
      PaymentMethod paymentMethod) {
    return new TransactionRequest(type, new BigDecimal(amount), category, source, target,
        paymentMethod, null, NOW);
  }

  private Wallet wallet(UUID id, String name, WalletType type, String balance) {
    return new Wallet(id, name, type, BigDecimal.ZERO.setScale(2), new BigDecimal(balance),
        "RUB", false, NOW, NOW);
  }

  private Category category(UUID id, CategoryType type) {
    return new Category(id, type.name(), type, "#112233", false, NOW, NOW);
  }
}
