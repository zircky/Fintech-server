package com.zircky.fintechserver.repository;

import com.zircky.fintechserver.entity.CategoryEntity;
import com.zircky.fintechserver.entity.TransactionEntity;
import com.zircky.fintechserver.entity.WalletEntity;

public record AtomicTransactionResult(
    TransactionEntity transaction,
    CategoryEntity category,
    WalletEntity sourceWallet,
    WalletEntity targetWallet) {
}
