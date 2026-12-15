package com.github.wcordor.ledger.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import com.github.wcordor.ledger.dtos.userDTO.*;
import com.github.wcordor.ledger.service.*;

import jakarta.validation.Valid;

@RestController
public class UserController {

	private final UserService userService;
	
	public UserController(UserService userService) {
		this.userService = userService;
	}

    @GetMapping("/admin")
	public List<String> getUsers() {

		return userService.getAll();
	}

    @PostMapping("/admin")
	public ResponseEntity<?> newUser(@RequestHeader("Idempotency-Key") String idempotencyKey, @Valid @RequestBody UserCreationDTO userDTO) {

		return ResponseEntity.status(HttpStatus.CREATED).body(userService.createUser(idempotencyKey, userDTO));
	}

	@GetMapping("/users/{username}")
	public UserResponseDTO one(@PathVariable("username") String username) {
		
		return userService.getUser(username);
	}

	@PutMapping("/admin/{username}")
	public ResponseEntity<?> replaceUser(@PathVariable("username") String username, @Valid @RequestBody UserCreationDTO userDTO) {
		
		return ResponseEntity.ok(userService.replaceUser(username, userDTO));
	}

	@PatchMapping("/users/{username}")
	public ResponseEntity<?> updateUser(@RequestHeader("Idempotency-Key") String idempotencyKey,
		@PathVariable("username") String username, @RequestBody UserPatchDTO patchDTO) {

		return ResponseEntity.ok(userService.updateUser(idempotencyKey, username, patchDTO));
	}
	
	@DeleteMapping("/admin/{username}")
	public ResponseEntity<?> deleteUser(@PathVariable("username") String username) {

		userService.deleteUser(username);

		return ResponseEntity.noContent().build();
	}
}
