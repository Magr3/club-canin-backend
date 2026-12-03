package org.mns.clubcaninbackend.dto;

import java.util.List;

public record ThreadDetailDto(
        Integer id,
        InterlocutorDto interlocutor,
        boolean hasNew,
        List<MessageDto> messages
) {
}
