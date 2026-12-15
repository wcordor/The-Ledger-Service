package com.github.wcordor.ledger.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import com.github.wcordor.ledger.dtos.accountDTO.AccountCreationDTO;
import com.github.wcordor.ledger.dtos.accountDTO.AccountPatchDTO;
import com.github.wcordor.ledger.dtos.accountDTO.AccountResponseDTO;
import com.github.wcordor.ledger.service.AccountService;

import jakarta.validation.Valid;

@RestController
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }
    
    @GetMapping("/accounts/{username}")
	public List<String> allAccounts(@PathVariable String username) {

		return accountService.getAccounts(username);
	}  

	@GetMapping("/accounts/{username}/{accountId}")
	public AccountResponseDTO oneAccount(@PathVariable("username") String username, @PathVariable("accountId") Long accountId) {
		return accountService.getAccount(username, accountId);
	}
	
	@PostMapping("/accounts/{username}")
	public ResponseEntity<?> newAccount(@RequestHeader("Idempotency-Key") String idempotencyKey, @PathVariable("username") String username,
		@Valid @RequestBody AccountCreationDTO accountDTO) {

		return ResponseEntity.status(HttpStatus.CREATED).body(accountService.createAccount(idempotencyKey, username, accountDTO));
	}

	@PatchMapping("/accounts/{username}/{accountId}")
	public ResponseEntity<?> changeAccountName(@RequestHeader("Idempotency-Key") String idempotencyKey, @PathVariable("username") String username,
		@PathVariable("accountId") Long accountId, @RequestBody AccountPatchDTO patchDTO) {

		return ResponseEntity.ok(accountService.changeName(idempotencyKey, username, accountId, patchDTO));
	}

	@DeleteMapping("/admin/{accountId}/remove")
	public ResponseEntity<?> deleteAccount(@PathVariable("accountId") Long accountId) {
		accountService.deleteAccount(accountId);

		return ResponseEntity.noContent().build();
	}
}
