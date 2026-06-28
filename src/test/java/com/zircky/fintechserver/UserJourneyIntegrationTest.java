package com.zircky.fintechserver;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zircky.fintechserver.api.ApiModels.Theme;
import com.zircky.fintechserver.entity.CategoryEntity;
import com.zircky.fintechserver.entity.SettingsEntity;
import com.zircky.fintechserver.repository.CategoryRepository;
import com.zircky.fintechserver.repository.AuthSessionRepository;
import com.zircky.fintechserver.repository.SettingsRepository;
import com.zircky.fintechserver.repository.TransactionRepository;
import com.zircky.fintechserver.repository.UserRepository;
import com.zircky.fintechserver.repository.WalletRepository;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class UserJourneyIntegrationTest {
  private static final UUID FOOD_CATEGORY =
      UUID.fromString("10000000-0000-0000-0000-000000000001");
  private static final UUID SALARY_CATEGORY =
      UUID.fromString("20000000-0000-0000-0000-000000000001");
  private static final Set<UUID> DEFAULT_CATEGORY_IDS = Set.of(
      UUID.fromString("10000000-0000-0000-0000-000000000001"),
      UUID.fromString("10000000-0000-0000-0000-000000000002"),
      UUID.fromString("10000000-0000-0000-0000-000000000003"),
      UUID.fromString("10000000-0000-0000-0000-000000000004"),
      UUID.fromString("10000000-0000-0000-0000-000000000005"),
      UUID.fromString("10000000-0000-0000-0000-000000000006"),
      UUID.fromString("10000000-0000-0000-0000-000000000007"),
      UUID.fromString("10000000-0000-0000-0000-000000000008"),
      UUID.fromString("20000000-0000-0000-0000-000000000001"),
      UUID.fromString("20000000-0000-0000-0000-000000000002"),
      UUID.fromString("20000000-0000-0000-0000-000000000003"),
      UUID.fromString("20000000-0000-0000-0000-000000000004"),
      UUID.fromString("20000000-0000-0000-0000-000000000005"));

  @Container
  @ServiceConnection
  static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17-alpine");

  @Autowired
  MockMvc mockMvc;

  @Autowired
  TransactionRepository transactionRepository;

  @Autowired
  WalletRepository walletRepository;

  @Autowired
  CategoryRepository categoryRepository;

  @Autowired
  SettingsRepository settingsRepository;

  @Autowired
  AuthSessionRepository authSessionRepository;

  @Autowired
  UserRepository userRepository;

  private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
  private String accessToken;

  @BeforeEach
  void resetUserData() {
    transactionRepository.deleteAllInBatch();
    walletRepository.deleteAllInBatch();
    authSessionRepository.deleteAllInBatch();
    userRepository.deleteAllInBatch();
    var customCategories = categoryRepository.findAll().stream()
        .filter(category -> !DEFAULT_CATEGORY_IDS.contains(category.id()))
        .toList();
    categoryRepository.deleteAllInBatch(customCategories);

    for (CategoryEntity category : categoryRepository.findAll()) {
      if (category.archived()) {
        category.update(
            category.name(), category.type(), category.color(), false, Instant.now());
        categoryRepository.save(category);
      }
    }
    categoryRepository.flush();

    SettingsEntity settings = settingsRepository.get();
    settings.update("RUB", Theme.SYSTEM, "Europe/Moscow", Instant.now());
    settingsRepository.saveAndFlush(settings);

    try {
      MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
              .contentType(MediaType.APPLICATION_JSON)
              .content("""
                  {
                    "email": "owner@example.com",
                    "password": "correct-password"
                  }
                  """))
          .andExpect(status().isCreated())
          .andReturn();
      accessToken = read(result).get("accessToken").asText();
    } catch (Exception exception) {
      throw new IllegalStateException("Cannot register test owner", exception);
    }
  }

  @Test
  void userCreatesWalletsAndSeesCorrectHistoryAndDashboard() throws Exception {
    Instant operationDate = Instant.now();
    UUID cashWallet = createWallet("Наличные", "CASH", "1000.00");
    UUID cardWallet = createWallet("Карта", "CARD", "500.00");

    createTransaction("""
        {
          "type": "INCOME",
          "amount": 2000.00,
          "categoryId": "%s",
          "targetWalletId": "%s",
          "paymentMethod": "CASH",
          "comment": "Зарплата",
          "operationDate": "%s"
        }
        """.formatted(SALARY_CATEGORY, cashWallet, operationDate));

    createTransaction("""
        {
          "type": "EXPENSE",
          "amount": 350.00,
          "categoryId": "%s",
          "sourceWalletId": "%s",
          "paymentMethod": "CASH",
          "comment": "Продукты",
          "operationDate": "%s"
        }
        """.formatted(FOOD_CATEGORY, cashWallet, operationDate));

    createTransaction("""
        {
          "type": "TRANSFER",
          "amount": 400.00,
          "sourceWalletId": "%s",
          "targetWalletId": "%s",
          "comment": "Пополнение карты",
          "operationDate": "%s"
        }
        """.formatted(cashWallet, cardWallet, operationDate));

    assertThat(walletBalance(cashWallet)).isEqualByComparingTo("2250.00");
    assertThat(walletBalance(cardWallet)).isEqualByComparingTo("900.00");

    mockMvc.perform(authorized(get("/api/v1/transactions")
            .param("walletId", cashWallet.toString())
            .param("type", "EXPENSE")
            .param("page", "0")
            .param("size", "10")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.content[0].type").value("EXPENSE"))
        .andExpect(jsonPath("$.content[0].amount").value(350.0))
        .andExpect(jsonPath("$.content[0].comment").value("Продукты"));

    mockMvc.perform(authorized(get("/api/v1/dashboard")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalBalance").value(3150.0))
        .andExpect(jsonPath("$.expensesMonth").value(350.0))
        .andExpect(jsonPath("$.incomeMonth").value(2000.0))
        .andExpect(jsonPath("$.monthDifference").value(1650.0));

    String month = YearMonth.now(ZoneId.of("Europe/Moscow")).toString();
    mockMvc.perform(authorized(
            get("/api/v1/statistics/monthly").param("month", month)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.income").value(2000.0))
        .andExpect(jsonPath("$.expenses").value(350.0))
        .andExpect(jsonPath("$.difference").value(1650.0))
        .andExpect(jsonPath("$.cashBalance").value(2250.0))
        .andExpect(jsonPath("$.topExpenseCategories[0].categoryId")
            .value(FOOD_CATEGORY.toString()))
        .andExpect(jsonPath("$.topExpenseCategories[0].amount").value(350.0));
  }

  @Test
  void userEditsAndDeletesExpenseAndBalanceIsRestored() throws Exception {
    UUID walletId = createWallet("Основной", "CASH", "100.00");
    Instant operationDate = Instant.now();
    JsonNode created = createTransaction("""
        {
          "type": "EXPENSE",
          "amount": 20.00,
          "categoryId": "%s",
          "sourceWalletId": "%s",
          "paymentMethod": "CASH",
          "comment": "Черновик",
          "operationDate": "%s"
        }
        """.formatted(FOOD_CATEGORY, walletId, operationDate));
    UUID transactionId = UUID.fromString(created.get("id").asText());

    assertThat(walletBalance(walletId)).isEqualByComparingTo("80.00");

    mockMvc.perform(authorized(put("/api/v1/transactions/{id}", transactionId)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {
                  "type": "EXPENSE",
                  "amount": 35.00,
                  "categoryId": "%s",
                  "sourceWalletId": "%s",
                  "paymentMethod": "CASH",
                  "comment": "Исправленная покупка",
                  "operationDate": "%s"
                }
                """.formatted(FOOD_CATEGORY, walletId, operationDate))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.amount").value(35.0))
        .andExpect(jsonPath("$.comment").value("Исправленная покупка"));

    assertThat(walletBalance(walletId)).isEqualByComparingTo("65.00");

    mockMvc.perform(authorized(delete("/api/v1/transactions/{id}", transactionId)))
        .andExpect(status().isNoContent());

    assertThat(walletBalance(walletId)).isEqualByComparingTo("100.00");
    mockMvc.perform(authorized(get("/api/v1/transactions/{id}", transactionId)))
        .andExpect(status().isNotFound());
  }

  @Test
  void invalidWebsiteRequestsReturnReadableProblemDetails() throws Exception {
    UUID walletId = createWallet("Наличные", "CASH", "0.00");

    mockMvc.perform(authorized(post("/api/v1/wallets")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {
                  "name": "",
                  "type": "CASH",
                  "initialBalance": 0
                }
                """)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.title").value("Bad Request"))
        .andExpect(jsonPath("$.detail").value("Request validation failed"))
        .andExpect(jsonPath("$.errors.name").exists());

    mockMvc.perform(authorized(post("/api/v1/transactions")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {
                  "type": "TRANSFER",
                  "amount": 10.00,
                  "sourceWalletId": "%s",
                  "targetWalletId": "%s",
                  "operationDate": "%s"
                }
                """.formatted(walletId, walletId, Instant.now()))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.detail")
            .value("Transfer requires different source and target wallets without category or paymentMethod"));
  }

  @Test
  void userCanLoginInspectSessionAndLogout() throws Exception {
    mockMvc.perform(get("/api/v1/wallets"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.detail").value("Authentication is required"));

    mockMvc.perform(authorized(get("/api/v1/auth/me")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.email").value("owner@example.com"));

    MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {
                  "email": "OWNER@example.com",
                  "password": "correct-password"
                }
                """))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.tokenType").value("Bearer"))
        .andReturn();
    String loginToken = read(login).get("accessToken").asText();

    mockMvc.perform(post("/api/v1/auth/logout")
            .header("Authorization", "Bearer " + loginToken))
        .andExpect(status().isNoContent());

    mockMvc.perform(get("/api/v1/wallets")
            .header("Authorization", "Bearer " + loginToken))
        .andExpect(status().isUnauthorized());

    mockMvc.perform(post("/api/v1/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {
                  "email": "owner@example.com",
                  "password": "wrong-password"
                }
                """))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.detail").value("Invalid email or password"));
  }

  private UUID createWallet(String name, String type, String initialBalance) throws Exception {
    MvcResult result = mockMvc.perform(authorized(post("/api/v1/wallets")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {
                  "name": "%s",
                  "type": "%s",
                  "initialBalance": %s
                }
                """.formatted(name, type, initialBalance))))
        .andExpect(status().isCreated())
        .andReturn();
    return UUID.fromString(read(result).get("id").asText());
  }

  private JsonNode createTransaction(String requestBody) throws Exception {
    MvcResult result = mockMvc.perform(authorized(post("/api/v1/transactions")
            .contentType(MediaType.APPLICATION_JSON)
            .content(requestBody)))
        .andExpect(status().isCreated())
        .andReturn();
    return read(result);
  }

  private java.math.BigDecimal walletBalance(UUID walletId) throws Exception {
    MvcResult result = mockMvc.perform(authorized(get("/api/v1/wallets")))
        .andExpect(status().isOk())
        .andReturn();
    for (JsonNode wallet : read(result)) {
      if (walletId.toString().equals(wallet.get("id").asText())) {
        return wallet.get("currentBalance").decimalValue();
      }
    }
    throw new AssertionError("Wallet not returned by API: " + walletId);
  }

  private JsonNode read(MvcResult result) throws Exception {
    return objectMapper.readTree(result.getResponse().getContentAsByteArray());
  }

  private MockHttpServletRequestBuilder authorized(MockHttpServletRequestBuilder request) {
    return request.header("Authorization", "Bearer " + accessToken);
  }
}
