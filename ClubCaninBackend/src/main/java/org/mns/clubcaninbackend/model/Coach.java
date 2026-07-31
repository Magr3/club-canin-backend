package org.mns.clubcaninbackend.model;

import com.fasterxml.jackson.annotation.JsonView;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.mns.clubcaninbackend.view.AppUserView;

@Getter
@Setter
@NoArgsConstructor
@Entity
public class Coach extends AppUser {

    /**
     * Lo stato del ciclo di vita del coach. Alla creazione e' <b>forzato {@code ACTIVE} dal
     * controller</b> ({@code POST /coach} ignora il body — questo si', come {@code isAdmin=false}). La
     * transizione {@code ACTIVE -> INACTIVE} vive nel {@code CoachLifecycleService}, non nel setter.
     *
     * <p><b>Perche' un default d'istanza {@code = ACTIVE}.</b> <i>Non</i> per analogia con
     * {@code isAdmin}: quel campo e' <b>forzato</b> dal server, quindi il suo default e' irrilevante
     * (il body e' comunque ignorato); {@code status} invece su {@code PUT /coach} e' <b>letto</b> dal
     * body, e su un campo letto il default ha conseguenze. Il default resta per un motivo di
     * <b>costo</b>: senza, i ~10 seed di test che fanno {@code new Coach()} (oltre al {@code NOT NULL}
     * in DB) andrebbero tutti ritoccati — shotgun surgery. Il prezzo e' un rischio <b>asimmetrico</b>
     * ma accettabile: un {@code PUT} che <b>omette</b> lo stato vale {@code ACTIVE}, dunque al piu'
     * <b>riattiva</b>; una disattivazione silenziosa e' impossibile ({@code INACTIVE} va sempre
     * esplicito). Comportamento fissato da un test dedicato.
     *
     * <p>A differenza del membre non c'e' override di {@code isBanned()}: {@code INACTIVE != BANNED} —
     * un coach inattivo si autentica ancora.
     */
    // Solo OnUpdate (mirror di Member.memberStatus): il PUT legge status dal body ed e' l'unico punto di
    // transizione voluto. In create NO — e' forzato ACTIVE dal controller e il default di campo (= ACTIVE)
    // maschera comunque l'OnCreate (Jackson costruisce new Coach() gia' ACTIVE prima del binding): il
    // vincolo OnCreate era morto e diceva al client di mandare cio' che il server ignora. Vedi 41b.
    @NotNull(groups = {OnUpdate.class})
    @Column(name = "status", nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    @JsonView(AppUserView.class)
    protected CoachStatus status = CoachStatus.ACTIVE;

}
