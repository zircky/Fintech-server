package com.zircky.fintechserver.service;

import static com.zircky.fintechserver.api.ApiModels.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.zircky.fintechserver.entity.CategoryEntity;
import com.zircky.fintechserver.entity.TransactionEntity;
import com.zircky.fintechserver.entity.WalletEntity;
import com.zircky.fintechserver.repository.CategoryRepository;
import com.zircky.fintechserver.repository.AtomicTransactionResult;
import com.zircky.fintechserver.repository.TransactionRepository;
import com.zircky.fintechserver.repository.WalletRepository;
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
class TransactionServiceTest {
  private static final Instant NOW = Instant.parse("2026-06-08T12:00:00Z");
  private static final UUID CASH_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
  private static final UUID CARD_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
  private static final UUID EXPENSE_CATEGORY_ID =
      UUID.fromString("00000000-0000-0000-0000-000000000003");
  private static final UUID INCOME_CATEGORY_ID =
      UUID.fromString("00000000-0000-0000-0000-000000000004");

  @Mock
  private TransactionRepository transactionRepository;
  @Mock
  private WalletRepository walletRepository;
  @Mock
  private CategoryRepository categoryRepository;
  private TransactionService service;
  private WalletEntity cash;
  private WalletEntity card;

  @BeforeEach
  void setUp() {
    service = new TransactionService(
        transactionRepository, walletRepository, categoryRepository,
        Clock.fixed(NOW, ZoneOffset.UTC));
    cash = wallet(CASH_ID, "Cash", WalletType.CASH, "100.00");
    card = wallet(CARD_ID, "Card", WalletType.CARD, "500.00");
    when(walletRepository.findById(CASH_ID)).thenReturn(Optional.of(cash));
    when(walletRepository.findById(CARD_ID)).thenReturn(Optional.of(card));
    when(walletRepository.findLockedById(CASH_ID)).thenReturn(Optional.of(cash));
    when(walletRepository.findLockedById(CARD_ID)).thenReturn(Optional.of(card));
    when(categoryRepository.findById(EXPENSE_CATEGORY_ID)).thenReturn(Optional.of(
        category(EXPENSE_CATEGORY_ID, CategoryType.EXPENSE)));
    when(categoryRepository.findById(INCOME_CATEGORY_ID)).thenReturn(Optional.of(
        category(INCOME_CATEGORY_ID, CategoryType.INCOME)));
    when(transactionRepository.createAtomic(any())).thenAnswer(invocation -> {
      TransactionEntity transaction = invocation.getArgument(0);
      CategoryEntity transactionCategory = transaction.categoryId() == null ? null
          : transaction.categoryId().equals(INCOME_CATEGORY_ID)
              ? category(INCOME_CATEGORY_ID, CategoryType.INCOME)
              : category(EXPENSE_CATEGORY_ID, CategoryType.EXPENSE);
      WalletEntity source = transaction.sourceWalletId() == null ? null
          : transaction.sourceWalletId().equals(CASH_ID) ? cash : card;
      WalletEntity target = transaction.targetWalletId() == null ? null
          : transaction.targetWalletId().equals(CASH_ID) ? cash : card;
      return new AtomicTransactionResult(transaction, transactionCategory, source, target);
    });
  }

  @Test
  void incomeIsPassedToAtomicCreation() {
    service.createTransaction(request(TransactionType.INCOME, "75.00", INCOME_CATEGORY_ID,
        null, CASH_ID, PaymentMethod.CASH));

    TransactionEntity transaction = captureAtomicTransaction();
    assertThat(transaction.type()).isEqualTo(TransactionType.INCOME);
    assertThat(transaction.amount()).isEqualByComparingTo("75.00");
    assertThat(transaction.targetWalletId()).isEqualTo(CASH_ID);
  }

  @Test
  void expenseIsPassedToAtomicCreation() {
    service.createTransaction(request(TransactionType.EXPENSE, "125.00", EXPENSE_CATEGORY_ID,
        CASH_ID, null, PaymentMethod.CASH));

    TransactionEntity transaction = captureAtomicTransaction();
    assertThat(transaction.type()).isEqualTo(TransactionType.EXPENSE);
    assertThat(transaction.amount()).isEqualByComparingTo("125.00");
    assertThat(transaction.sourceWalletId()).isEqualTo(CASH_ID);
  }

  @Test
  void transferIsPassedToAtomicCreation() {
    service.createTransaction(request(TransactionType.TRANSFER, "40.00", null,
        CASH_ID, CARD_ID, null));

    TransactionEntity transaction = captureAtomicTransaction();
    assertThat(transaction.type()).isEqualTo(TransactionType.TRANSFER);
    assertThat(transaction.sourceWalletId()).isEqualTo(CASH_ID);
    assertThat(transaction.targetWalletId()).isEqualTo(CARD_ID);
  }

  @Test
  void updateRevertsOldExpenseBeforeApplyingNewIncome() {
    UUID transactionId = UUID.randomUUID();
    TransactionEntity old = new TransactionEntity(transactionId, TransactionType.EXPENSE,
        new BigDecimal("20.00"), EXPENSE_CATEGORY_ID, CASH_ID, null, PaymentMethod.CASH,
        null, NOW.minusSeconds(60), NOW.minusSeconds(60), NOW.minusSeconds(60));
    when(transactionRepository.findById(transactionId)).thenReturn(Optional.of(old));

    service.updateTransaction(transactionId, request(TransactionType.INCOME, "30.00",
        INCOME_CATEGORY_ID, null, CARD_ID, PaymentMethod.CARD));

    assertThat(cash.currentBalance()).isEqualByComparingTo("120.00");
    assertThat(card.currentBalance()).isEqualByComparingTo("530.00");
    verify(walletRepository).flush();
  }

  @Test
  void deleteRevertsTransactionImpact() {
    UUID transactionId = UUID.randomUUID();
    TransactionEntity old = new TransactionEntity(transactionId, TransactionType.INCOME,
        new BigDecimal("45.00"), INCOME_CATEGORY_ID, null, CASH_ID, PaymentMethod.CASH,
        null, NOW.minusSeconds(60), NOW.minusSeconds(60), NOW.minusSeconds(60));
    when(transactionRepository.findById(transactionId)).thenReturn(Optional.of(old));

    service.deleteTransaction(transactionId);

    assertThat(cash.currentBalance()).isEqualByComparingTo("55.00");
    verify(walletRepository).flush();
    verify(transactionRepository).delete(old);
  }

  @Test
  void recoversCreatedTransactionAfterConnectionFailure() {
    doThrow(new RuntimeException("connection closed"))
        .when(transactionRepository).createAtomic(any());
    when(transactionRepository.findAtomicResult(any())).thenAnswer(invocation -> {
      UUID id = invocation.getArgument(0);
      TransactionEntity transaction = new TransactionEntity(
          id, TransactionType.INCOME, new BigDecimal("75.00"), INCOME_CATEGORY_ID,
          null, CASH_ID, PaymentMethod.CASH, null, NOW, NOW, NOW);
      return Optional.of(new AtomicTransactionResult(
          transaction, category(INCOME_CATEGORY_ID, CategoryType.INCOME), null, cash));
    });

    TransactionResponse response = service.createTransaction(request(
        TransactionType.INCOME, "75.00", INCOME_CATEGORY_ID,
        null, CASH_ID, PaymentMethod.CASH));

    assertThat(response.amount()).isEqualByComparingTo("75.00");
    assertThat(response.targetWallet().id()).isEqualTo(CASH_ID);
  }

  @Test
  void preservesOriginalFailureWhenRecoveryThrowsTheSameException() {
    RuntimeException databaseFailure = new RuntimeException("SQL function call failed");
    doThrow(databaseFailure).when(transactionRepository).createAtomic(any());
    doThrow(databaseFailure).when(transactionRepository).findAtomicResult(any());

    assertThatThrownBy(() -> service.createTransaction(request(
        TransactionType.INCOME, "75.00", INCOME_CATEGORY_ID,
        null, CASH_ID, PaymentMethod.CASH)))
        .isSameAs(databaseFailure)
        .hasMessage("SQL function call failed");
  }

  private TransactionEntity captureAtomicTransaction() {
    ArgumentCaptor<TransactionEntity> transaction =
        ArgumentCaptor.forClass(TransactionEntity.class);
    verify(transactionRepository).createAtomic(transaction.capture());
    return transaction.getValue();
  }

  private TransactionRequest request(
      TransactionType type, String amount, UUID category, UUID source, UUID target,
      PaymentMethod paymentMethod) {
    return new TransactionRequest(type, new BigDecimal(amount), category, source, target,
        paymentMethod, null, NOW);
  }

  private WalletEntity wallet(UUID id, String name, WalletType type, String balance) {
    return new WalletEntity(id, name, type, BigDecimal.ZERO.setScale(2), new BigDecimal(balance),
        "RUB", false, NOW, NOW);
  }

  private CategoryEntity category(UUID id, CategoryType type) {
    return new CategoryEntity(id, type.name(), type, "#112233", false, NOW, NOW);
  }
}
