package org.mns.clubcaninbackend.controller;

import com.fasterxml.jackson.annotation.JsonView;
import org.mns.clubcaninbackend.dao.MessageDao;
import org.mns.clubcaninbackend.model.Message;
import org.mns.clubcaninbackend.view.MessageView;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@CrossOrigin
public class MessageController {

    protected MessageDao messageDao;

    @Autowired
    public MessageController(MessageDao messageDao) {
        this.messageDao = messageDao;
    }

    @GetMapping("/message/list")
    @JsonView(MessageView.class)
    public List<Message> getAllMessages() {
        return messageDao.findAll();
    }

    @GetMapping("/message/{id}")
    @JsonView(MessageView.class)
    public ResponseEntity<Message> getMessage(@PathVariable int id) {
        Optional<Message> optionalMessage = messageDao.findById(id);

        if (optionalMessage.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        return new ResponseEntity<>(optionalMessage.get(), HttpStatus.OK);
    }

    @PostMapping("/message")
    @JsonView(MessageView.class)
    public ResponseEntity<Message> createMessage(@RequestBody @Validated(Message.OnCreate.class) Message messageToInsert) {
        messageToInsert.setId(null);
        messageDao.save(messageToInsert);
        return new ResponseEntity<>(messageToInsert, HttpStatus.CREATED);
    }

    @DeleteMapping("/message/{id}")
    public ResponseEntity<Void> deleteMessage(@PathVariable int id) {
        Optional<Message> optionalMessage = messageDao.findById(id);

        if (optionalMessage.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        messageDao.deleteById(id);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }

    @PutMapping("/message/{id}")
    public ResponseEntity<Void> updateMessage(@PathVariable int id, @RequestBody @Validated(Message.OnUpdate.class) Message messageToUpdate) {
        Optional<Message> optionalMessage = messageDao.findById(id);

        if (optionalMessage.isEmpty()) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }

        messageToUpdate.setId(id);
        messageToUpdate.setContent(optionalMessage.get().getContent());
        messageToUpdate.setSender(optionalMessage.get().getSender());
        messageToUpdate.setReceiver(optionalMessage.get().getReceiver());
        messageToUpdate.setSentAt(optionalMessage.get().getSentAt());

        messageDao.save(messageToUpdate);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }
}
