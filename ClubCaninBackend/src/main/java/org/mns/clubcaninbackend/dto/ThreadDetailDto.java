package org.mns.clubcaninbackend.dto;

import java.util.List;

/**
 * Il dettaglio di una conversazione ({@code GET /thread/{id}}): l'interlocutore, {@code hasNew}
 * (azzerato dopo l'apertura) e i messaggi in ordine cronologico crescente.
 */
public record ThreadDetailDto(
        Integer id,
        InterlocutorDto interlocutor,
        boolean hasNew,
        List<MessageDto> messages
) {
}
