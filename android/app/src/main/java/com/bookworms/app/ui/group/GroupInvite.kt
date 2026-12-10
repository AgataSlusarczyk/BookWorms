package com.bookworms.app.ui.group

// An invite code that lets people join a group.
data class GroupInvite(
    val groupName: String,
    val code: String,
)

data class RecentMember(
    val name: String,
    // When they joined, e.g. "Joined 11.11.2026".
    val joined: String,
    val isAdmin: Boolean = false,
    val photoUrl: String? = null,
)
