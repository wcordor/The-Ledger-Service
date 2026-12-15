package com.github.wcordor.ledger.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import com.github.wcordor.ledger.dtos.transactionDTO.TransactionCreationDTO;
import com.github.wcordor.ledger.dtos.transactionDTO.TransactionResponseDTO;
import com.github.wcordor.ledger.service.TransactionService;

import jakarta.validation.Valid;

@RestController
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }
    
    @PostMapping("/transactions/{username}/{accountId}/money-transfer")
	public ResponseEntity<?> newTransaction(@RequestHeader("Idempotency-Key") String idempotencyKey,
		@PathVariable("username") String username, @PathVariable("accountId") Long accountId, @Valid @RequestBody TransactionCreationDTO transactionDTO) {

		return ResponseEntity.status(HttpStatus.CREATED).body(
			transactionService.moneyTransfer(idempotencyKey, username, accountId, transactionDTO)
		);
	}

	@GetMapping("/transactions/{username}/{accountId}")
	public List<String> allTransactions(@PathVariable("username") String username,
		@PathVariable("accountId") Long accountId) {

		return transactionService.getTransactions(username, accountId);
	}

	@GetMapping("/transactions/{username}/{accountId}/{transactionId}")
    public TransactionResponseDTO oneTransaction(@PathVariable("username") String username,
		@PathVariable("accountId") Long accountId, @PathVariable("transactionId") Long transactionId) {

		return transactionService.getTransaction(username, accountId, transactionId);
	}
}
