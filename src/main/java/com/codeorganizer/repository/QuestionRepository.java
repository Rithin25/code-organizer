package com.codeorganizer.repository;

import com.codeorganizer.entity.Question;
import com.codeorganizer.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface QuestionRepository extends JpaRepository<Question, Long> {

    List<Question> findByUser(User user);

    List<Question> findByUserAndDifficulty(User user, int difficulty);

    List<Question> findByUserAndTitleContainingIgnoreCase(User user, String title);

    @Query("SELECT q FROM Question q WHERE q.user = :user AND " +
            "(:title IS NULL OR LOWER(q.title) LIKE LOWER(CONCAT('%', :title, '%'))) AND " +
            "(:difficulty IS NULL OR q.difficulty = :difficulty)")
    List<Question> findByUserWithFilters(@Param("user") User user,
                                         @Param("title") String title,
                                         @Param("difficulty") Integer difficulty);

    @Query("SELECT q FROM Question q JOIN q.topics t WHERE q.user = :user AND t IN :topics")
    List<Question> findByUserAndTopicsIn(@Param("user") User user, @Param("topics") List<String> topics);

    @Query("SELECT DISTINCT q FROM Question q WHERE q.user = :user AND " +
            "(:title IS NULL OR LOWER(q.title) LIKE LOWER(CONCAT('%', :title, '%'))) AND " +
            "(:difficulty IS NULL OR q.difficulty = :difficulty)")
    List<Question> findByUserWithTitleAndDifficulty(@Param("user") User user,
                                                    @Param("title") String title,
                                                    @Param("difficulty") Integer difficulty);

    @Query("SELECT DISTINCT q FROM Question q JOIN q.topics t WHERE q.user = :user AND " +
            "(:title IS NULL OR LOWER(q.title) LIKE LOWER(CONCAT('%', :title, '%'))) AND " +
            "(:difficulty IS NULL OR q.difficulty = :difficulty) AND " +
            "t IN :topics")
    List<Question> findByUserWithAllFilters(@Param("user") User user,
                                            @Param("title") String title,
                                            @Param("difficulty") Integer difficulty,
                                            @Param("topics") List<String> topics);

    @Query("SELECT q FROM Question q WHERE q.isPublic = true ORDER BY q.id DESC")
    List<Question> findAllPublicQuestions();

    @Query("SELECT q FROM Question q WHERE q.user = :user AND q.isPublic = true")
    List<Question> findPublicQuestionsByUser(@Param("user") User user);

    @Query("SELECT q FROM Question q WHERE q.user.id = :userId AND q.isPublic = true")
    List<Question> findPublicQuestionsByUserId(@Param("userId") Long userId);

    long countByUser(User user);

    @Query("SELECT COUNT(q) FROM Question q WHERE q.user = :user AND q.isPublic = true")
    long countPublicQuestionsByUser(@Param("user") User user);
}
