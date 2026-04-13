package org.mns.clubcaninbackend.model;

import com.fasterxml.jackson.annotation.JsonView;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.mns.clubcaninbackend.view.MessageView;

import java.time.LocalDateTime;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity
public class Message {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JsonView(MessageView.class)
    protected Integer id;

    @NotBlank
    @Size(max = 2000)
    @Column(nullable = false, length = 2000)
    @JsonView(MessageView.class)
    protected String content;

    @NotNull
    @Column(name = "is_read", nullable = false)
    @JsonView(MessageView.class)
    protected Boolean isRead;

    @NotNull
    @PastOrPresent
    @Column(name = "sent_at", nullable = false)
    @JsonView(MessageView.class)
    protected LocalDateTime sentAt;

    @NotNull
    @ManyToOne
    @JoinColumn(name = "sender_id", nullable = false)
    @JsonView(MessageView.class)
    protected AppUser sender;

    @NotNull
    @ManyToOne
    @JoinColumn(name = "receiver_id", nullable = false)
    @JsonView(MessageView.class)
    protected AppUser receiver;

}
