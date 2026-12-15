package com.github.wcordor.ledger;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.openapitools.jackson.nullable.JsonNullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.github.wcordor.ledger.controller.AccountController;
import com.github.wcordor.ledger.controller.TransactionController;
import com.github.wcordor.ledger.controller.UserController;
import com.github.wcordor.ledger.dtos.accountDTO.AccountCreationDTO;
import com.github.wcordor.ledger.dtos.accountDTO.AccountPatchDTO;
import com.github.wcordor.ledger.dtos.accountDTO.AccountResponseDTO;
import com.github.wcordor.ledger.dtos.transactionDTO.TransactionCreationDTO;
import com.github.wcordor.ledger.dtos.transactionDTO.TransactionResponseDTO;
import com.github.wcordor.ledger.dtos.userDTO.UserCreationDTO;
import com.github.wcordor.ledger.dtos.userDTO.UserPatchDTO;
import com.github.wcordor.ledger.dtos.userDTO.UserResponseDTO;
import com.github.wcordor.ledger.exception.AccountDeletionFailureException;
import com.github.wcordor.ledger.exception.AccountNotFoundException;
import com.github.wcordor.ledger.exception.IdempotencyKeyAlreadyExistsException;
import com.github.wcordor.ledger.exception.InsufficientFundsException;
import com.github.wcordor.ledger.exception.InvalidAccountIdException;
import com.github.wcordor.ledger.exception.InvalidTransferException;
import com.github.wcordor.ledger.exception.InvalidUsernameException;
import com.github.wcordor.ledger.exception.NullPatchFieldException;
import com.github.wcordor.ledger.exception.TransactionNotFoundException;
import com.github.wcordor.ledger.exception.UserDeletionFailureException;
import com.github.wcordor.ledger.exception.UserNotFoundException;
import com.github.wcordor.ledger.service.AccountService;
import com.github.wcordor.ledger.service.TransactionService;
import com.github.wcordor.ledger.service.UserService;

import jakarta.persistence.EntityNotFoundException;
import tools.jackson.databind.ObjectMapper;

@WebMvcTest({UserController.class, AccountController.class, TransactionController.class})
@Import(SecurityConfig.class)
@AutoConfigureRestTestClient
class LedgerControllerTests {

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private AccountService accountService;

    @MockitoBean
    private TransactionService transactionService;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void testUserGetRequest_All() throws Exception {

        List<String> mockUsers = new ArrayList<String>(List.of("Mock User 1", "Mock User 2"));
        when(userService.getAll()).thenReturn(mockUsers);

        mockMvc.perform(get("/admin")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/admin").with(user("user").roles("USER")))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/admin").with(user("admin").roles("ADMIN")))
            .andExpect(status().isOk()).andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$[0]").value("Mock User 1"))
            .andExpect(jsonPath("$[1]").value("Mock User 2"));
        
    }

    @Test
    void testUserGetRequest_Single() throws Exception {

        List<String> mockAccounts = new ArrayList<String>(List.of("Account 1 information", "Account 2 information"));
        UserResponseDTO mockUser = new UserResponseDTO("Mock", "GET", "get", mockAccounts, 1L);

        when(userService.getUser(eq("user"))).thenReturn(mockUser);
        
        mockMvc.perform(get("/users/user")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/users/user").with(user("user2").roles("USER")))
            .andExpect(status().isForbidden());
        
        mockMvc.perform(get("/users/user").with(user("user").roles("USER")))
            .andExpect(status().isOk()).andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("firstName").value("Mock"))
            .andExpect(jsonPath("lastName").value("GET"))
            .andExpect(jsonPath("username").value("get"))
            .andExpect(jsonPath("accounts").value(mockAccounts))
            .andExpect(jsonPath("id").value(1L));
        
        mockMvc.perform(get("/users/user").with(user("admin").roles("ADMIN")))
            .andExpect(status().isOk()).andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("firstName").value("Mock"))
            .andExpect(jsonPath("lastName").value("GET"))
            .andExpect(jsonPath("username").value("get"))
            .andExpect(jsonPath("accounts").value(mockAccounts))
            .andExpect(jsonPath("id").value(1L));

        when(userService.getUser(eq("not_real"))).thenThrow(new UserNotFoundException("not_real"));

        mockMvc.perform(get("/users/not_real")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/users/not_real").with(user("user").roles("USER")))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/users/not_real").with(user("admin").roles("ADMIN")))
            .andExpect(status().isNotFound()).andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
            .andExpect(result -> assertTrue(result.getResolvedException() instanceof UserNotFoundException));

    }

    @Test
    void testUserPostRequest() throws Exception {

        UserResponseDTO mockDTO = new UserResponseDTO("Mock", "POST", "mockuser", null, 3L);        
        UserCreationDTO mockBody = new UserCreationDTO("Mock", "Body", "mockuser", "mockpassword", Role.USER);

        when(userService.createUser(eq("key"), any(UserCreationDTO.class))).thenReturn(mockDTO);

        mockMvc.perform(post("/admin").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/admin").with(user("user").roles("USER")).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(post("/admin").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key")).andExpect(status().isCreated())
            .andExpect(jsonPath("firstName").value("Mock")).andExpect(jsonPath("lastName").value("POST"))
            .andExpect(jsonPath("username").value("mockuser")).andExpect(jsonPath("accounts").isEmpty())
            .andExpect(jsonPath("id").value(3L));

        when(userService.createUser(eq("key"), any(UserCreationDTO.class)))
            .thenThrow(new IdempotencyKeyAlreadyExistsException());

        mockMvc.perform(post("/admin").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/admin").with(user("user").roles("USER")).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(post("/admin").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key")).andExpect(status().isConflict())
            .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
            .andExpect(result -> assertTrue(result.getResolvedException() instanceof IdempotencyKeyAlreadyExistsException));

    }

    @Test
    void testBadUserPostRequests() throws Exception {
        
        String firstNameInvalid = "First name must not be blank.";
        String lastNameInvalid = "Last name must not be blank.";
        String usernameInvalid = "Username must not be blank.";
        String passwordInvalid = "Password must not be blank.";
        String roleInvalid = "Role must not be blank.";

        mockMvc.perform(post("/admin").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UserCreationDTO(null, "lastName", "username", "password", Role.USER)))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(firstNameInvalid));

        mockMvc.perform(post("/admin").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UserCreationDTO(" ", "lastName", "username", "password", Role.USER)))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(firstNameInvalid));

        mockMvc.perform(post("/admin").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UserCreationDTO("firstName", null, "username", "password", Role.USER)))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(lastNameInvalid));

        mockMvc.perform(post("/admin").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UserCreationDTO("firstName", " ", "username", "password", Role.USER)))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(lastNameInvalid));
        
        mockMvc.perform(post("/admin").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UserCreationDTO("firstName", "lastName", null, "password", Role.USER)))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(usernameInvalid));

        mockMvc.perform(post("/admin").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UserCreationDTO("firstName", "lastName", " ", "password", Role.USER)))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(usernameInvalid));

        mockMvc.perform(post("/admin").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UserCreationDTO("firstName", "lastName", "username", null, Role.USER)))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(passwordInvalid));

        mockMvc.perform(post("/admin").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UserCreationDTO("firstName", "lastName", "username", " ", Role.USER)))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(passwordInvalid));

        mockMvc.perform(post("/admin").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UserCreationDTO("firstName", "lastName", "username", "password", null)))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(roleInvalid));

        mockMvc.perform(post("/admin").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UserCreationDTO("firstName", "lastName", "username", "password", null)))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(roleInvalid));

        mockMvc.perform(post("/admin").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UserCreationDTO(null, null, null, null, null)))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest())
            .andExpect(result -> {
                String responseBody = result.getResponse().getContentAsString();
                assertTrue(responseBody.contains(firstNameInvalid) && responseBody.contains(lastNameInvalid) && responseBody.contains(usernameInvalid)
                    && responseBody.contains(passwordInvalid) && responseBody.contains(roleInvalid));
            });

        mockMvc.perform(post("/admin").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UserCreationDTO(" ", " ", " ", " ", null)))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest())
            .andExpect(result -> {
                String responseBody = result.getResponse().getContentAsString();
                assertTrue(responseBody.contains(firstNameInvalid) && responseBody.contains(lastNameInvalid) && responseBody.contains(usernameInvalid)
                    && responseBody.contains(passwordInvalid) && responseBody.contains(roleInvalid));
            });
    }

    @Test
    void testUserPutRequest() throws Exception {

        List<String> mockAccounts = new ArrayList<String>(List.of("Account information"));
        UserResponseDTO mockDTO = new UserResponseDTO("Mock", "PUT", "replace",  mockAccounts, 3L);

        UserCreationDTO mockBody = new UserCreationDTO("Mock", "Body", "mockuser", "mockpassword", Role.USER);

        when(userService.replaceUser(eq("replace"), any(UserCreationDTO.class))).thenReturn(mockDTO);

        mockMvc.perform(put("/admin/replace").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(put("/admin/replace").with(user("user").roles("USER")).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(put("/admin/replace").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(mockBody))).andExpect(status().isOk())
            .andExpect(jsonPath("firstName").value("Mock")).andExpect(jsonPath("lastName").value("PUT"))
            .andExpect(jsonPath("username").value("replace")).andExpect(jsonPath("accounts").value(mockAccounts))
            .andExpect(jsonPath("id").value(3L));

        when(userService.replaceUser(eq("not_real"), any(UserCreationDTO.class))).thenThrow(new UserNotFoundException("not_real"));

        mockMvc.perform(put("/admin/not_real").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(put("/admin/not_real").with(user("user").roles("USER")).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(put("/admin/not_real").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(mockBody))).andExpect(status().isNotFound())
            .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
            .andExpect(result -> assertTrue(result.getResolvedException() instanceof UserNotFoundException));
    }

    @Test
    void testBadUserPutRequests() throws Exception{

        String firstNameInvalid = "First name must not be blank.";
        String lastNameInvalid = "Last name must not be blank.";
        String usernameInvalid = "Username must not be blank.";
        String passwordInvalid = "Password must not be blank.";
        String roleInvalid = "Role must not be blank.";

        mockMvc.perform(put("/admin/badrequest").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UserCreationDTO(null, "lastName", "username", "password", Role.USER)))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(firstNameInvalid));

        mockMvc.perform(put("/admin/badrequest").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UserCreationDTO(" ", "lastName", "username", "password", Role.USER)))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(firstNameInvalid));

        mockMvc.perform(put("/admin/badrequest").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UserCreationDTO("firstName", null, "username", "password", Role.USER)))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(lastNameInvalid));

        mockMvc.perform(put("/admin/badrequest").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UserCreationDTO("firstName", " ", "username", "password", Role.USER)))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(lastNameInvalid));
        
        mockMvc.perform(put("/admin/badrequest").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UserCreationDTO("firstName", "lastName", null, "password", Role.USER)))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(usernameInvalid));

        mockMvc.perform(put("/admin/badrequest").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UserCreationDTO("firstName", "lastName", " ", "password", Role.USER)))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(usernameInvalid));

        mockMvc.perform(put("/admin/badrequest").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UserCreationDTO("firstName", "lastName", "username", null, Role.USER)))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(passwordInvalid));

        mockMvc.perform(put("/admin/badrequest").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UserCreationDTO("firstName", "lastName", "username", " ", Role.USER)))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(passwordInvalid));

        mockMvc.perform(put("/admin/badrequest").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UserCreationDTO("firstName", "lastName", "username", "password", null)))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(roleInvalid));

        mockMvc.perform(put("/admin/badrequest").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UserCreationDTO("firstName", "lastName", "username", "password", null)))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(roleInvalid));

        mockMvc.perform(put("/admin/badrequest").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UserCreationDTO(null, null, null, null, null)))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest())
            .andExpect(result -> {
                String responseBody = result.getResponse().getContentAsString();
                assertTrue(responseBody.contains(firstNameInvalid) && responseBody.contains(lastNameInvalid) && responseBody.contains(usernameInvalid)
                    && responseBody.contains(passwordInvalid) && responseBody.contains(roleInvalid));
            });

        mockMvc.perform(put("/admin/badrequest").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new UserCreationDTO(" ", " ", " ", " ", null)))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest())
            .andExpect(result -> {
                String responseBody = result.getResponse().getContentAsString();
                assertTrue(responseBody.contains(firstNameInvalid) && responseBody.contains(lastNameInvalid) && responseBody.contains(usernameInvalid)
                    && responseBody.contains(passwordInvalid) && responseBody.contains(roleInvalid));
            });
    }

    @Test
    void testUserPatchRequest() throws Exception {

        List<String> accounts = new ArrayList<>(List.of("Account 1"));
        UserResponseDTO mockDTO = new UserResponseDTO("Mock", "PATCH", "patchuser", accounts, 5L);

        UserPatchDTO mockBody = new UserPatchDTO(JsonNullable.of("Mock"), JsonNullable.of("Body"), JsonNullable.of("mockuser"),
            JsonNullable.of("mockpassword"));
       
        when(userService.updateUser(eq("key"), eq("patchuser"), any(UserPatchDTO.class)))
            .thenReturn(mockDTO);

        mockMvc.perform(patch("/users/patchuser").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/users/patchuser").with(user("not_patchuser").roles("USER")).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(patch("/users/patchuser").with(user("patchuser").roles("USER")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key")).andExpect(status().isOk())
            .andExpect(jsonPath("firstName").value("Mock")).andExpect(jsonPath("lastName").value("PATCH"))
            .andExpect(jsonPath("username").value("patchuser")).andExpect(jsonPath("accounts").value(accounts))
            .andExpect(jsonPath("id").value(5L));

        mockMvc.perform(patch("/users/patchuser").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key")).andExpect(status().isForbidden());

        when(userService.updateUser(eq("key"), eq("same_key"), any(UserPatchDTO.class)))
            .thenThrow(new IdempotencyKeyAlreadyExistsException());

        mockMvc.perform(patch("/users/same_key").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/users/same_key").with(user("not_same_key").roles("USER")).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(patch("/users/same_key").with(user("same_key").roles("USER")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key")).andExpect(status().isConflict())
            .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
            .andExpect(result -> assertTrue(result.getResolvedException() instanceof IdempotencyKeyAlreadyExistsException));

        mockMvc.perform(patch("/users/same_key").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key")).andExpect(status().isForbidden());

        when(userService.updateUser(eq("key"), eq("not_found"), any(UserPatchDTO.class))).thenThrow(new UserNotFoundException("not_found"));

        mockMvc.perform(patch("/users/not_found").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/users/not_found").with(user("not_not_found").roles("USER")).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(patch("/users/not_found").with(user("not_found").roles("USER")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key")).andExpect(status().isNotFound())
            .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
            .andExpect(result -> assertTrue(result.getResolvedException() instanceof UserNotFoundException));

        mockMvc.perform(patch("/users/not_found").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key")).andExpect(status().isForbidden());

        when(userService.updateUser(eq("key"), eq("null_field"), any(UserPatchDTO.class))).thenThrow(new NullPatchFieldException());

        mockMvc.perform(patch("/users/null_field").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/users/null_field").with(user("not_null_field").roles("USER")).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(patch("/users/null_field").with(user("null_field").roles("USER")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key")).andExpect(status().isConflict())
            .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
            .andExpect(result -> assertTrue(result.getResolvedException() instanceof NullPatchFieldException));

        mockMvc.perform(patch("/users/null_field").with(user("admin").roles("ADMIN")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key")).andExpect(status().isForbidden());
    }

    @Test
    void testUserDeleteRequest() throws Exception {

        mockMvc.perform(delete("/admin/user").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/admin/user").with(user("not_remove").roles("USER")).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(delete("/admin/user").with(user("user").roles("USER")).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(delete("/admin/user").with(user("admin").roles("ADMIN")).with(csrf())).andExpect(status().isNoContent());

        Mockito.doThrow(new UserDeletionFailureException()).when(userService).deleteUser(eq("user"));

        mockMvc.perform(delete("/admin/user").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/admin/user").with(user("not_remove").roles("USER")).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(delete("/admin/user").with(user("user").roles("USER")).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(delete("/admin/user").with(user("admin").roles("ADMIN")).with(csrf())).andExpect(status().isConflict());

        Mockito.doThrow(new UserNotFoundException("not_found")).when(userService).deleteUser(eq("not_found"));

        mockMvc.perform(delete("/admin/not_found").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/admin/not_found").with(user("not_not_found").roles("USER")).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(delete("/admin/not_found").with(user("not_found").roles("USER")).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(delete("/admin/not_found").with(user("admin").roles("ADMIN")).with(csrf())).andExpect(status().isNotFound());
    }

    @Test
    void testAccountGetRequest_All() throws Exception {

        List<String> mockAccounts = new ArrayList<>(List.of("Mock Account 1", "Mock Account 2"));
        when(accountService.getAccounts("user")).thenReturn(mockAccounts);

        mockMvc.perform(get("/accounts/user")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/accounts/user").with(user("not_user").roles("USER"))).andExpect(status().isForbidden());
        mockMvc.perform(get("/accounts/user").with(user("user").roles("USER"))).andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$[0]").value("Mock Account 1"))
            .andExpect(jsonPath("$[1]").value("Mock Account 2"));
        mockMvc.perform(get("/accounts/user").with(user("admin").roles("ADMIN"))).andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$[0]").value("Mock Account 1"))
            .andExpect(jsonPath("$[1]").value("Mock Account 2"));

        when(accountService.getAccounts("not_found")).thenThrow(new UserNotFoundException("not_found"));

        mockMvc.perform(get("/accounts/not_found")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/accounts/not_found").with(user("not_user").roles("USER"))).andExpect(status().isForbidden());
        mockMvc.perform(get("/accounts/not_found").with(user("not_found").roles("USER"))).andExpect(status().isNotFound())
            .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
            .andExpect(result -> assertTrue(result.getResolvedException() instanceof UserNotFoundException));
        mockMvc.perform(get("/accounts/not_found").with(user("admin").roles("ADMIN"))).andExpect(status().isNotFound())
            .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
            .andExpect(result -> assertTrue(result.getResolvedException() instanceof UserNotFoundException));
    }

    @Test
    void testAccountGetRequest_Single() throws Exception {

        List<String> mockTransactions = new ArrayList<>(List.of("Mock Transaction 1", "Mock Transaction 2"));
        AccountResponseDTO mockDTO = new AccountResponseDTO("GET", new BigDecimal("1000.00"),
            "USD", "user", mockTransactions, 5L);

        when(accountService.getAccount(eq("user"), eq(5L))).thenReturn(mockDTO);

        mockMvc.perform(get("/accounts/user/5")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/accounts/user/5").with(user("not_user").roles("USER"))).andExpect(status().isForbidden());
        mockMvc.perform(get("/accounts/user/5").with(user("user").roles("USER"))).andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("name").value("GET"))
            .andExpect(jsonPath("balance").value(new BigDecimal("1000.0")))
            .andExpect(jsonPath("currency").value("USD"))
            .andExpect(jsonPath("owner_username").value("user"))
            .andExpect(jsonPath("transactions").value(mockTransactions))
            .andExpect(jsonPath("id").value(5L));
            
        when(accountService.getAccount(eq("user"), eq(89L))).thenThrow(new AccountNotFoundException(89L));

        mockMvc.perform(get("/accounts/user/89").with(user("user").roles("USER"))).andExpect(status().isNotFound())
            .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
            .andExpect(result -> assertTrue(result.getResolvedException() instanceof AccountNotFoundException));

        when(accountService.getAccount(eq("user"), eq(150L))).thenThrow(new InvalidUsernameException());

        mockMvc.perform(get("/accounts/user/150").with(user("user").roles("USER"))).andExpect(status().isForbidden())
            .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
            .andExpect(result -> assertTrue(result.getResolvedException() instanceof InvalidUsernameException));
    }

    @Test
    void testAccountPostRequest() throws Exception {

        AccountResponseDTO mockDTO = new AccountResponseDTO("POST", new BigDecimal("250.00"), "EUR",
            "mockuser", null, 63L);

        when(accountService.createAccount(eq("key"), eq("user"), any(AccountCreationDTO.class)))
            .thenReturn(mockDTO);

        AccountCreationDTO mockBody 
            = new AccountCreationDTO("Mock Body", new BigDecimal("0"), "MOCK");

        mockMvc.perform(post("/accounts/user").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/accounts/user").with(user("not_user").roles("USER")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key")).andExpect(status().isForbidden());

        mockMvc.perform(post("/accounts/user").with(user("user").roles("USER")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key")).andExpect(status().isCreated())
            .andExpect(jsonPath("name").value("POST")).andExpect(jsonPath("balance").value(new BigDecimal("250.0")))
            .andExpect(jsonPath("currency").value("EUR")).andExpect(jsonPath("owner_username").value("mockuser"))
            .andExpect(jsonPath("transactions").isEmpty()).andExpect(jsonPath("id").value(63L));

        when(accountService.createAccount(eq("key"), eq("same_key"), any(AccountCreationDTO.class)))
            .thenThrow(new IdempotencyKeyAlreadyExistsException());

        mockMvc.perform(post("/accounts/same_key").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/accounts/same_key").with(user("not_same_key").roles("USER")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key")).andExpect(status().isForbidden());
        
        mockMvc.perform(post("/accounts/same_key").with(user("same_key").roles("USER")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key")).andExpect(status().isConflict())
            .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
            .andExpect(result -> assertTrue(result.getResolvedException() instanceof IdempotencyKeyAlreadyExistsException));
    }

    @Test
    void testBadAccountPostRequests() throws Exception {
        
        String blankName = "Account name must not be blank.";
        String nullInitialDeposit = "Initial deposit must not be null.";
        String blankCurrency = "Please add currency.";
        String negativeDeposit = "Initial deposit cannot be negative.";

        mockMvc.perform(post("/accounts/user").with(user("user").roles("USER")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new AccountCreationDTO(null, new BigDecimal("10.00"), "USD")))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(blankName));

        mockMvc.perform(post("/accounts/user").with(user("user").roles("USER")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new AccountCreationDTO(" ", new BigDecimal("10.00"), "USD")))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(blankName));

        mockMvc.perform(post("/accounts/user").with(user("user").roles("USER")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new AccountCreationDTO("Mock Body", null, "USD")))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(nullInitialDeposit));

        mockMvc.perform(post("/accounts/user").with(user("user").roles("USER")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new AccountCreationDTO("Mock Body", new BigDecimal("-10.00"), "USD")))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(negativeDeposit));

        mockMvc.perform(post("/accounts/user").with(user("user").roles("USER")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new AccountCreationDTO("Mock Body", new BigDecimal("10.00"), null)))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(blankCurrency));

        mockMvc.perform(post("/accounts/user").with(user("user").roles("USER")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new AccountCreationDTO("Mock Body", new BigDecimal("10.00"), " ")))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(blankCurrency));

        mockMvc.perform(post("/accounts/user").with(user("user").roles("USER")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new AccountCreationDTO(null, null, null)))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest())
            .andExpect(result -> {
                String responseBody = result.getResponse().getContentAsString();
                assertTrue(responseBody.contains(blankName) && responseBody.contains(nullInitialDeposit)
                    && responseBody.contains(blankCurrency));
            });
    }

    @Test
    void testAccountPatchRequest() throws Exception {

        List<String> mockTransactions = new ArrayList<>(List.of("Mock Transaction 1", "Mock Transaction 2"));
        AccountResponseDTO mockDTO = new AccountResponseDTO("PATCH", new BigDecimal("250.00"), "EUR",
            "mockuser", mockTransactions, 544L);

        when(accountService.changeName(eq("key"), eq("user"), eq(544L), any(AccountPatchDTO.class))).thenReturn(mockDTO);

        AccountPatchDTO mockBody = new AccountPatchDTO(JsonNullable.of("mock_body"));

        mockMvc.perform(patch("/accounts/user/544").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/accounts/user/544").with(user("not_user").roles("USER")).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(patch("/accounts/user/544").with(user("user").roles("USER")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key")).andExpect(status().isOk())
            .andExpect(jsonPath("name").value("PATCH")).andExpect(jsonPath("balance").value(new BigDecimal("250.0")))
            .andExpect(jsonPath("currency").value("EUR")).andExpect(jsonPath("transactions").value(mockTransactions))
            .andExpect(jsonPath("owner_username").value("mockuser")).andExpect(jsonPath("id").value(544L));

        mockMvc.perform(patch("/accounts/user/544").with(user("admin").roles("ADMIN"))).andExpect(status().isForbidden());
        
        when(accountService.changeName(eq("key"), eq("user"), eq(89L), any(AccountPatchDTO.class)))
            .thenThrow(new AccountNotFoundException(89L));

        mockMvc.perform(patch("/accounts/user/89").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/accounts/user/89").with(user("not_user").roles("USER")).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(patch("/accounts/user/89").with(user("admin").roles("ADMIN")).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(patch("/accounts/user/89").with(user("user").roles("USER")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key")).andExpect(status().isNotFound())
            .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
            .andExpect(result -> assertTrue(result.getResolvedException() instanceof AccountNotFoundException));

        when(accountService.changeName(eq("key"), eq("user"), eq(22L), any(AccountPatchDTO.class)))
            .thenThrow(new IdempotencyKeyAlreadyExistsException());

        mockMvc.perform(patch("/accounts/user/22").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/accounts/user/22").with(user("not_user").roles("USER")).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(patch("/accounts/user/89").with(user("admin").roles("ADMIN")).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(patch("/accounts/user/22").with(user("user").roles("USER")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key")).andExpect(status().isConflict())
            .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
            .andExpect(result -> assertTrue(result.getResolvedException() instanceof IdempotencyKeyAlreadyExistsException));

        when(accountService.changeName(eq("key"), eq("user"), eq(222L), any(AccountPatchDTO.class)))
            .thenThrow(new NullPatchFieldException());

        mockMvc.perform(patch("/accounts/user/222").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/accounts/user/222").with(user("not_user").roles("USER")).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(patch("/accounts/user/222").with(user("admin").roles("ADMIN")).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(patch("/accounts/user/222").with(user("user").roles("USER")).with(csrf()).contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key")).andExpect(status().isConflict())
            .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
            .andExpect(result -> assertTrue(result.getResolvedException() instanceof NullPatchFieldException));
    }

    @Test
    void testAccountDeleteRequest() throws Exception {

        mockMvc.perform(delete("/admin/34/remove").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/admin/34/remove").with(user("not_user").roles("USER")).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(delete("/admin/34/remove").with(user("user").roles("USER")).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(delete("/admin/34/remove").with(user("admin").roles("ADMIN")).with(csrf())).andExpect(status().isNoContent());

        Mockito.doThrow(new AccountDeletionFailureException(48L)).when(accountService)
            .deleteAccount(eq(48L));

        mockMvc.perform(delete("/admin/48/remove").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/admin/48/remove").with(user("not_user").roles("USER")).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(delete("/admin/48/remove").with(user("user").roles("USER")).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(delete("/admin/48/remove").with(user("admin").roles("ADMIN")).with(csrf())).andExpect(status().isConflict())
            .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
            .andExpect(result -> assertTrue(result.getResolvedException() instanceof AccountDeletionFailureException));
        
        Mockito.doThrow(new AccountNotFoundException(91L)).when(accountService)
            .deleteAccount(eq(91L));

        mockMvc.perform(delete("/admin/91/remove").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/admin/91/remove").with(user("not_user").roles("USER")).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(delete("/admin/91/remove").with(user("user").roles("USER")).with(csrf())).andExpect(status().isForbidden());
        mockMvc.perform(delete("/admin/91/remove").with(user("admin").roles("ADMIN")).with(csrf())).andExpect(status().isNotFound())
            .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
            .andExpect(result -> assertTrue(result.getResolvedException() instanceof AccountNotFoundException));
    }

     @Test
    void testTransactionGetRequest_All() throws Exception {

        List<String> mockTransactions = new ArrayList<>(List.of("Mock Transaction 1", "Mock Transaction 2"));
        when(transactionService.getTransactions(eq("user"), eq(5L))).thenReturn(mockTransactions);

        mockMvc.perform(get("/transactions/user/5")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/transactions/user/5").with(user("not_user").roles("USER"))).andExpect(status().isForbidden());
        mockMvc.perform(get("/transactions/user/5").with(user("user").roles("USER"))).andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$[0]").value("Mock Transaction 1"))
            .andExpect(jsonPath("$[1]").value("Mock Transaction 2"));

        mockMvc.perform(get("/transactions/user/5").with(user("admin").roles("ADMIN"))).andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("$[0]").value("Mock Transaction 1"))
            .andExpect(jsonPath("$[1]").value("Mock Transaction 2"));

        when(transactionService.getTransactions("user", 122L))
            .thenThrow(new AccountNotFoundException(122L));

        mockMvc.perform(get("/transactions/user/122").with(user("user").roles("USER"))).andExpect(status().isNotFound())
            .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
            .andExpect(result -> assertTrue(result.getResolvedException() instanceof AccountNotFoundException));

        when(transactionService.getTransactions("user", 123L))
            .thenThrow(new InvalidUsernameException());

        mockMvc.perform(get("/transactions/user/123").with(user("user").roles("USER"))).andExpect(status().isForbidden())
            .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
            .andExpect(result -> assertTrue(result.getResolvedException() instanceof InvalidUsernameException));
    }

    @Test
    void testTransactionGetRequest_Single() throws Exception {

        Instant timestamp = Instant.now();
        TransactionResponseDTO mockDTO = new TransactionResponseDTO(17L, 8L, new BigDecimal("100.00"),
            "USD", timestamp, 45L);

        when(transactionService.getTransaction(eq("user"), eq(17L), eq(45L))).thenReturn(mockDTO);

        mockMvc.perform(get("/transactions/user/17/45")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/transactions/user/17/45").with(user("not_user").roles("USER"))).andExpect(status().isForbidden());
        mockMvc.perform(get("/transactions/user/17/45").with(user("user").roles("USER"))).andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("senderId").value(17L))
            .andExpect(jsonPath("receiverId").value(8L))
            .andExpect(jsonPath("amount").value(new BigDecimal("100.0")))
            .andExpect(jsonPath("currency").value("USD"))
            .andExpect(jsonPath("timestamp").value(timestamp.toString()))
            .andExpect(jsonPath("id").value(45L));
        
        mockMvc.perform(get("/transactions/user/17/45").with(user("admin").roles("ADMIN"))).andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON))
            .andExpect(jsonPath("senderId").value(17L))
            .andExpect(jsonPath("receiverId").value(8L))
            .andExpect(jsonPath("amount").value(new BigDecimal("100.0")))
            .andExpect(jsonPath("currency").value("USD"))
            .andExpect(jsonPath("timestamp").value(timestamp.toString()))
            .andExpect(jsonPath("id").value(45L));
            
        when(transactionService.getTransaction(eq("user"), eq(13L), eq(33L)))
            .thenThrow(new AccountNotFoundException(13L));

        mockMvc.perform(get("/transactions/user/13/33")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/transactions/user/13/33").with(user("not_user").roles("USER"))).andExpect(status().isForbidden());
        mockMvc.perform(get("/transactions/user/13/33").with(user("user").roles("USER"))).andExpect(status().isNotFound())
            .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
            .andExpect(result -> assertTrue(result.getResolvedException() instanceof AccountNotFoundException));

        when(transactionService.getTransaction(eq("user"), eq(86L), eq(257L)))
            .thenThrow(new TransactionNotFoundException(257L));

        mockMvc.perform(get("/transactions/user/86/257")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/transactions/user/86/257").with(user("not_user").roles("USER"))).andExpect(status().isForbidden());
        mockMvc.perform(get("/transactions/user/86/257").with(user("user").roles("USER"))).andExpect(status().isNotFound())
            .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
            .andExpect(result -> assertTrue(result.getResolvedException() instanceof TransactionNotFoundException));

        when(transactionService.getTransaction(eq("user"), eq(14L), eq(38L)))
            .thenThrow(new InvalidUsernameException());

        mockMvc.perform(get("/transactions/user/14/38")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/transactions/user/14/38").with(user("not_user").roles("USER"))).andExpect(status().isForbidden());
        mockMvc.perform(get("/transactions/user/14/38").with(user("user").roles("USER"))).andExpect(status().isForbidden())
            .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
            .andExpect(result -> assertTrue(result.getResolvedException() instanceof InvalidUsernameException));

        when(transactionService.getTransaction(eq("user"), eq(1L), eq(2L)))
            .thenThrow(new InvalidAccountIdException(2L));

        mockMvc.perform(get("/transactions/user/1/2")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/transactions/user/1/2").with(user("not_user").roles("USER"))).andExpect(status().isForbidden());
        mockMvc.perform(get("/transactions/user/1/2").with(user("user").roles("USER"))).andExpect(status().isForbidden())
            .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
            .andExpect(result -> assertTrue(result.getResolvedException() instanceof InvalidAccountIdException));
    }

    @Test
    void testTransactionPostRequest() throws Exception {

        Instant timestamp = Instant.now();
        TransactionResponseDTO mockDTO = new TransactionResponseDTO(25L, 26L, new BigDecimal("250.00"),
            "USD", timestamp, 88L);

        when(transactionService.moneyTransfer(eq("key"), eq("user"), eq(25L), any(TransactionCreationDTO.class)))
            .thenReturn(mockDTO);

        TransactionCreationDTO mockBody 
            = new TransactionCreationDTO(1111L, new BigDecimal("1.00"), "MOCK");

        mockMvc.perform(post("/transactions/user/25/money-transfer").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/transactions/user/25/money-transfer").with(user("not_user").roles("USER")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(mockBody))
            .header("Idempotency-Key", "key")).andExpect(status().isForbidden());
        
        mockMvc.perform(post("/transactions/user/25/money-transfer").with(user("user").roles("USER")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(mockBody))
            .header("Idempotency-Key", "key")).andExpect(status().isCreated())
            .andExpect(jsonPath("senderId").value(25L)).andExpect(jsonPath("receiverId").value(26L))
            .andExpect(jsonPath("amount").value(new BigDecimal("250.0"))).andExpect(jsonPath("currency").value("USD"))
            .andExpect(jsonPath("timestamp").value(timestamp.toString())).andExpect(jsonPath("id").value(88L));

        mockMvc.perform(post("/transactions/user/25/money-transfer").with(user("admin").roles("ADMIN")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(mockBody))
            .header("Idempotency-Key", "key")).andExpect(status().isForbidden());
        
        when(transactionService.moneyTransfer(eq("key"), eq("user"), eq(38L), any(TransactionCreationDTO.class)))
            .thenThrow(new IdempotencyKeyAlreadyExistsException());

        mockMvc.perform(post("/transactions/user/38/money-transfer").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/transactions/user/38/money-transfer").with(user("not_user").roles("USER")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key"))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/transactions/user/38/money-transfer").with(user("admin").roles("ADMIN")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key"))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/transactions/user/38/money-transfer").with(user("user").roles("USER")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key"))
            .andExpect(status().isConflict()).andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
            .andExpect(result -> assertTrue(result.getResolvedException() instanceof IdempotencyKeyAlreadyExistsException));

        when(transactionService.moneyTransfer(eq("key"), eq("user"), eq(83L), any(TransactionCreationDTO.class)))
            .thenThrow(new InvalidTransferException());

        mockMvc.perform(post("/transactions/user/83/money-transfer").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/transactions/user/83/money-transfer").with(user("not_user").roles("USER")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key"))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/transactions/user/83/money-transfer").with(user("admin").roles("ADMIN")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key"))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/transactions/user/83/money-transfer").with(user("user").roles("USER")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key"))
            .andExpect(status().isConflict()).andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
            .andExpect(result -> assertTrue(result.getResolvedException() instanceof InvalidTransferException));

        when(transactionService.moneyTransfer(eq("key"), eq("user"), eq(549L), any(TransactionCreationDTO.class)))
            .thenThrow(new AccountNotFoundException(549L));

        mockMvc.perform(post("/transactions/user/549/money-transfer").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/transactions/user/549/money-transfer").with(user("not_user").roles("USER")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key"))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/transactions/user/549/money-transfer").with(user("admin").roles("ADMIN")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key"))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/transactions/user/549/money-transfer").with(user("user").roles("USER")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key"))
            .andExpect(status().isNotFound()).andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
            .andExpect(result -> assertTrue(result.getResolvedException() instanceof AccountNotFoundException));

        when(transactionService.moneyTransfer(eq("key"), eq("user"), eq(2L), any(TransactionCreationDTO.class)))
            .thenThrow(new EntityNotFoundException("Account " + mockBody.receiverId() + " not found."));

        mockMvc.perform(post("/transactions/user/2/money-transfer").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/transactions/user/2/money-transfer").with(user("not_user").roles("USER")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key"))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/transactions/user/2/money-transfer").with(user("admin").roles("ADMIN")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key"))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/transactions/user/2/money-transfer").with(user("user").roles("USER")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key"))
            .andExpect(status().isNotFound()).andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
            .andExpect(result -> assertTrue(result.getResolvedException() instanceof EntityNotFoundException));

        when(transactionService.moneyTransfer(eq("key"), eq("user"), eq(101L), any(TransactionCreationDTO.class)))
            .thenThrow(new InsufficientFundsException());

        mockMvc.perform(post("/transactions/user/101/money-transfer").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/transactions/user/101/money-transfer").with(user("not_user").roles("USER")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key"))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/transactions/user/101/money-transfer").with(user("admin").roles("ADMIN")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key"))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/transactions/user/101/money-transfer").with(user("user").roles("USER")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key"))
            .andExpect(status().isPaymentRequired()).andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
            .andExpect(result -> assertTrue(result.getResolvedException() instanceof InsufficientFundsException));

        when(transactionService.moneyTransfer(eq("key"), eq("user"), eq(202L), any(TransactionCreationDTO.class)))
            .thenThrow(new InvalidUsernameException());

        mockMvc.perform(post("/transactions/user/202/money-transfer").with(csrf())).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/transactions/user/202/money-transfer").with(user("not_user").roles("USER")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key"))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/transactions/user/202/money-transfer").with(user("admin").roles("ADMIN")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key"))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/transactions/user/202/money-transfer").with(user("user").roles("USER")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(mockBody)).header("Idempotency-Key", "key"))
            .andExpect(status().isForbidden()).andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN))
            .andExpect(result -> assertTrue(result.getResolvedException() instanceof InvalidUsernameException));
    }

    @Test
    void testBadTransactionPostRequests() throws Exception {

        String nullReceiverId = "Receiver Id must not be null.";
        String nullAmount = "Transfer amount must not be null.";
        String invalidAmount = "Transfer amount must be greater than 0.";
        String blankCurrency = "Please add currency.";

        mockMvc.perform(post("/transactions/user/40/money-transfer").with(user("user").roles("USER")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new TransactionCreationDTO(null, new BigDecimal("80.00"), "USD")))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(nullReceiverId));

        mockMvc.perform(post("/transactions/user/40/money-transfer").with(user("user").roles("USER")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new TransactionCreationDTO(3L, null, "USD")))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(nullAmount));

        mockMvc.perform(post("/transactions/user/40/money-transfer").with(user("user").roles("USER")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new TransactionCreationDTO(3L, new BigDecimal("-80.00"), "USD")))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(invalidAmount));

        mockMvc.perform(post("/transactions/user/40/money-transfer").with(user("user").roles("USER")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new TransactionCreationDTO(3L, BigDecimal.ZERO, "USD")))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(invalidAmount));

        mockMvc.perform(post("/transactions/user/40/money-transfer").with(user("user").roles("USER")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new TransactionCreationDTO(3L, new BigDecimal("80.00"), null)))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(blankCurrency));

        mockMvc.perform(post("/transactions/user/40/money-transfer").with(user("user").roles("USER")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new TransactionCreationDTO(3L, new BigDecimal("80.00"), " ")))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest()).andExpect(content().string(blankCurrency));

        mockMvc.perform(post("/transactions/user/40/money-transfer").with(user("user").roles("USER")).with(csrf())
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(new TransactionCreationDTO(null, null, null)))
            .header("Idempotency-Key", "key")).andExpect(status().isBadRequest())
            .andExpect(result -> {
                String responseBody = result.getResponse().getContentAsString();
                assertTrue(responseBody.contains(nullReceiverId) && responseBody.contains(nullAmount)
                    && responseBody.contains(blankCurrency));
            });
    }
}
