package com.bookworms.server.profilebooks

import jakarta.persistence.Embeddable
import jakarta.persistence.EmbeddedId
import jakarta.persistence.Entity
import jakarta.persistence.Table
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.io.Serializable
import java.util.UUID

// One of the books that made the user – on their profile, at place 0 to 4.
@Entity
@Table(name = "profile_books")
class ProfileBook(
	@field:EmbeddedId
	val id: ProfileBookId,
	val place: Short,
)

@Embeddable
data class ProfileBookId(
	val userId: UUID,
	val bookId: UUID,
) : Serializable

interface ProfileBookRepository : JpaRepository<ProfileBook, ProfileBookId> {

	fun findById_UserIdOrderByPlace(userId: UUID): List<ProfileBook>

	// Right away in the database, not at the end: the new books often take the same places,
	// and Hibernate would add them before removing the old ones.
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query("delete from ProfileBook p where p.id.userId = :userId")
	fun deleteAllOfUser(@Param("userId") userId: UUID)
}
