package com.github.wcordor.ledger.exception;

import com.github.wcordor.ledger.Currency;

public class InvalidCurrencyException extends RuntimeException {
    
    public InvalidCurrencyException(Currency currency) {
        super("The currency " + currency + " is not supported.");
    }
}