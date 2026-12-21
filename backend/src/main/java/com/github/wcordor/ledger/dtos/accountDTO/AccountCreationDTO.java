package com.github.wcordor.ledger.dtos.accountDTO;

import java.math.BigDecimal;

import com.github.wcordor.ledger.Currency;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record AccountCreationDTO(
    
    @NotBlank(message = "Account name must not be blank.")
    String name,

    @NotNull(message = "Initial deposit must not be null.")
    @PositiveOrZero(message = "Initial deposit cannot be negative.")
    BigDecimal initialDeposit,

    @NotNull(message = "Please add currency.")
    Currency currency
) {}
