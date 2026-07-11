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

    public interface OnCreate {}
    public interface OnUpdate {}

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @JsonView(MessageView.class)
    protected Integer id;

    @NotBlank(groups = OnCreate.class)
    @Size(max = 2000, groups = OnCreate.class)
    @Column(nullable = false, length = 2000)
    @JsonView(MessageView.class)
    protected String content;

    @NotNull(groups = {OnCreate.class, OnUpdate.class})
    @Column(name = "is_read", nullable = false)
    @JsonView(MessageView.class)
    protected Boolean isRead;

    @NotNull(groups = OnCreate.class)
    @PastOrPresent(groups = OnCreate.class)
    @Column(name = "sent_at", nullable = false)
    @JsonView(MessageView.class)
    protected LocalDateTime sentAt;

    @NotNull(groups = OnCreate.class)
    @ManyToOne
    @JoinColumn(name = "sender_id", nullable = false)
    @JsonView(MessageView.class)
    protected AppUser sender;

    @NotNull(groups = OnCreate.class)
    @ManyToOne
    @JoinColumn(name = "receiver_id", nullable = false)
    @JsonView(MessageView.class)
    protected AppUser receiver;

}
