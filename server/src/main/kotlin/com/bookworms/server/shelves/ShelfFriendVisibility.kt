package com.bookworms.server.shelves

import jakarta.persistence.Embeddable
import jakarta.persistence.EmbeddedId
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Table
import org.springframework.data.jpa.repository.JpaRepository
import java.io.Serializable
import java.util.UUID

// The shelves on My lists that can be shown to friends. Read isn't here: it's the friend profile's own tab,
// visible by default, with each book hidden one by one (UserBookStatus.hiddenFromFriends).
enum class SharedShelf { FAVORITES, TO_READ, READING }

// One shelf the user shows to their friends. No row = the shelf is private, which is the default.
@Entity
@Table(name = "shelf_friend_visibility")
class ShelfFriendVisibility(
	@field:EmbeddedId
	val id: ShelfFriendVisibilityId,
)

@Embeddable
data class ShelfFriendVisibilityId(
	val userId: UUID,
	@field:Enumerated(EnumType.STRING)
	val shelf: SharedShelf,
) : Serializable

interface ShelfFriendVisibilityRepository : JpaRepository<ShelfFriendVisibility, ShelfFriendVisibilityId> {

	// "Id_UserId" means id.userId – the user part of the key.
	fun findById_UserId(userId: UUID): List<ShelfFriendVisibility>
}

// The shelves this user shows to friends.
internal fun ShelfFriendVisibilityRepository.sharedShelves(userId: UUID): Set<SharedShelf> =
	findById_UserId(userId).map { it.id.shelf }.toSet()
