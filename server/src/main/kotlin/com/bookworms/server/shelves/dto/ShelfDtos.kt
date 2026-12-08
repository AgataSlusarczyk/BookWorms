package com.bookworms.server.shelves.dto

import com.bookworms.server.books.dto.BookSummaryResponse
import com.bookworms.server.loans.BookAvailability
import com.bookworms.server.shelves.ReadingStatus
import com.bookworms.server.shelves.SharedShelf
import jakarta.validation.constraints.NotNull
import java.time.Instant

data class SetReadingStatusRequest(
	@field:NotNull
	val status: ReadingStatus?,
)

// The heart and the reading status of one book, for Book details.
data class MyShelfStateResponse(
	// null = the user didn't pick one.
	val status: ReadingStatus?,
	val favorite: Boolean,
	// "Hide from friends". Always false without a status – the switch belongs to the status.
	val hiddenFromFriends: Boolean,
)

// One book on the user's shelves.
data class ShelfBookResponse(
	val book: BookSummaryResponse,
	val status: ReadingStatus?,
	// When the status was last changed. null without a status.
	val statusChangedAt: Instant?,
	val favorite: Boolean,
	// When the heart was tapped. null without one.
	val favoritedAt: Instant?,
	// "Hide from friends" – the app shows it on Read.
	val hiddenFromFriends: Boolean,
	// Whether someone in the user's groups can lend it. null = nobody there has it to lend.
	// The app shows it on Want to read.
	val availability: BookAvailability?,
)

// The shelves the user shows to friends, in the order of My lists. The others are private.
data class ShelfVisibilityResponse(
	val visibleToFriends: List<SharedShelf>,
)

data class SetShelfVisibilityRequest(
	@field:NotNull
	val visibleToFriends: Boolean?,
)

// "Hide from friends" on or off for one book.
data class SetHiddenFromFriendsRequest(
	@field:NotNull
	val hidden: Boolean?,
)
