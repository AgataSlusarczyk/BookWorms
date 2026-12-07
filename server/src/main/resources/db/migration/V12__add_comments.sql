-- A public comment without stars: someone may write about a book they don't want to rate.
-- Each person still has one review of a book, with stars, a comment, or both.
ALTER TABLE book_reviews
    ALTER COLUMN rating DROP NOT NULL,
    ADD CONSTRAINT book_reviews_rating_or_content CHECK (rating IS NOT NULL OR content IS NOT NULL);

-- Group comments: a reply points to the comment it answers. Replies are one level deep –
-- an answer to a reply goes under the same comment.
ALTER TABLE group_book_comments
    ADD COLUMN parent_id    UUID    REFERENCES group_book_comments (id) ON DELETE CASCADE,
    ADD COLUMN has_spoilers BOOLEAN NOT NULL DEFAULT false;

CREATE INDEX group_book_comments_parent_id_idx ON group_book_comments (parent_id);
