package com.wafflestudio.spring2026.auth.controller

import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.RequestBody
import jakarta.validation.Valid
import com.wafflestudio.spring2026.auth.service.UserService
import com.wafflestudio.spring2026.auth.dto.UserResponse
import com.wafflestudio.spring2026.auth.dto.UserApprovalRequest
import com.wafflestudio.spring2026.auth.dto.UserUpdateRequest
import com.wafflestudio.spring2026.auth.AuthPrincipal
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.RequestParam
import com.wafflestudio.spring2026.auth.AccessPolicy
import com.wafflestudio.spring2026.PageQuery
import com.wafflestudio.spring2026.PageResponse
import com.wafflestudio.spring2026.auth.model.UserRole
import com.wafflestudio.spring2026.auth.model.UserStatus
import org.springframework.web.bind.annotation.DeleteMapping

@RequestMapping("/users")
@RestController
class UserController(
    private val userService: UserService,
    private val accessPolicy: AccessPolicy,
) {

    /** 가입 심사 화면의 신청 목록. 와장과 운영진만 쓴다. */
    @GetMapping
    fun getApplicants(
        @RequestParam("status", required = false) status: UserStatus?,
        @RequestParam("role", required = false) role: UserRole?,
        @RequestParam("page", required = false) page: Int?,
        @RequestParam("size", required = false) size: Int?,
        @AuthenticationPrincipal principal: AuthPrincipal,
    ): ResponseEntity<PageResponse<UserResponse>> {
        accessPolicy.requireUserListViewer(principal)
        val users = userService.getApplicants(principal.user, status, role, PageQuery.of(page, size))
        return ResponseEntity.ok(users.map { UserResponse.from(it) })
    }
    
    /** 본인 정보는 가입 승인 전에도 볼 수 있다. 경로 상수가 먼저 와야 /users/{id} 에 먹히지 않는다. */
    @GetMapping("/me")
    fun getMe(@AuthenticationPrincipal principal: AuthPrincipal): ResponseEntity<UserResponse> {
        return ResponseEntity.ok(UserResponse.from(principal.user))
    }

    /** 본인의 이름과 GitHub 사용자명 수정. 보낸 항목만 바꾸며, 로그인한 사용자 누구나 쓸 수 있다. */
    @PatchMapping("/me")
    fun updateMe(
        @Valid @RequestBody request: UserUpdateRequest,
        @AuthenticationPrincipal principal: AuthPrincipal,
    ): ResponseEntity<UserResponse> {
        val user = principal.user
        val name = if (request.name.isPresent) request.name.get() else user.name
        val githubUsername =
            if (request.githubUsername.isPresent) request.githubUsername.get() else user.githubUsername

        val updatedUser = userService.updateProfile(user, name, githubUsername)
        return ResponseEntity.ok(UserResponse.from(updatedUser))
    }

    /** 승인 전 사용자는 자기 자신이라도 여기로는 조회할 수 없고 /users/me 를 쓴다. */
    @GetMapping("/{id}")
    fun getUser(
        @PathVariable("id") id: Long,
        @AuthenticationPrincipal principal: AuthPrincipal,
    ): ResponseEntity<UserResponse> {
        accessPolicy.requireApproved(principal)
        val user = userService.getUser(id)
        val response = UserResponse.from(user)
        return ResponseEntity.ok(response)
    }
    
    @PatchMapping("/{id}/approval")
    fun approvalUser(
        @PathVariable("id") id: Long, 
        @Valid @RequestBody request: UserApprovalRequest,
        @AuthenticationPrincipal principal: AuthPrincipal,
    ): ResponseEntity<UserResponse> {
        val user = userService.getUser(id)
        // 심사 대상의 역할을 알아야 판단할 수 있어서 대상을 먼저 찾는다.
        accessPolicy.requireApprover(principal, user)
        val updatedUser = userService.approvalUser(user, request.status)
        
        val response = UserResponse.from(updatedUser)
        return ResponseEntity.ok(response)
    }
    @DeleteMapping("/me")
    fun withdrawMe(
        @AuthenticationPrincipal principal: AuthPrincipal,
    ): ResponseEntity<Void> {
        userService.withdraw(principal.userId)
        return ResponseEntity.noContent().build()
    }
}

