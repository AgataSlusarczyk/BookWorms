package com.bookworms.server.stats

import com.bookworms.server.common.userId
import com.bookworms.server.stats.dto.StatsResponse
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
class StatsController(
	private val statsService: StatsService,
) {

	// zone: the phone's time zone, e.g. "Europe/Warsaw", so a book read just after midnight lands in the right month.
	@GetMapping("/me/stats")
	fun stats(@AuthenticationPrincipal jwt: Jwt, @RequestParam(required = false) zone: String?): StatsResponse =
		statsService.stats(jwt.userId(), zone)
}
