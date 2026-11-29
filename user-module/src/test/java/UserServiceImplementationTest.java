import com.example.tcms.dto.CreateUserRequest;
import com.example.tcms.dto.UpdateUserRequest;
import com.example.tcms.dto.UserResponse;
import com.example.tcms.enums.Role;
import com.example.tcms.exceptions.DuplicateException;
import com.example.tcms.exceptions.NotFoundException;
import com.example.tcms.mapper.impl.UserMapperImpl;
import com.example.tcms.repository.UserRepository;
import com.example.tcms.service.impl.UserServiceImplementation;
import com.example.tcms.user.User;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceImplementationTest {

    @Mock
    private UserRepository userRepository;

    @Spy
    private UserMapperImpl userMapper = new UserMapperImpl();

    @InjectMocks
    private UserServiceImplementation userService;

    @Mock
    private PasswordEncoder passwordEncoder;

    // ---------- test data ----------

    private CreateUserRequest validCreateRequest() {
        CreateUserRequest request = new CreateUserRequest();
        request.setUsername("jdoe");
        request.setFirstName("John");
        request.setLastName("Doe");
        request.setEmail("jdoe@test.com");
        request.setPassword("secret1");
        request.setRole(Role.QA_ENGINEER);
        return request;
    }

    private User existingUser() {
        return User.builder()
                .username("jdoe")
                .firstName("John")
                .lastName("Doe")
                .email("jdoe@test.com")
                .password("secret1")
                .role(Role.QA_ENGINEER)
                .active(true)
                .isDeleted(false)
                .build();
    }

    private void givenDeletedUser(String id) {
        User deleted = existingUser();
        deleted.setDeleted(true);
        lenient().when(userRepository.findById(id)).thenReturn(Optional.of(deleted));
        lenient().when(userRepository.findByIdAndIsDeletedFalse(id)).thenReturn(Optional.empty());
    }


    // the tests go here (next steps)
    @Test
    void create_savesActiveUser_whenEmailAndUsernameAreNew() {
        // Arrange
        when(userRepository.existsByEmail("jdoe@test.com")).thenReturn(false);
        when(userRepository.existsByUsername("jdoe")).thenReturn(false);

        // Act
        UserResponse response = userService.create(validCreateRequest());

        // Assert
        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertEquals("jdoe", saved.getValue().getUsername());
        assertEquals("jdoe@test.com", saved.getValue().getEmail());
        assertEquals(Role.QA_ENGINEER, saved.getValue().getRole());
        assertTrue(saved.getValue().isActive());
        assertFalse(saved.getValue().isDeleted());
        assertEquals("jdoe", response.getUsername());
    }

    @Test
    void create_throwsDuplicate_whenEmailExists() {
        when(userRepository.existsByEmail("jdoe@test.com")).thenReturn(true);

        assertThrows(DuplicateException.class, () -> userService.create(validCreateRequest()));

        verify(userRepository, never()).save(any());
    }

    @Test
    void create_throwsDuplicate_whenUsernameExists() {
        when(userRepository.existsByUsername("jdoe")).thenReturn(true);

        assertThrows(DuplicateException.class, () -> userService.create(validCreateRequest()));

        verify(userRepository, never()).save(any());
    }

// ---------- getById ----------

    @Test
    void getById_returnsUser_whenFound() {
        when(userRepository.findByIdAndIsDeletedFalse("u1")).thenReturn(Optional.of(existingUser()));

        UserResponse response = userService.getById("u1");

        assertEquals("jdoe", response.getUsername());
    }

    @Test
    void getById_throwsNotFound_whenMissing() {
        when(userRepository.findByIdAndIsDeletedFalse("missing")).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> userService.getById("missing"));
    }

    @Test
    void update_throwsNotFound_whenUserIsDeleted() {
        givenDeletedUser("u1");
        UpdateUserRequest request = new UpdateUserRequest();
        request.setFirstName("New");

        assertThrows(NotFoundException.class, () -> userService.update("u1", request));

        verify(userRepository, never()).save(any());
    }

    @Test
    void delete_throwsNotFound_whenUserIsAlreadyDeleted() {
        givenDeletedUser("u1");

        assertThrows(NotFoundException.class, () -> userService.delete("u1"));

        verify(userRepository, never()).delete(any());
    }

    @Test
    void update_changesOnlyTheFieldsThatAreSent() {
        User user = existingUser();

        when(userRepository.findByIdAndIsDeletedFalse(user.getId())).thenReturn(Optional.of(user));
        when((userRepository.save(user))).thenReturn(user);
        UpdateUserRequest request = new UpdateUserRequest();
        request.setFirstName("Toufic");

        UserResponse response = userService.update(user.getId(), request);
        assertEquals("Doe", response.getLastName());
        assertEquals("Toufic", response.getFirstName());
        assertEquals(Role.QA_ENGINEER, response.getRole());
    }

    @Test
    void update_throwsNotFound_whenMissing() {
        when(userRepository.findByIdAndIsDeletedFalse("u1")).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> userService.update("u1", new UpdateUserRequest()));
    }

    // ---------- delete ----------

    @Test
    void delete_marksUserAsDeleted() {
        User user = existingUser();
        when(userRepository.findByIdAndIsDeletedFalse("u1")).thenReturn(Optional.of(user));

        userService.delete("u1");

        assertTrue(user.isDeleted());
        verify(userRepository).save(user);

    }

    @Test
    void delete_throwsNotFound_whenMissing() {
        when(userRepository.findByIdAndIsDeletedFalse("u1")).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> userService.delete("u1"));
    }

    @Test
    void create_storesTheHash_neverThePlainPassword() {
        when(passwordEncoder.encode("secret1")).thenReturn("{bcrypt}HASHED");

        userService.create(validCreateRequest());

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertEquals("{bcrypt}HASHED", saved.getValue().getPassword());
        verify(passwordEncoder).encode("secret1");

    }

    @Test
    void create_doesNotHash_whenUserAlreadyExists() {
        when(userRepository.existsByEmail("jdoe@test.com")).thenReturn(true);

        assertThrows(DuplicateException.class, () -> userService.create(validCreateRequest()));

        verify(passwordEncoder, never()).encode(any());
    }
}