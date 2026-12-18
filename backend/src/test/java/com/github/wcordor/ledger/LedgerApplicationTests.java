package com.github.wcordor.ledger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openapitools.jackson.nullable.JsonNullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import com.github.wcordor.ledger.dtos.accountDTO.*;
import com.github.wcordor.ledger.dtos.transactionDTO.*;
import com.github.wcordor.ledger.dtos.userDTO.*;
import com.github.wcordor.ledger.entity.Account;
import com.github.wcordor.ledger.entity.Transaction;
import com.github.wcordor.ledger.entity.LedgerUser;
import com.github.wcordor.ledger.exception.*;
import com.github.wcordor.ledger.mapper.AccountMapper;
import com.github.wcordor.ledger.mapper.TransactionMapper;
import com.github.wcordor.ledger.mapper.UserMapper;
import com.github.wcordor.ledger.repository.*;
import com.github.wcordor.ledger.service.*;

import jakarta.persistence.EntityNotFoundException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@SpringBootTest
class LedgerApplicationTests {

	private static final Logger logger = LoggerFactory.getLogger(LedgerApplicationTests.class);

	@Autowired
	private AccountRepository accountRepository;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private TransactionService transactionService;

	@Autowired
	private TransactionRepository transactionRepository;

	@Autowired
	private IdempotencyKeyRepository idempotencyKeyRepository;

	@Autowired
	private AccountService accountService;

	@Autowired
	private UserService userService;

    @Autowired
    private DemoRequestFactory requestFactory;

	@Autowired
	private AccountMapper accountMapper;

	@Autowired
	private UserMapper userMapper;

	@Autowired
	private TransactionMapper transactionMapper;

	@Autowired
	private BCryptPasswordEncoder passwordEncoder;

    private AccountResponseDTO accountDTO;
    private Account account;
    private Long account_id;
    private AccountResponseDTO accountDTO2;
    private Account account2;
    private Long account2_id;

    private UserResponseDTO userDTO;
    private LedgerUser user;
    private Long user_id;
	private String username;
    private UserResponseDTO userDTO2;
    private LedgerUser user2;
    private Long user2_id;
	private String username2;

	@BeforeEach
	void setUp() {

		accountRepository.deleteAll();
		userRepository.deleteAll();
		transactionRepository.deleteAll();
		idempotencyKeyRepository.deleteAll();

        userDTO = requestFactory.createDemoUser("Account", "Owner I", "owner1", "password", Role.USER);
        user_id = userDTO.id();
		username = userDTO.username();

        accountDTO = requestFactory.createDemoAccount(username, "Account I", new BigDecimal("1000.00"), Currency.USD);
        account_id = accountDTO.id();

        userDTO = userService.getUser(username);
       
        userDTO2 = requestFactory.createDemoUser("Account", "Owner II", "owner2", "password2", Role.ADMIN);
        user2_id = userDTO2.id();
		username2 = userDTO2.username();

        accountDTO2 = requestFactory.createDemoAccount(username2, "Account II", new BigDecimal("200.00"), Currency.USD);
        account2_id = accountDTO2.id();

        userDTO2 = userService.getUser(username);

        account = requestFactory.getDemoAccount(account_id, user_id);
        account2 = requestFactory.getDemoAccount(account2_id, user2_id);
        user = requestFactory.getDemoUser(username);
        user2 = requestFactory.getDemoUser(username2);

	}

	@Test
	void testAccountFunctions() {

		assertNotNull(account_id);
		assertEquals("Account I", account.getName());
		assertEquals(new BigDecimal("1000.00"), account.getBalance());
		assertEquals(Currency.USD, account.getCurrency());
		assertEquals(user_id, account.getUserId());

		account.setName("Checking");
		assertEquals("Checking", account.getName());

		account.setCurrency(Currency.GBP);
		assertEquals(Currency.GBP, account.getCurrency());
		account.setUser(user2);
		assertNotEquals(user2_id, account.getUserId());
		assertEquals(user_id, account.getUserId());

		account.debit(new BigDecimal("100.00"));
		assertEquals(new BigDecimal("900.00"), account.getBalance());

		account.credit(new BigDecimal("200.00"));
		assertEquals(new BigDecimal("1100.00"), account.getBalance());

	}

	@Test
	void checkAccountDTOFields() {

		assertEquals(account_id, accountDTO.id());
		assertEquals("Account I", accountDTO.name());
		assertEquals(new BigDecimal("1000.00"), accountDTO.balance());
		assertEquals("USD", accountDTO.currency());
		assertEquals("owner1", accountDTO.owner_username());
		assertTrue(accountDTO.transactions().isEmpty());

	}

	@Test
	void testAccountRepositoryFunctions() {

		assertEquals(1, accountRepository.findByName("Account I").size());
		assertTrue(accountRepository.findByName("Account I").contains(account));
		
		assertEquals(account,
			accountRepository.findById(account_id).orElseThrow(() -> new EntityNotFoundException("Account not found")));
		assertEquals(1, accountRepository.findByUserLastName("Owner I").size());
		assertTrue(accountRepository.findByUserLastName("Owner I").contains(account));

		List<Account> usd = accountRepository.findByCurrency(Currency.USD);
		assertEquals(2, usd.size());
		assertTrue(usd.contains(account) && usd.contains(account2));

		List<Account> userAccounts = accountRepository.findByUser_Id(user_id);
		assertEquals(1, userAccounts.size());
		assertTrue(userAccounts.contains(account));
	}

	@Test
	void testAccountServiceFunctions() {

		AccountCreationDTO creationDTO = new AccountCreationDTO("Account III", new BigDecimal("300.00"), Currency.USD);
			
		AccountResponseDTO accountDTO3 = accountService.createAccount("Key-Test", username, creationDTO);

		Long account3_id = accountDTO3.id();
		Account account3 = requestFactory.getDemoAccount(account3_id, user_id);
		assertEquals(user_id, account3.getUserId());

		List<String> accountList = accountService.getAccounts(username);
		assertEquals(2, accountList.size());
		assertTrue(accountList.contains(account.getInfo()) && accountList.contains(account3.getInfo()));

		AccountResponseDTO getAccount = accountService.getAccount(username, account3_id);
		assertEquals(accountDTO3, getAccount);

		AccountPatchDTO patchDTO = new AccountPatchDTO(JsonNullable.of("Savings"));
		accountDTO3 = accountService.changeName(UUID.randomUUID().toString(), username, account3_id, patchDTO);

		assertEquals("Savings", accountDTO3.name());

		AccountPatchDTO nullPatch = new AccountPatchDTO(JsonNullable.of(null));
		assertThrows(NullPatchFieldException.class, () -> {
			accountService.changeName(UUID.randomUUID().toString(), username, account3_id, nullPatch);
		});

		AccountPatchDTO blankPatch = new AccountPatchDTO(JsonNullable.of(" "));
		assertThrows(NullPatchFieldException.class, () -> {
			accountService.changeName(UUID.randomUUID().toString(), username, account3_id, blankPatch);
		});

		assertThrows(AccountDeletionFailureException.class, () -> {
			accountService.deleteAccount(account3_id);
		});

		TransactionCreationDTO transferDTO = new TransactionCreationDTO(account_id, new BigDecimal("300.00"), Currency.USD);
		transactionService.moneyTransfer(UUID.randomUUID().toString(), username, account3_id, transferDTO);

		accountService.deleteAccount(account3_id);

		accountList = accountService.getAccounts(username);	
		account = requestFactory.getDemoAccount(account_id, user_id);

		assertTrue(accountList.size() == 1 && accountList.contains(account.getInfo()));

		assertThrows(AccountNotFoundException.class, () -> {
			accountService.getAccount(username, account3_id);
		});

		assertThrows(InvalidUsernameException.class, () -> {
			accountService.getAccount(username2, account_id);
		});

		assertThrows(InvalidUsernameException.class, () -> {
			accountService.changeName(UUID.randomUUID().toString(), username2, account_id, patchDTO);
		});

		assertThrows(UserNotFoundException.class, () -> {
			accountService.createAccount(UUID.randomUUID().toString(), "nonexistent", creationDTO);
		});
	}

	@Test
	void testUserFunctions() {

		assertNotNull(user_id);
		assertEquals("Account", user.getFirstName());
		assertEquals("Owner I", user.getLastName());
		assertEquals("owner1", user.getUsername());
		assertTrue(passwordEncoder.matches("password", user.getPassword()));
		assertEquals(Role.USER, user.getRole());
		assertNotNull(user2_id);
		assertEquals("Account", user2.getFirstName());
		assertEquals("Owner II", user2.getLastName());
		assertEquals("owner2", user2.getUsername());
		assertTrue(passwordEncoder.matches("password2", user2.getPassword()));
		assertEquals(Role.ADMIN, user2.getRole());

		assertEquals(1, user.getAccounts().size());
		assertTrue(user.getAccounts().contains(account));
		
		user.setFirstName("User");
		user.setLastName("1");
		String name = user.getFirstName() + " " + user.getLastName();
		assertEquals("User 1", name);
		user.addAccount(account2);
		List<Account> userAccs = user.getAccounts();

		user.setUsername("user1");
		user.setPassword("pass-word");
		user.setRole(Role.ADMIN);
		assertEquals("user1", user.getUsername());

		// check that setPassword() changes password; encoding done in service layer
		assertEquals("pass-word", user.getPassword());
		assertEquals(Role.ADMIN, user.getRole());

		assertFalse(2 == userAccs.size() && userAccs.contains(account2));

		AccountResponseDTO account3DTO = requestFactory.createDemoAccount(username, "Account III", new BigDecimal("5000.00"), Currency.USD);
		Account account3 = requestFactory.getDemoAccount(account3DTO.id(), user_id);
		user = requestFactory.getDemoUser(username);
		userAccs = user.getAccounts();

		assertTrue(2 == userAccs.size());
		assertTrue(userAccs.contains(account) && userAccs.contains(account3));
		
	}

	@Test
	void checkUserDTOFields() {

		assertEquals(user_id, userDTO.id());
		assertEquals("Account", userDTO.firstName());
		assertEquals("Owner I", userDTO.lastName());
		assertEquals("owner1", userDTO.username());
		assertTrue(userDTO.accounts().contains(account.getInfo()));
		assertEquals(1, userDTO.accounts().size());

	}

	@Test
	void testUserRepositoryFunctions() {

		assertEquals(1, userRepository.findByLastName("Owner I").size());
		assertEquals(user, userRepository.findById(user_id)
			.orElseThrow(() -> new EntityNotFoundException("User " + user_id + " not found.")));
			
		assertEquals(1, userRepository.findByLastName("Owner II").size());
		assertEquals(user2, userRepository.findById(user2_id)
			.orElseThrow(() -> new EntityNotFoundException("User " + user2_id + " not found.")));

		assertThrows(UserNotFoundException.class, () -> {
			userRepository.findById(99L).orElseThrow(() -> new UserNotFoundException(99L));
		});
	}

	@Test
	void testUserServiceFunctions() {

		UserCreationDTO creationDTO = new UserCreationDTO("Owner", "of Account I","replace", "newpassword", Role.USER);

		userDTO = userService.replaceUser(username, creationDTO);
		assertEquals("Owner", userDTO.firstName());
		assertEquals("of Account I", userDTO.lastName());
		assertEquals("replace", userDTO.username());

		user = requestFactory.getDemoUser("replace");
		assertEquals(Role.USER, user.getRole());
		assertNotEquals("newpassword", user.getPassword());
		assertTrue(passwordEncoder.matches("newpassword", user.getPassword()));

		String usernamePUT = userDTO.username();
		assertThrows(UserDeletionFailureException.class, () -> {
			userService.deleteUser(usernamePUT);
		});

		UserCreationDTO deletionDTO = new UserCreationDTO("To", "Delete", "delete", "X", Role.USER);
		UserResponseDTO delete = userService.createUser(UUID.randomUUID().toString(), deletionDTO);

		List<String> userList = userService.getAll();
		assertEquals(3, userList.size());

		userService.deleteUser(delete.username());

		assertThrows(UserNotFoundException.class, () -> {
			userService.getUser(delete.username());
		});

		userList = userService.getAll();
		assertEquals(2, userList.size());

		UserPatchDTO patchDTO = new UserPatchDTO(JsonNullable.undefined(), JsonNullable.of("PATCH"), JsonNullable.undefined(),
			JsonNullable.undefined());

		userDTO = userService.updateUser(UUID.randomUUID().toString(), usernamePUT, patchDTO);

		UserPatchDTO patchDTO2 = new UserPatchDTO(JsonNullable.of("User"), JsonNullable.undefined(), JsonNullable.undefined(),
			JsonNullable.undefined());

		userDTO = userService.updateUser(UUID.randomUUID().toString(), usernamePUT, patchDTO2);

		UserPatchDTO patchDTO3 = new UserPatchDTO(JsonNullable.undefined(), JsonNullable.undefined(), JsonNullable.of("patchuser"),
			JsonNullable.undefined());

		userDTO = userService.updateUser(UUID.randomUUID().toString(), usernamePUT, patchDTO3);

		String usernamePATCH = userDTO.username();

		UserPatchDTO patchDTO4 = new UserPatchDTO(JsonNullable.undefined(), JsonNullable.undefined(), JsonNullable.undefined(),
			JsonNullable.of("passwordchange"));

		userDTO = userService.updateUser(UUID.randomUUID().toString(), usernamePATCH, patchDTO4);
		user = requestFactory.getDemoUser(usernamePATCH);

		assertEquals("User", userDTO.firstName());
		assertEquals("PATCH", userDTO.lastName());
		assertEquals("patchuser", userDTO.username());
		assertNotEquals("passwordchange", user.getPassword());
		assertTrue(passwordEncoder.matches("passwordchange", user.getPassword()));

		UserPatchDTO nullPatch = new UserPatchDTO(JsonNullable.of(null), JsonNullable.undefined(), JsonNullable.undefined(),
			JsonNullable.undefined());

		assertThrows(NullPatchFieldException.class, () -> {
			userService.updateUser(UUID.randomUUID().toString(), usernamePATCH, nullPatch);
		});

		UserPatchDTO nullPatch2 = new UserPatchDTO(JsonNullable.of(" "), JsonNullable.undefined(), JsonNullable.undefined(),
			JsonNullable.undefined());

		assertThrows(NullPatchFieldException.class, () -> {
			userService.updateUser(UUID.randomUUID().toString(), usernamePATCH, nullPatch2);
		});

		UserPatchDTO nullPatch3 = new UserPatchDTO(JsonNullable.undefined(), JsonNullable.of(" "), JsonNullable.undefined(),
			JsonNullable.undefined());

		assertThrows(NullPatchFieldException.class, () -> {
			userService.updateUser(UUID.randomUUID().toString(), usernamePATCH, nullPatch3);
		});

		UserCreationDTO sameUsername = new UserCreationDTO("Same", "Username", usernamePATCH, "X", Role.USER);
		assertThrows(UsernameAlreadyExistsException.class, () -> {
			userService.createUser(UUID.randomUUID().toString(), sameUsername);
		});

		UserPatchDTO usernameInvalid = new UserPatchDTO(JsonNullable.undefined(), JsonNullable.undefined(), JsonNullable.of(usernamePATCH),
			JsonNullable.undefined());
		assertThrows(UsernameAlreadyExistsException.class, () -> {
			userService.updateUser(UUID.randomUUID().toString(), usernamePATCH, usernameInvalid);
		});

		assertThrows(UsernameAlreadyExistsException.class, () -> {
			userService.replaceUser(usernamePATCH, sameUsername);
		});

	}

	@Test
	void testMoneyTransfers() {

		// acc balance: $1,000, acc2 balance: $200
		TransactionCreationDTO creationDTO = new TransactionCreationDTO(account2_id, new BigDecimal("400.00"), Currency.USD);
		TransactionResponseDTO transactionDTO = transactionService.moneyTransfer(UUID.randomUUID().toString(), username, account_id, creationDTO);

		accountDTO = accountService.getAccount(username, account_id);
		accountDTO2 = accountService.getAccount(username2, account2_id);

		assertEquals(new BigDecimal("600.00"), accountDTO2.balance());
		assertEquals(new BigDecimal("600.00"), accountDTO.balance());
		
		TransactionCreationDTO insufficient = new TransactionCreationDTO(account2_id, new BigDecimal("4000.00"), Currency.USD);
		assertThrows(InsufficientFundsException.class, () -> {
			transactionService.moneyTransfer(UUID.randomUUID().toString(), username, account_id, insufficient);
		});

		try {
			transactionService.moneyTransfer(UUID.randomUUID().toString(), username, account_id, insufficient);
		} catch (InsufficientFundsException e) {
			logger.error("ERROR: " + e.getMessage());
		}

        accountDTO = accountService.getAccount(username, account_id);
		accountDTO2 = accountService.getAccount(username2, account2_id);

		assertEquals(new BigDecimal("600.00"), accountDTO2.balance());
		assertEquals(new BigDecimal("600.00"), accountDTO.balance());

		account = requestFactory.getDemoAccount(account_id, user_id);
        account2 = requestFactory.getDemoAccount(account2_id, user2_id);

        List<Transaction> a_transactions = account.getTransactions();
        List<Transaction> a2_transactions = account2.getTransactions();

		Transaction transaction = requestFactory.getDemoTransaction(transactionDTO.id(), account2_id, user2_id);

        assertEquals(1, a_transactions.size());
        assertEquals(1, a2_transactions.size());
		assertTrue(a_transactions.contains(transaction) && a2_transactions.contains(transaction));

		AccountResponseDTO gbpAccountDTO = requestFactory.createDemoAccount(username, "Account III", BigDecimal.ZERO, Currency.GBP);
		TransactionCreationDTO gbpTransfer = new TransactionCreationDTO(gbpAccountDTO.id(), new BigDecimal("100.00"), Currency.USD);
		TransactionResponseDTO transactionDTO2 = transactionService.moneyTransfer(UUID.randomUUID().toString(), username, account_id, gbpTransfer);
		gbpAccountDTO = accountService.getAccount(username, gbpAccountDTO.id());
		accountDTO = accountService.getAccount(username, account_id);
		assertEquals(new BigDecimal("78.00"), gbpAccountDTO.balance());
		assertEquals(new BigDecimal("500.00"), accountDTO.balance());

		TransactionCreationDTO GBPtoUSD = new TransactionCreationDTO(account_id, new BigDecimal("50.00"), Currency.GBP);
		TransactionResponseDTO transactionDTO3 = transactionService.moneyTransfer(UUID.randomUUID().toString(), username, gbpAccountDTO.id(), GBPtoUSD);
		accountDTO = accountService.getAccount(username, account_id);
		gbpAccountDTO = accountService.getAccount(username, gbpAccountDTO.id());
		assertEquals(new BigDecimal("564.00"), accountDTO.balance());
		assertEquals(new BigDecimal("28.00"), gbpAccountDTO.balance());

		AccountResponseDTO eurAccountDTO = requestFactory.createDemoAccount(username2, "Account IV", BigDecimal.ZERO, Currency.EUR);
		TransactionCreationDTO eurTransfer = new TransactionCreationDTO(eurAccountDTO.id(), new BigDecimal("100.00"), Currency.USD);
		TransactionResponseDTO transactionDTO4 = transactionService.moneyTransfer(UUID.randomUUID().toString(), username2, account2_id, eurTransfer);
		accountDTO2 = accountService.getAccount(username2, account2_id);
		eurAccountDTO = accountService.getAccount(username2, eurAccountDTO.id());
		assertEquals(new BigDecimal("94.00"), eurAccountDTO.balance());
		assertEquals(new BigDecimal("500.00"), accountDTO2.balance());

		TransactionCreationDTO EURtoUSD = new TransactionCreationDTO(account2_id, new BigDecimal("50.00"), Currency.EUR);
		TransactionResponseDTO transactionDTO5 = transactionService.moneyTransfer(UUID.randomUUID().toString(), username2, eurAccountDTO.id(), EURtoUSD);
		accountDTO2 = accountService.getAccount(username2, account2_id);
		eurAccountDTO = accountService.getAccount(username2, eurAccountDTO.id());
		assertEquals(new BigDecimal("44.00"), eurAccountDTO.balance());
		assertEquals(new BigDecimal("553.50"), accountDTO2.balance());

		TransactionCreationDTO EURtoGBP = new TransactionCreationDTO(gbpAccountDTO.id(), new BigDecimal("10.00"), Currency.EUR);
		TransactionResponseDTO transactionDTO6 = transactionService.moneyTransfer(UUID.randomUUID().toString(), username2, eurAccountDTO.id(), EURtoGBP);
		eurAccountDTO = accountService.getAccount(username2, eurAccountDTO.id());
		gbpAccountDTO = accountService.getAccount(username, gbpAccountDTO.id());
		assertEquals(new BigDecimal("34.00"), eurAccountDTO.balance());
		assertEquals(new BigDecimal("36.40"), gbpAccountDTO.balance());

		TransactionCreationDTO GBPtoEUR = new TransactionCreationDTO(eurAccountDTO.id(), new BigDecimal("10.00"), Currency.GBP);
		TransactionResponseDTO transactionDTO7 = transactionService.moneyTransfer(UUID.randomUUID().toString(), username, gbpAccountDTO.id(), GBPtoEUR);
		eurAccountDTO = accountService.getAccount(username2, eurAccountDTO.id());
		gbpAccountDTO = accountService.getAccount(username, gbpAccountDTO.id());
		assertEquals(new BigDecimal("26.40"), gbpAccountDTO.balance());
		assertEquals(new BigDecimal("46.00"), eurAccountDTO.balance());

		TransactionCreationDTO sameId = new TransactionCreationDTO(account_id, new BigDecimal("80.00"), Currency.USD);
		assertThrows(InvalidTransferException.class, () -> {
			transactionService.moneyTransfer(UUID.randomUUID().toString(), username, account_id, sameId);
		});

		assertThrows(AccountNotFoundException.class, () -> {
			transactionService.moneyTransfer(UUID.randomUUID().toString(), username, 99L, creationDTO);
		});

		assertThrows(InvalidUsernameException.class, () -> {
			transactionService.moneyTransfer(UUID.randomUUID().toString(), username2, account_id, creationDTO);
		});

		TransactionCreationDTO nonexistent = new TransactionCreationDTO(99L, new BigDecimal("80.00"), Currency.USD);
		assertThrows(EntityNotFoundException.class, () -> {
			transactionService.moneyTransfer(UUID.randomUUID().toString(), username, account_id, nonexistent);
		});
	
	}

	@Test
	void testTransactionFunctions() {

		TransactionResponseDTO transactionDTO = requestFactory.demoMoneyTransfer(username, account_id, account2_id,
			new BigDecimal("400.00"), Currency.USD);
		
		Transaction transaction = requestFactory.getDemoTransaction(transactionDTO.id(), account_id, user_id);

		assertNotNull(transaction.getId());
		assertEquals(account_id, transaction.getSenderId());
		assertEquals(account2_id, transaction.getReceiverId());
		assertEquals(new BigDecimal("400.00"), transaction.getAmount());
		assertEquals(Currency.USD, transaction.getCurrency());
		assertNotNull(transaction.getTimestamp());

		List<Long> transactionAccIds = transaction.getAccountIds();
		assertEquals(2, transactionAccIds.size());
		assertTrue(transactionAccIds.contains(account_id) && transactionAccIds.contains(account2_id));
	}

	@Test
	void checkTransactionDTOFields() {

		TransactionResponseDTO transactionDTO = requestFactory.demoMoneyTransfer(username, account_id, account2_id,
			new BigDecimal("400.00"), Currency.USD);

		assertNotNull(transactionDTO.id());
		assertEquals(account_id, transactionDTO.senderId());
		assertEquals(account2_id, transactionDTO.receiverId());
		assertEquals(new BigDecimal("400.00"), transactionDTO.amount());
		assertEquals("USD", transactionDTO.currency());
		assertNotNull(transactionDTO.timestamp());

	}

	@Test
	void testTransactionServiceFunctions() {

		TransactionCreationDTO creationDTO = new TransactionCreationDTO(account2_id, new BigDecimal("400.00"), Currency.USD);
		TransactionResponseDTO transactionDTO = transactionService.moneyTransfer(UUID.randomUUID().toString(), username, account_id, creationDTO);

		List<String> transactions = transactionService.getTransactions(username, account_id);
		assertEquals(1, transactions.size());

		List<String> transactions2 = transactionService.getTransactions(username2, account2_id);
		assertEquals(1, transactions2.size());

		Transaction transaction = requestFactory.getDemoTransaction(transactionDTO.id(), account_id, user_id);
		assertTrue(transactions.contains(transaction.getAmountAndCurrency()) && transactions2.contains(transaction.getAmountAndCurrency()));

		TransactionResponseDTO actual = transactionService.getTransaction(username, account_id, transactionDTO.id());
		TransactionResponseDTO actual2 = transactionService.getTransaction(username2, account2_id, transactionDTO.id());
		long diffMillis = Math.abs(Duration.between(transactionDTO.timestamp(), actual.timestamp()).toMillis());
		long diffMillis2 = Math.abs(Duration.between(transactionDTO.timestamp(), actual2.timestamp()).toMillis());

		assertTrue(transactionDTO.id() == actual.id() && transactionDTO.id() == actual2.id());
		assertTrue(transactionDTO.senderId() == actual.senderId() && transactionDTO.senderId() == actual2.senderId());
		assertTrue(transactionDTO.receiverId() == actual.receiverId() && transactionDTO.receiverId() == actual2.receiverId());
		assertTrue(transactionDTO.amount().compareTo(actual.amount()) == 0 && transactionDTO.amount().compareTo(actual2.amount()) == 0);
		assertTrue(transactionDTO.currency().equals(actual.currency()) && transactionDTO.currency().equals(actual2.currency()));
		assertTrue(diffMillis < 1 && diffMillis2 < 1);

		assertThrows(TransactionNotFoundException.class, () -> {
			transactionService.getTransaction(username, account_id, 400L); 
		});

		assertThrows(TransactionNotFoundException.class, () -> {
			transactionService.getTransaction(username2, account2_id, 440L); 
		});

		assertThrows(InvalidUsernameException.class, () -> {
			transactionService.getTransactions(username2, account_id);
		});

		assertThrows(InvalidUsernameException.class, () -> {
			transactionService.getTransaction("user", account_id, transactionDTO.id());
		});

		assertThrows(AccountNotFoundException.class, () -> {
			transactionService.getTransaction(username, 99L, transactionDTO.id());
		});

		assertThrows(AccountNotFoundException.class, () -> {
			transactionService.getTransaction("user", 99L, transactionDTO.id());
		});

		assertThrows(AccountNotFoundException.class, () -> {
			transactionService.getTransactions("user", 99L);
		});

		assertThrows(AccountNotFoundException.class, () -> {
			transactionService.getTransactions(username, 99L);
		});

		AccountResponseDTO accountDTO3 = requestFactory.createDemoAccount(username2, "Account III", new BigDecimal("10.00"), Currency.USD);
		assertThrows(InvalidAccountIdException.class, () -> {
			transactionService.getTransaction(username2, accountDTO3.id(), transactionDTO.id()); 
		});

	}

	@Test
	void testConcurrencySufficient() {

		List<CompletableFuture<Void>> futures = new ArrayList<>();
		TransactionCreationDTO creationDTO = new TransactionCreationDTO(account2_id, new BigDecimal("10.00"), Currency.USD);

		// generate 50 CompletableFutures
		for (int i = 0; i < 50; i++) {
			CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
				try {
					transactionService.moneyTransfer(UUID.randomUUID().toString(), username, account_id, creationDTO);
				} catch (InsufficientFundsException e) {
					logger.error("ERROR: " + e.getMessage());
				}
			});
			futures.add(future);
		}

		CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
		accountRepository.flush();

		accountDTO = accountService.getAccount(username, account_id);
		accountDTO2 = accountService.getAccount(username2, account2_id);

		assertEquals(new BigDecimal("500.00"), accountDTO.balance());
		assertEquals(new BigDecimal("700.00"), accountDTO2.balance());

	}
	
	@Test
	void testConcurrencyInsufficient() {

		List<CompletableFuture<Void>> futures = new ArrayList<>();

		AtomicInteger successCount = new AtomicInteger(0);
		AtomicInteger failCount = new AtomicInteger(0);

		TransactionCreationDTO creationDTO = new TransactionCreationDTO(account2_id, new BigDecimal("30.00"), Currency.USD);

		for (int i = 0; i < 50; i++) {
			CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
				try {
					transactionService.moneyTransfer(UUID.randomUUID().toString(), username, account_id, creationDTO);
						
					successCount.incrementAndGet();
				} catch (InsufficientFundsException e) {
					logger.error("ERROR: " + e.getMessage());
					failCount.incrementAndGet();
				}
			});
			futures.add(future);
		}

		CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
		accountRepository.flush();

		accountDTO = accountService.getAccount(username, account_id);
		accountDTO2 = accountService.getAccount(username2, account2_id);

		assertEquals(new BigDecimal("10.00"), accountDTO.balance());
		assertEquals(new BigDecimal("1190.00"), accountDTO2.balance());
		assertEquals(33, successCount.get());
		assertEquals(17, failCount.get());

	}

	@Test
	void testAccountMapperMethods() {

		AccountResponseDTO accountDTO3 = accountMapper.toDTO(account);
		assertEquals(account.getName(), accountDTO3.name());
		assertEquals(account.getBalance(), accountDTO3.balance());
		assertEquals(account.getCurrency().toString(), accountDTO3.currency());
		assertEquals(account.getTransactions().size(), accountDTO3.transactions().size());
		assertEquals(account.getId(), accountDTO3.id());

		Long user3_id = account.getUserId();
		LedgerUser user3 = userRepository.findById(user3_id).orElseThrow(() -> new EntityNotFoundException("User " + user3_id + " not found."));
		assertEquals(accountDTO3.owner_username(), user3.getUsername());

		AccountCreationDTO creationDTO = new AccountCreationDTO("New Account", new BigDecimal("10.00"), Currency.USD);
		Account account3 = accountMapper.toAccount(username, creationDTO);

		assertEquals(creationDTO.name(), account3.getName());
		assertEquals(creationDTO.initialDeposit(), account3.getBalance());
		assertEquals(creationDTO.currency(), account3.getCurrency());

		AccountCreationDTO nonexistent = new AccountCreationDTO("Nonexistent User", new BigDecimal("0.00"), Currency.USD);
		assertThrows(UserNotFoundException.class, () -> {
			accountMapper.toAccount("nonexistent", nonexistent);
		});

	}

	@Test
	void testUserMapperMethods() {

		UserResponseDTO userDTO3 = userMapper.toDTO(user);
		assertEquals(user.getFirstName(), userDTO3.firstName());
		assertEquals(user.getLastName(), userDTO3.lastName());
		assertEquals(user.getAccounts().size(), userDTO3.accounts().size());
		assertTrue(user.getAccounts().contains(account) && userDTO3.accounts().contains(account.getInfo()));
		assertEquals(user.getId(), userDTO3.id());

		UserCreationDTO creationDTO = new UserCreationDTO("New", "User","owner3", "t", Role.USER);
		LedgerUser user3 = userMapper.toUser(creationDTO);

		assertEquals(creationDTO.firstName(), user3.getFirstName());
		assertEquals(creationDTO.lastName(), user3.getLastName());
	}

	@Test
	void testTransactionMapperMethods() {

		Transaction transaction = new Transaction(account2, account, new BigDecimal("800.00"), Currency.USD);
		TransactionResponseDTO transactionDTO = transactionMapper.toDTO(transaction);

		assertEquals(transaction.getId(), transactionDTO.id());
		assertEquals(transaction.getSenderId(), transactionDTO.senderId());
		assertEquals(transaction.getReceiverId(), transactionDTO.receiverId());
		assertEquals(transaction.getAmount(), transactionDTO.amount());
		assertEquals(transaction.getCurrency().toString(), transactionDTO.currency());
		assertEquals(transaction.getTimestamp(), transactionDTO.timestamp());
	}

	@Test
	void testDuplicateIdempotencyKeyException() {
	
		String idempotencyKey = UUID.randomUUID().toString();

		UserCreationDTO userCreationDTO = new UserCreationDTO("Idempotent", "User", "owner3", "i", Role.USER);
		userService.createUser(idempotencyKey, userCreationDTO);

		assertThrows(IdempotencyKeyAlreadyExistsException.class, () -> {
			userService.createUser(idempotencyKey, userCreationDTO);
		});

		AccountCreationDTO accountCreationDTO = new AccountCreationDTO("Idempotent Account", new BigDecimal("100.00"), Currency.USD);
		assertThrows(IdempotencyKeyAlreadyExistsException.class, () -> {
			accountService.createAccount(idempotencyKey, username, accountCreationDTO);
		});
		
		UserPatchDTO userPatchDTO = new UserPatchDTO(JsonNullable.of("Idempotent"), JsonNullable.undefined(), JsonNullable.undefined(), 
			JsonNullable.undefined());

		assertThrows(IdempotencyKeyAlreadyExistsException.class, () -> {
			userService.updateUser(idempotencyKey, username, userPatchDTO);
		});

		AccountPatchDTO accountPatchDTO = new AccountPatchDTO(JsonNullable.of("Idempotent Account"));
		assertThrows(IdempotencyKeyAlreadyExistsException.class, () -> {
			accountService.changeName(idempotencyKey, username, account_id, accountPatchDTO);
		});

		TransactionCreationDTO transactionCreationDTO = new TransactionCreationDTO(account2_id, new BigDecimal("50.00"), Currency.USD);
		assertThrows(IdempotencyKeyAlreadyExistsException.class, () -> {
			transactionService.moneyTransfer(idempotencyKey, username, account_id, transactionCreationDTO);
		});
	}

}
