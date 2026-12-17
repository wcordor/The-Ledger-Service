package com.github.wcordor.ledger.dtos.transactionDTO;

import java.math.BigDecimal;

import com.github.wcordor.ledger.Currency;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record TransactionCreationDTO(
    
    @NotNull(message = "Receiver Id must not be null.")
    Long receiverId,
    
    @NotNull(message = "Transfer amount must not be null.")
    @Positive(message = "Transfer amount must be greater than 0.")
    BigDecimal amount,

    @NotNull(message = "Please add currency.")
    Currency currency

) {}
