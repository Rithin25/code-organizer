package com.codeorganizer.integration;

import com.codeorganizer.entity.User;
import com.codeorganizer.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class OptimisticLockingIntegrationTest {

    @Autowired private UserRepository userRepository;
    @Autowired private PlatformTransactionManager transactionManager;

    @Test
    void staleConcurrentUpdate_IsRejected() {
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);

        Long userId = transaction.execute(status -> {
            User user = new User();
            user.setEmail("optimistic-lock@example.com");
            user.setUsername("lockuser");
            return userRepository.saveAndFlush(user).getId();
        });

        User firstCopy = transaction.execute(status -> userRepository.findById(userId).orElseThrow());
        User staleCopy = transaction.execute(status -> userRepository.findById(userId).orElseThrow());

        firstCopy.setPhone("1111111111");
        transaction.executeWithoutResult(status -> userRepository.saveAndFlush(firstCopy));

        staleCopy.setPhone("2222222222");
        assertThatThrownBy(() ->
                transaction.executeWithoutResult(status -> userRepository.saveAndFlush(staleCopy)))
                .isInstanceOf(ObjectOptimisticLockingFailureException.class);
    }
}
