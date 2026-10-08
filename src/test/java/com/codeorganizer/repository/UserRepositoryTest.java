package com.codeorganizer.repository;

import com.codeorganizer.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
class UserRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private UserRepository userRepository;

    private User user1;
    private User user2;

    @BeforeEach
    void setUp() {
        user1 = new User();
        user1.setEmail("test1@example.com");
        user1.setUsername("testuser1");

        user2 = new User();
        user2.setEmail("test2@example.com");
        user2.setUsername("testuser2");

        entityManager.persist(user1);
        entityManager.persist(user2);
        entityManager.flush();
    }

    @Test
    void findByEmail_Found() {
        Optional<User> found = userRepository.findByEmail("test1@example.com");

        assertThat(found).isPresent();
        assertThat(found.get().getUsername()).isEqualTo("testuser1");
    }

    @Test
    void findByEmail_NotFound() {
        Optional<User> found = userRepository.findByEmail("notfound@example.com");

        assertThat(found).isEmpty();
    }

    @Test
    void findByUsername_Found() {
        Optional<User> found = userRepository.findByUsername("testuser1");

        assertThat(found).isPresent();
        assertThat(found.get().getEmail()).isEqualTo("test1@example.com");
    }

    @Test
    void findByUsernameIgnoreCase_Found() {
        Optional<User> found = userRepository.findByUsernameIgnoreCase("TESTUSER1");

        assertThat(found).isPresent();
        assertThat(found.get().getUsername()).isEqualTo("testuser1");
    }

    @Test
    void searchUsers_Found() {
        List<User> found = userRepository.searchUsers("testuser", PageRequest.of(0, 10));

        assertThat(found).hasSize(2);
        assertThat(found).extracting(User::getUsername)
                .containsExactlyInAnyOrder("testuser1", "testuser2");
    }

    @Test
    void searchUsers_PartialMatch() {
        List<User> found = userRepository.searchUsers("user1", PageRequest.of(0, 10));

        assertThat(found).hasSize(1);
        assertThat(found.get(0).getUsername()).isEqualTo("testuser1");
    }

    @Test
    void searchUsers_NoMatch() {
        List<User> found = userRepository.searchUsers("notfound", PageRequest.of(0, 10));

        assertThat(found).isEmpty();
    }

    @Test
    void searchUsers_UsesStableOrderAcrossPages() {
        assertThat(userRepository.searchUsers("testuser", PageRequest.of(0, 1)))
                .extracting(User::getUsername).containsExactly("testuser1");
        assertThat(userRepository.searchUsers("testuser", PageRequest.of(1, 1)))
                .extracting(User::getUsername).containsExactly("testuser2");
    }

    @Test
    void duplicateEmail_IsRejectedByDatabase() {
        User duplicate = new User();
        duplicate.setEmail("TEST1@EXAMPLE.COM");
        duplicate.setUsername("differentuser");

        assertThatThrownBy(() -> entityManager.persistAndFlush(duplicate))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void usernameUniqueness_IsCaseInsensitiveAtDatabaseBoundary() {
        User duplicate = new User();
        duplicate.setEmail("different@example.com");
        duplicate.setUsername("TESTUSER1");

        assertThatThrownBy(() -> entityManager.persistAndFlush(duplicate))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void nullEmail_IsRejectedByDatabase() {
        User invalid = new User();
        invalid.setUsername("validuser");

        assertThatThrownBy(() -> entityManager.persistAndFlush(invalid))
                .isInstanceOf(RuntimeException.class);
    }
}
