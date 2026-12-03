package org.mns.clubcaninbackend.controller;

import jakarta.validation.Valid;
import org.mns.clubcaninbackend.dto.ContactDto;
import org.mns.clubcaninbackend.dto.MessageDto;
import org.mns.clubcaninbackend.dto.NewMessageRequest;
import org.mns.clubcaninbackend.dto.SendMessageRequest;
import org.mns.clubcaninbackend.dto.SentMessageDto;
import org.mns.clubcaninbackend.dto.ThreadDetailDto;
import org.mns.clubcaninbackend.dto.ThreadSummaryDto;
import org.mns.clubcaninbackend.security.AppUserDetails;
import org.mns.clubcaninbackend.service.MessageService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Messaggistica. Tutti gli endpoint richiedono il login e l'utente viene sempre dal token.
 * Le regole su chi può scrivere a chi sono in MessageService / MessagePolicy.
 */
@RestController
@CrossOrigin
public class MessageController {

    private final MessageService messageService;

    public MessageController(MessageService messageService) {
        this.messageService = messageService;
    }

    /** Le persone a cui l'utente può scrivere. */
    @GetMapping("/contacts")
    public List<ContactDto> getContacts(@AuthenticationPrincipal AppUserDetails principal) {
        return messageService.listContacts(principal.getAppUser());
    }

    @GetMapping("/thread")
    public List<ThreadSummaryDto> getThreads(@AuthenticationPrincipal AppUserDetails principal) {
        return messageService.listThreads(principal.getAppUser());
    }

    /** Primo messaggio verso qualcuno: crea la conversazione se non esiste e salva il messaggio. */
    @PostMapping("/messages")
    public ResponseEntity<SentMessageDto> sendMessage(@RequestBody @Valid NewMessageRequest request,
                                                      @AuthenticationPrincipal AppUserDetails principal) {
        SentMessageDto sent = messageService.sendToRecipient(
                principal.getAppUser(), request.recipientId(), request.content());
        return new ResponseEntity<>(sent, HttpStatus.CREATED);
    }

    /** Legge una conversazione e la segna come letta (chiamato dal polling). */
    @GetMapping("/thread/{id}")
    public ThreadDetailDto getThread(@PathVariable int id,
                                     @AuthenticationPrincipal AppUserDetails principal) {
        return messageService.getThread(principal.getAppUser(), id);
    }

    @PostMapping("/thread/{id}/message")
    public ResponseEntity<MessageDto> postMessage(@PathVariable int id,
                                                  @RequestBody @Valid SendMessageRequest request,
                                                  @AuthenticationPrincipal AppUserDetails principal) {
        MessageDto message = messageService.postMessage(principal.getAppUser(), id, request.content());
        return new ResponseEntity<>(message, HttpStatus.CREATED);
    }
}
