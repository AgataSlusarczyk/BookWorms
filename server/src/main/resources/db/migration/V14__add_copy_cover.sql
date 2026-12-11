-- The owner's own photo of their copy's cover, e.g. "/photos/<file>.jpg". null = the catalog book's cover.
ALTER TABLE book_copies ADD COLUMN cover_url VARCHAR(255);
