-- What friends see on someone's profile (tabs Read | Lists | Books).

-- A book with a reading status shows up for friends unless its owner hides it ("Hide from friends").
ALTER TABLE user_book_status ADD COLUMN hidden_from_friends BOOLEAN NOT NULL DEFAULT false;

-- A custom list is private until its owner switches on "Visible to friends".
ALTER TABLE book_lists ADD COLUMN visible_to_friends BOOLEAN NOT NULL DEFAULT false;

-- The shelves friends can see: a row = visible, no row = private (the default).
-- Favorites is here too, not on book_lists: it can be switched on before the first heart makes that list.
CREATE TABLE shelf_friend_visibility (
    user_id UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    shelf   VARCHAR(20) NOT NULL CHECK (shelf IN ('FAVORITES', 'TO_READ', 'READING')),
    PRIMARY KEY (user_id, shelf)
);
