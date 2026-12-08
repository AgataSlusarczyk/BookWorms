-- "Books that made me" on a profile: up to 5 books the user picked, in their order (place 0 is the first).
-- Friends always see them – that's what they're for.
CREATE TABLE profile_books (
    user_id UUID     NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    book_id UUID     NOT NULL REFERENCES books (id) ON DELETE CASCADE,
    place   SMALLINT NOT NULL CHECK (place BETWEEN 0 AND 4),
    PRIMARY KEY (user_id, book_id),
    UNIQUE (user_id, place)
);
