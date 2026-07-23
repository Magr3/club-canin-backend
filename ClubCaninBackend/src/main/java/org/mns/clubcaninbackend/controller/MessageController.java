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
 * Lo strato HTTP della messaggistica a rubrica. Ogni endpoint e' autenticato (SecurityConfig:
 * {@code anyRequest().authenticated()}); l'utente arriva sempre dal token, mai dal body/path
 * (anti-spoofing/anti-IDOR). La logica d'accesso vive nel {@link MessageService}/{@code MessagePolicy},
 * non qui.
 */
@RestController
@CrossOrigin
public class MessageController {

    private final MessageService messageService;

    public MessageController(MessageService messageService) {
        this.messageService = messageService;
    }

    /** La mia rubrica: con chi posso iniziare una conversazione (filtrata dalla matrice + RGPD). */
    @GetMapping("/contacts")
    public List<ContactDto> getContacts(@AuthenticationPrincipal AppUserDetails principal) {
        return messageService.listContacts(principal.getAppUser());
    }

    /** Le mie conversazioni (scoping-per-utente). */
    @GetMapping("/thread")
    public List<ThreadSummaryDto> getThreads(@AuthenticationPrincipal AppUserDetails principal) {
        return messageService.listThreads(principal.getAppUser());
    }

    /**
     * Invio il <b>primo</b> messaggio verso un destinatario (A2): get-or-create della coppia +
     * salvataggio del messaggio, atomici. Risponde 201 con {@code { threadId, message }}.
     */
    @PostMapping("/messages")
    public ResponseEntity<SentMessageDto> sendMessage(@RequestBody @Valid NewMessageRequest request,
                                                      @AuthenticationPrincipal AppUserDetails principal) {
        SentMessageDto sent = messageService.sendToRecipient(
                principal.getAppUser(), request.recipientId(), request.content());
        return new ResponseEntity<>(sent, HttpStatus.CREATED);
    }

    /** Leggo una conversazione e la segno come letta (endpoint del polling). */
    @GetMapping("/thread/{id}")
    public ThreadDetailDto getThread(@PathVariable int id,
                                     @AuthenticationPrincipal AppUserDetails principal) {
        return messageService.getThread(principal.getAppUser(), id);
    }

    /** Invio un messaggio nella conversazione (mittente dal token). */
    @PostMapping("/thread/{id}/message")
    public ResponseEntity<MessageDto> postMessage(@PathVariable int id,
                                                  @RequestBody @Valid SendMessageRequest request,
                                                  @AuthenticationPrincipal AppUserDetails principal) {
        MessageDto message = messageService.postMessage(principal.getAppUser(), id, request.content());
        return new ResponseEntity<>(message, HttpStatus.CREATED);
    }
}
