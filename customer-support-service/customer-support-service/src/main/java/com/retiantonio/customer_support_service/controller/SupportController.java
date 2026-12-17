package com.retiantonio.customer_support_service.controller;

import com.retiantonio.customer_support_service.dto.request.SendMessageRequest;
import com.retiantonio.customer_support_service.dto.response.ConversationSummary;
import com.retiantonio.customer_support_service.model.ChatMessage;
import com.retiantonio.customer_support_service.service.SupportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/support")
@RequiredArgsConstructor
@Tag(name = "Customer support", description = "Client to admin chat with a rule-based assistant")
public class SupportController {

    private final SupportService supportService;

    // ---- POST section ------------------------------------------------------

    @Operation(summary = "Send a message to support",
            description = "Returns the client's message and the assistant's answer. Unanswered questions go to an admin. CLIENT only.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Message and answer"),
            @ApiResponse(responseCode = "400", description = "Empty or too long message"),
            @ApiResponse(responseCode = "403", description = "Not allowed")})

    @PostMapping("/messages")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<List<ChatMessage>> sendFromClient(@Valid @RequestBody SendMessageRequest request,
                                                            @Parameter(hidden = true) Authentication auth) {
        return ResponseEntity.ok(supportService.sendFromClient(UUID.fromString(auth.getName()), request.text()));
    }

    @Operation(summary = "Answer a client", description = "ADMIN only.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Message sent"),
            @ApiResponse(responseCode = "400", description = "Empty or too long message"),
            @ApiResponse(responseCode = "403", description = "Not allowed"),
            @ApiResponse(responseCode = "404", description = "No conversation with that user")})

    @PostMapping("/conversations/{userId}/messages")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ChatMessage> sendFromAdmin(@Parameter(description = "Client UUID") @PathVariable UUID userId,
                                                     @Valid @RequestBody SendMessageRequest request,
                                                     @Parameter(hidden = true) Authentication auth) {
        return ResponseEntity.ok(supportService.sendFromAdmin(UUID.fromString(auth.getName()), userId, request.text()));
    }

    // ---- GET section -------------------------------------------------------

    @Operation(summary = "My conversation with support", description = "CLIENT only.")
    @GetMapping("/messages")
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<List<ChatMessage>> getOwnMessages(@Parameter(hidden = true) Authentication auth) {
        return ResponseEntity.ok(supportService.getMessages(UUID.fromString(auth.getName())));
    }

    @Operation(summary = "All conversations, newest first", description = "ADMIN only.")
    @GetMapping("/conversations")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<ConversationSummary>> getConversations() {
        return ResponseEntity.ok(supportService.getConversations());
    }

    @Operation(summary = "Messages of one conversation", description = "ADMIN only.")
    @GetMapping("/conversations/{userId}/messages")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<ChatMessage>> getConversation(@Parameter(description = "Client UUID") @PathVariable UUID userId) {
        return ResponseEntity.ok(supportService.getMessages(userId));
    }
}
