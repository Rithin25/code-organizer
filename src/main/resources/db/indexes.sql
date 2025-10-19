-- User indexes
CREATE INDEX idx_users_email ON users(email);
CREATE INDEX idx_users_username_lower ON users(LOWER(username));


-- Question indexes
CREATE INDEX idx_questions_user_id ON question(user_id);
CREATE INDEX idx_questions_is_public ON question(is_public);
CREATE INDEX idx_questions_user_public ON question(user_id, is_public);
CREATE INDEX idx_questions_difficulty ON question(difficulty);

-- Solution indexes
CREATE INDEX idx_solutions_user_id ON solution(user_id);

-- Comment indexes
CREATE INDEX idx_comments_solution_id ON solution_comment(solution_id);
CREATE INDEX idx_comments_parent_id ON solution_comment(parent_id);
CREATE INDEX idx_comments_solution_parent_created
    ON solution_comment(solution_id, parent_id, created_at);


-- Upvote indexes
CREATE INDEX idx_upvotes_solution_id ON solution_upvotes(solution_id);
